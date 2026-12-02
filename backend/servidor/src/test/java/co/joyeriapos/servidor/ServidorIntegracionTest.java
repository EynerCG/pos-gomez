package co.joyeriapos.servidor;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Prueba de punta a punta de la API contra un PostgreSQL real (Docker), con las migraciones de Flyway. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ServidorIntegracionTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Test
    void flujoCompletoDeVentaYSincronizacion() throws Exception {
        mvc.perform(put("/api/tarifas/ORO").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ventaGramoPuro\": 400000, \"compraGramoPuro\": 350000}"))
                .andExpect(status().isOk());

        String pieza = mvc.perform(post("/api/piezas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigoBarras": "20000001", "descripcion": "Anillo 18K", "metal": "ORO",
                                 "purezaMilesimas": 750, "pesoGramos": 5, "manoObra": 80000}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String piezaId = pieza.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mvc.perform(get("/api/piezas/20000001/precio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(1580000.00));

        UUID clave = UUID.randomUUID();
        String venta = "{\"claveIdempotencia\": \"" + clave + "\", \"codigoBarras\": \"20000001\"}";
        mvc.perform(post("/api/ventas").contentType(MediaType.APPLICATION_JSON).content(venta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"));
        // Reintento con la misma clave: misma venta, sin error.
        mvc.perform(post("/api/ventas").contentType(MediaType.APPLICATION_JSON).content(venta))
                .andExpect(status().isOk());
        // Otra venta de la misma pieza: rechazada.
        mvc.perform(post("/api/ventas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claveIdempotencia\": \"" + UUID.randomUUID() + "\", \"codigoBarras\": \"20000001\"}"))
                .andExpect(status().isConflict());

        // Una caja sin conexión también la había vendido: llega como conflicto.
        mvc.perform(post("/api/sync/ventas").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"id\": \"" + UUID.randomUUID() + "\", \"claveIdempotencia\": \"" + UUID.randomUUID()
                                + "\", \"piezaId\": \"" + piezaId + "\", \"precio\": 1500000, \"fecha\": \"2026-12-01T15:00:00Z\"}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].resultado").value("CONFLICTO"));

        mvc.perform(get("/api/sync/catalogo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tarifas[0].metal").value("ORO"))
                .andExpect(jsonPath("$.piezas[0].estado").value("VENDIDA"));
    }

    @Test
    void piezaInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/api/piezas/99999999/precio")).andExpect(status().isNotFound());
    }
}
