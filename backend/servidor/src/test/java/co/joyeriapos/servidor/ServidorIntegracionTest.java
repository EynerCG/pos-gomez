package co.joyeriapos.servidor;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de punta a punta de la API contra un PostgreSQL real (Docker), con las migraciones de Flyway.
 * El dueño inicial lo crea {@code InstalacionInicial} con las propiedades de abajo.
 */
@SpringBootTest(properties = {
        "pos.instalacion.usuario=dueno",
        "pos.instalacion.contrasena=clave-del-dueno",
        "pos.jwt.secreto=secreto-de-pruebas-de-al-menos-32-caracteres"
})
@AutoConfigureMockMvc
@Testcontainers
class ServidorIntegracionTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    // ---------- Ayudas ----------

    String ingresar(String usuario, String contrasena) throws Exception {
        String r = mvc.perform(post("/api/auth/ingresar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": \"" + usuario + "\", \"contrasena\": \"" + contrasena + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.tokenAcceso");
    }

    static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder peticion, String token) {
        return peticion.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    String crear(String token, String ruta, String json) throws Exception {
        return mvc.perform(conToken(post(ruta), token).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    String nuevaSede(String tokenDueno, String nombre) throws Exception {
        return JsonPath.read(crear(tokenDueno, "/api/sedes", "{\"nombre\": \"" + nombre + "\"}"), "$.id");
    }

    // ---------- Seguridad ----------

    @Test
    void sinTokenNoHayAcceso() throws Exception {
        mvc.perform(get("/api/tarifas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sedes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sync/catalogo")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void contrasenaIncorrectaDa401YCincoFallosBloquean() throws Exception {
        String dueno = ingresar("dueno", "clave-del-dueno");
        String sede = nuevaSede(dueno, "Sede Bloqueo");
        crear(dueno, "/api/usuarios", "{\"usuario\": \"bloq\", \"nombre\": \"Bloq\", \"contrasena\": \"clave-bloq-1\","
                + " \"rol\": \"ADMINISTRADOR\", \"sedeId\": \"" + sede + "\"}");
        String malo = "{\"usuario\": \"bloq\", \"contrasena\": \"incorrecta\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/ingresar").contentType(MediaType.APPLICATION_JSON).content(malo))
                    .andExpect(status().isUnauthorized());
        }
        // Bloqueado: ni con la contraseña correcta entra.
        mvc.perform(post("/api/auth/ingresar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": \"bloq\", \"contrasena\": \"clave-bloq-1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elAdministradorSoloVeSuSedeYNoAdministra() throws Exception {
        String dueno = ingresar("dueno", "clave-del-dueno");
        String norte = nuevaSede(dueno, "Norte");
        String sur = nuevaSede(dueno, "Sur");
        crear(dueno, "/api/usuarios", "{\"usuario\": \"ana\", \"nombre\": \"Ana\", \"contrasena\": \"clave-de-ana\","
                + " \"rol\": \"ADMINISTRADOR\", \"sedeId\": \"" + norte + "\"}");
        String ana = ingresar("ana", "clave-de-ana");

        mvc.perform(conToken(get("/api/sedes"), ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Norte"));
        // Otra sede: 404, como si no existiera.
        mvc.perform(conToken(get("/api/sedes/" + sur), ana)).andExpect(status().isNotFound());
        mvc.perform(conToken(get("/api/sedes/" + sur), dueno)).andExpect(status().isOk());
        // No crea sedes, no fija tarifas, no ve la auditoría.
        mvc.perform(conToken(post("/api/sedes"), ana).content("{\"nombre\": \"X\"}")).andExpect(status().isForbidden());
        mvc.perform(conToken(put("/api/tarifas/ORO"), ana)
                        .content("{\"ventaGramoPuro\": 400000, \"compraGramoPuro\": 350000}"))
                .andExpect(status().isForbidden());
        mvc.perform(conToken(get("/api/auditoria"), ana)).andExpect(status().isForbidden());
        // El dueño sí ve la auditoría, con la creación de las sedes.
        mvc.perform(conToken(get("/api/auditoria"), dueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.accion == 'CREAR_SEDE')]").exists());
    }

    @Test
    void elTokenDeRenovacionEsDeUnSoloUso() throws Exception {
        String r = mvc.perform(post("/api/auth/ingresar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": \"dueno\", \"contrasena\": \"clave-del-dueno\"}"))
                .andReturn().getResponse().getContentAsString();
        String renovacion = JsonPath.read(r, "$.tokenRenovacion");
        String cuerpo = "{\"tokenRenovacion\": \"" + renovacion + "\"}";

        String r2 = mvc.perform(post("/api/auth/renovar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // Reusar el token viejo cierra todas las sesiones, incluida la nueva.
        mvc.perform(post("/api/auth/renovar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/renovar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenRenovacion\": \"" + JsonPath.read(r2, "$.tokenRenovacion") + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unaCajaRevocadaDejaDeSincronizar() throws Exception {
        String dueno = ingresar("dueno", "clave-del-dueno");
        String sede = nuevaSede(dueno, "Centro");
        String r = crear(dueno, "/api/cajas", "{\"nombre\": \"Caja 1\", \"sedeId\": \"" + sede + "\", \"prefijo\": \"c1\"}");
        String cajaId = JsonPath.read(r, "$.caja.id");
        String secreto = JsonPath.read(r, "$.secreto");

        mvc.perform(get("/api/sync/organizacion").header("X-Caja-Id", cajaId).header("X-Caja-Secreto", secreto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prefijo").value("C1"))
                .andExpect(jsonPath("$.sede.nombre").value("Centro"))
                .andExpect(jsonPath("$.usuarios[?(@.usuario == 'dueno')].hashContrasena").exists());
        mvc.perform(get("/api/sync/catalogo").header("X-Caja-Id", cajaId).header("X-Caja-Secreto", "otro"))
                .andExpect(status().isUnauthorized());

        mvc.perform(conToken(post("/api/cajas/" + cajaId + "/revocar"), dueno)).andExpect(status().isOk());
        mvc.perform(get("/api/sync/catalogo").header("X-Caja-Id", cajaId).header("X-Caja-Secreto", secreto))
                .andExpect(status().isUnauthorized());
        // La lista de cajas nunca expone el secreto.
        mvc.perform(conToken(get("/api/cajas"), dueno))
                .andExpect(jsonPath("$[0].secreto").doesNotExist())
                .andExpect(jsonPath("$[0].hashSecreto").doesNotExist());
    }

    // ---------- Flujo de venta de la fase 0 (se reemplaza por la compra en el hito 4) ----------

    @Test
    void flujoCompletoDeVentaYSincronizacion() throws Exception {
        String dueno = ingresar("dueno", "clave-del-dueno");
        String sede = nuevaSede(dueno, "Ventas");
        String r = crear(dueno, "/api/cajas", "{\"nombre\": \"Caja V\", \"sedeId\": \"" + sede + "\", \"prefijo\": \"CV\"}");
        String cajaId = JsonPath.read(r, "$.caja.id");
        String secreto = JsonPath.read(r, "$.secreto");

        mvc.perform(conToken(put("/api/tarifas/ORO"), dueno)
                        .content("{\"ventaGramoPuro\": 400000, \"compraGramoPuro\": 350000}"))
                .andExpect(status().isOk());

        String pieza = crear(dueno, "/api/piezas", """
                {"codigoBarras": "20000001", "descripcion": "Anillo 18K", "metal": "ORO",
                 "purezaMilesimas": 750, "pesoGramos": 5, "manoObra": 80000}""");
        String piezaId = JsonPath.read(pieza, "$.id");

        mvc.perform(conToken(get("/api/piezas/20000001/precio"), dueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(1580000.00));

        UUID clave = UUID.randomUUID();
        String venta = "{\"claveIdempotencia\": \"" + clave + "\", \"codigoBarras\": \"20000001\"}";
        mvc.perform(conToken(post("/api/ventas"), dueno).content(venta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"));
        // Reintento con la misma clave: misma venta, sin error.
        mvc.perform(conToken(post("/api/ventas"), dueno).content(venta)).andExpect(status().isOk());
        // Otra venta de la misma pieza: rechazada.
        mvc.perform(conToken(post("/api/ventas"), dueno)
                        .content("{\"claveIdempotencia\": \"" + UUID.randomUUID() + "\", \"codigoBarras\": \"20000001\"}"))
                .andExpect(status().isConflict());

        // Una caja sin conexión también la había vendido: llega como conflicto.
        mvc.perform(post("/api/sync/ventas").header("X-Caja-Id", cajaId).header("X-Caja-Secreto", secreto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"id\": \"" + UUID.randomUUID() + "\", \"claveIdempotencia\": \"" + UUID.randomUUID()
                                + "\", \"piezaId\": \"" + piezaId + "\", \"precio\": 1500000, \"fecha\": \"2026-12-01T15:00:00Z\"}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].resultado").value("CONFLICTO"));

        mvc.perform(get("/api/sync/catalogo").header("X-Caja-Id", cajaId).header("X-Caja-Secreto", secreto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tarifas[0].metal").value("ORO"))
                .andExpect(jsonPath("$.piezas[?(@.codigoBarras == '20000001')].estado").value("VENDIDA"));
    }

    @Test
    void piezaInexistenteDevuelve404() throws Exception {
        String dueno = ingresar("dueno", "clave-del-dueno");
        mvc.perform(conToken(get("/api/piezas/99999999/precio"), dueno)).andExpect(status().isNotFound());
    }
}
