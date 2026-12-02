package co.posgomez.server;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the API against a real PostgreSQL (Docker), with the Flyway migrations.
 * The first owner is created by {@code InitialSetup} with the properties below.
 */
@SpringBootTest(properties = {
        "pos.setup.username=owner",
        "pos.setup.password=owner-password",
        "pos.jwt.secret=test-secret-of-at-least-thirty-two-characters"
})
@AutoConfigureMockMvc
@Testcontainers
class ServerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    // ---------- Helpers ----------

    String login(String username, String password) throws Exception {
        String r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.accessToken");
    }

    static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    String create(String token, String path, String json) throws Exception {
        return mvc.perform(withToken(post(path), token).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    String newBranch(String ownerToken, String name) throws Exception {
        return JsonPath.read(create(ownerToken, "/api/branches", "{\"name\": \"" + name + "\"}"), "$.id");
    }

    String newAdmin(String ownerToken, String username, String branchId) throws Exception {
        create(ownerToken, "/api/users", "{\"username\": \"" + username + "\", \"name\": \"" + username + "\","
                + " \"password\": \"pass-" + username + "\", \"role\": \"ADMIN\", \"branchId\": \"" + branchId + "\"}");
        return login(username, "pass-" + username);
    }

    // ---------- Security ----------

    @Test
    void noTokenNoAccess() throws Exception {
        mvc.perform(get("/api/gold/rates")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/branches")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sync/rates")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void wrongPasswordGives401AndFiveFailuresLock() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Bloqueo");
        newAdmin(owner, "locked", branch);
        String wrong = "{\"username\": \"locked\", \"password\": \"incorrect\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized());
        }
        // Locked: not even the right password works.
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"locked\", \"password\": \"pass-locked\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminSeesOnlyTheirBranchAndDoesNotManage() throws Exception {
        String owner = login("owner", "owner-password");
        String north = newBranch(owner, "Norte");
        String south = newBranch(owner, "Sur");
        String ana = newAdmin(owner, "ana", north);

        mvc.perform(withToken(get("/api/branches"), ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Norte"));
        // Another branch: 404, as if it did not exist.
        mvc.perform(withToken(get("/api/branches/" + south), ana)).andExpect(status().isNotFound());
        mvc.perform(withToken(get("/api/branches/" + south), owner)).andExpect(status().isOk());
        // Does not create branches, does not see the audit log.
        mvc.perform(withToken(post("/api/branches"), ana).content("{\"name\": \"X\"}")).andExpect(status().isForbidden());
        mvc.perform(withToken(get("/api/audit"), ana)).andExpect(status().isForbidden());
        mvc.perform(withToken(get("/api/auth/me"), ana))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.allBranches").value(false));
        // The owner does see the audit log, with the branches created.
        mvc.perform(withToken(get("/api/audit"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action == 'CREATE_BRANCH')]").exists());
    }

    @Test
    void refreshTokenIsSingleUse() throws Exception {
        String r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"owner\", \"password\": \"owner-password\"}"))
                .andReturn().getResponse().getContentAsString();
        String refresh = JsonPath.read(r, "$.refreshToken");
        String body = "{\"refreshToken\": \"" + refresh + "\"}";

        String r2 = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // Reusing the old token closes every session, including the new one.
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + JsonPath.read(r2, "$.refreshToken") + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void revokedStationStopsSyncing() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Centro");
        String r = create(owner, "/api/stations", "{\"name\": \"Caja 1\", \"branchId\": \"" + branch + "\", \"prefix\": \"c1\"}");
        String stationId = JsonPath.read(r, "$.station.id");
        String secret = JsonPath.read(r, "$.secret");

        mvc.perform(get("/api/sync/organization").header("X-Station-Id", stationId).header("X-Station-Secret", secret))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prefix").value("C1"))
                .andExpect(jsonPath("$.branch.name").value("Centro"))
                .andExpect(jsonPath("$.users[?(@.username == 'owner')].passwordHash").exists());
        mvc.perform(get("/api/sync/rates").header("X-Station-Id", stationId).header("X-Station-Secret", "other"))
                .andExpect(status().isUnauthorized());

        mvc.perform(withToken(post("/api/stations/" + stationId + "/revoke"), owner)).andExpect(status().isOk());
        mvc.perform(get("/api/sync/rates").header("X-Station-Id", stationId).header("X-Station-Secret", secret))
                .andExpect(status().isUnauthorized());
        // The station list never exposes the secret.
        mvc.perform(withToken(get("/api/stations"), owner))
                .andExpect(jsonPath("$[0].secret").doesNotExist())
                .andExpect(jsonPath("$[0].secretHash").doesNotExist());
    }

    // ---------- Gold rates (milestone 2) ----------

    @Test
    void ratesFromTheMarketWithExactAndRoundedPrice() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Tarifas");
        String beto = newAdmin(owner, "beto", branch);

        // The 7 karats come from the migration, without a rate: all expired.
        mvc.perform(withToken(get("/api/gold/rates"), beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$[0].code").value("24K"))
                .andExpect(jsonPath("$[0].expired").value(true));

        // Rate rounding up to $100 and total rounding down to $50.
        mvc.perform(withToken(put("/api/settings"), owner).content("""
                        {"rateRounding": {"mode": "UP", "multiple": 100},
                         "totalRounding": {"mode": "DOWN", "multiple": 50},
                         "buyMargin": 12, "maxRateAgeHours": 24, "maxAdjustment": 3, "smeltingLossTolerance": 1.5,
                         "company": {"name": "Compraventa Gómez", "taxId": "900123456", "address": "", "phone": ""}}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rateRounding.mode").value("UP"));

        String quote = create(owner, "/api/gold/quotes", "{\"usdPerOunce\": 3615.5, \"trm\": 3437.49, \"source\": \"Mercado\"}");
        String quoteId = JsonPath.read(quote, "$.id");

        // The admin does not set rates.
        mvc.perform(withToken(post("/api/gold/rates/auto-calculate"), beto).content("{\"quoteId\": \"" + quoteId + "\"}"))
                .andExpect(status().isForbidden());

        // Preview: saves nothing.
        mvc.perform(withToken(post("/api/gold/rates/preview"), owner).content("{\"quoteId\": \"" + quoteId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[3].pricePerGram.exact").value(263721.06))
                .andExpect(jsonPath("$[3].pricePerGram.rounded").value(263800.00));
        mvc.perform(withToken(get("/api/gold/rates"), owner)).andExpect(jsonPath("$[3].rate").doesNotExist());

        mvc.perform(withToken(post("/api/gold/rates/auto-calculate"), owner).content("{\"quoteId\": \"" + quoteId + "\"}"))
                .andExpect(status().isOk());
        String current = mvc.perform(withToken(get("/api/gold/rates"), beto))
                .andExpect(jsonPath("$[3].code").value("18K"))
                .andExpect(jsonPath("$[3].rate.pricePerGram.exact").value(263721.06))
                .andExpect(jsonPath("$[3].rate.pricePerGram.rounded").value(263800.00))
                .andExpect(jsonPath("$[3].expired").value(false))
                .andReturn().getResponse().getContentAsString();
        String k18 = JsonPath.read(current, "$[3].karatId");

        // 4.37 g × 263,800 = 1,152,806 exact → 1,152,800 rounded down to $50.
        mvc.perform(withToken(get("/api/gold/simulate?karatId=" + k18 + "&grams=4.37"), beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.exact").value(1152806.00))
                .andExpect(jsonPath("$.total.rounded").value(1152800.00))
                .andExpect(jsonPath("$.total.difference").value(-6.00));

        // Manual rate: goes on top of the history.
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 260000.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePerGram.exact").value(260000.50))
                .andExpect(jsonPath("$.pricePerGram.rounded").value(260100.00));
        mvc.perform(withToken(get("/api/gold/rates/" + k18 + "/history"), beto))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].source").value("Manual"));

        // The station receives the current rates and the settings.
        String station = create(owner, "/api/stations", "{\"name\": \"Caja T\", \"branchId\": \"" + branch + "\", \"prefix\": \"CT\"}");
        mvc.perform(get("/api/sync/rates").header("X-Station-Id", JsonPath.<String>read(station, "$.station.id"))
                        .header("X-Station-Secret", JsonPath.<String>read(station, "$.secret")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.karats.length()").value(7))
                .andExpect(jsonPath("$.rates.length()").value(7))
                .andExpect(jsonPath("$.settings.totalRounding.mode").value("DOWN"));

        mvc.perform(withToken(get("/api/audit"), owner))
                .andExpect(jsonPath("$[?(@.action == 'SET_RATE')]").exists())
                .andExpect(jsonPath("$[?(@.action == 'UPDATE_SETTINGS')]").exists());
    }
}
