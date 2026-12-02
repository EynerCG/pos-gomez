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

    // ---------- Tarifas del oro (hito 2) ----------

    @Test
    void tarifasDesdeElMercadoConPrecioExactoYRedondeado() throws Exception {
        String dueno = ingresar("dueno", "clave-del-dueno");
        String sede = nuevaSede(dueno, "Tarifas");
        crear(dueno, "/api/usuarios", "{\"usuario\": \"beto\", \"nombre\": \"Beto\", \"contrasena\": \"clave-de-beto\","
                + " \"rol\": \"ADMINISTRADOR\", \"sedeId\": \"" + sede + "\"}");
        String beto = ingresar("beto", "clave-de-beto");

        // Las 7 leyes vienen de la migración, sin tarifa: todas vencidas.
        mvc.perform(conToken(get("/api/oro/tarifas"), beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$[0].codigo").value("24K"))
                .andExpect(jsonPath("$[0].vencida").value(true));

        // Redondeo de tarifa hacia arriba a $100 y del total hacia abajo a $50.
        mvc.perform(conToken(put("/api/configuracion"), dueno).content("""
                        {"redondeoTarifa": {"modo": "ARRIBA", "multiplo": 100},
                         "redondeoTotal": {"modo": "ABAJO", "multiplo": 50},
                         "margenCompra": 12, "antiguedadMaximaHoras": 24, "ajusteMaximo": 3,
                         "mermaToleradaFundicion": 1.5,
                         "empresa": {"nombre": "Compraventa Gómez", "nit": "900123456", "direccion": "", "telefono": ""}}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redondeoTarifa.modo").value("ARRIBA"));

        String cotizacion = crear(dueno, "/api/oro/cotizaciones",
                "{\"usdOnza\": 3615.5, \"trm\": 3437.49, \"fuente\": \"Mercado\"}");
        String cotizacionId = JsonPath.read(cotizacion, "$.id");

        // El administrador no fija tarifas.
        mvc.perform(conToken(post("/api/oro/tarifas/autocalcular"), beto)
                        .content("{\"cotizacionId\": \"" + cotizacionId + "\"}"))
                .andExpect(status().isForbidden());

        // Vista previa: no guarda nada.
        mvc.perform(conToken(post("/api/oro/tarifas/previsualizar"), dueno)
                        .content("{\"cotizacionId\": \"" + cotizacionId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[3].precioGramo.exacto").value(263721.06))
                .andExpect(jsonPath("$[3].precioGramo.redondeado").value(263800.00));
        mvc.perform(conToken(get("/api/oro/tarifas"), dueno)).andExpect(jsonPath("$[3].tarifa").doesNotExist());

        mvc.perform(conToken(post("/api/oro/tarifas/autocalcular"), dueno)
                        .content("{\"cotizacionId\": \"" + cotizacionId + "\"}"))
                .andExpect(status().isOk());
        String tarifas = mvc.perform(conToken(get("/api/oro/tarifas"), beto))
                .andExpect(jsonPath("$[3].codigo").value("18K"))
                .andExpect(jsonPath("$[3].tarifa.precioGramo.exacto").value(263721.06))
                .andExpect(jsonPath("$[3].tarifa.precioGramo.redondeado").value(263800.00))
                .andExpect(jsonPath("$[3].vencida").value(false))
                .andReturn().getResponse().getContentAsString();
        String ley18 = JsonPath.read(tarifas, "$[3].leyId");

        // 4,37 g × 263.800 = 1.152.806 exacto → 1.152.800 hacia abajo a $50.
        mvc.perform(conToken(get("/api/oro/cotizar?leyId=" + ley18 + "&gramos=4.37"), beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.exacto").value(1152806.00))
                .andExpect(jsonPath("$.total.redondeado").value(1152800.00))
                .andExpect(jsonPath("$.total.diferencia").value(-6.00));

        // Tarifa manual: queda en el historial encima de la autocalculada.
        mvc.perform(conToken(put("/api/oro/tarifas/" + ley18), dueno).content("{\"precioGramo\": 260000.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precioGramo.exacto").value(260000.50))
                .andExpect(jsonPath("$.precioGramo.redondeado").value(260100.00));
        mvc.perform(conToken(get("/api/oro/tarifas/" + ley18 + "/historial"), beto))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].fuente").value("Manual"));

        mvc.perform(conToken(get("/api/auditoria"), dueno))
                .andExpect(jsonPath("$[?(@.accion == 'FIJAR_TARIFA')]").exists())
                .andExpect(jsonPath("$[?(@.accion == 'ACTUALIZAR_CONFIGURACION')]").exists());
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
