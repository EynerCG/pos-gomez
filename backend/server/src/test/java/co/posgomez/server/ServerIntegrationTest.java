package co.posgomez.server;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import java.util.List;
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

import static org.assertj.core.api.Assertions.assertThat;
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
        "pos.jwt.secret=test-secret-of-at-least-thirty-two-characters",
        "pos.market.enabled=false",
        "pos.market.gold-api-url=http://127.0.0.1:9",
        "pos.market.trm-url=http://127.0.0.1:9"
})
@AutoConfigureMockMvc
@Testcontainers
@org.springframework.context.annotation.Import(ServerIntegrationTest.FailingController.class)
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

    int historySize(String token, String karatId) throws Exception {
        String r = mvc.perform(withToken(get("/api/gold/rates/" + karatId + "/history"), token))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Integer>read(r, "$.length()");
    }

    // ---------- Security ----------

    @Test
    void noTokenNoAccess() throws Exception {
        mvc.perform(get("/api/gold/rates")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/branches")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sync/rates")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Servidor en línea")));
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
        // The audit log goes page by page: page 0 and page 1 do not repeat entries.
        String first = mvc.perform(withToken(get("/api/audit?limit=2&page=0"), owner)).andReturn().getResponse()
                .getContentAsString();
        String second = mvc.perform(withToken(get("/api/audit?limit=2&page=1"), owner)).andReturn().getResponse()
                .getContentAsString();
        List<String> firstIds = JsonPath.read(first, "$[*].id");
        List<String> secondIds = JsonPath.read(second, "$[*].id");
        assertThat(firstIds).hasSize(2);
        assertThat(secondIds).hasSize(2).doesNotContainAnyElementsOf(firstIds);
        mvc.perform(withToken(get("/api/audit?page=-1"), owner)).andExpect(status().isConflict());
        // Locked: not even the right password works.
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"locked\", \"password\": \"pass-locked\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void manyFailuresFromOneAddressGive429() throws Exception {
        String wrong = "{\"username\": \"nobody-%d\", \"password\": \"incorrect\"}";
        for (int i = 0; i < co.posgomez.application.security.LoginThrottle.MAX_FAILURES; i++) {
            mvc.perform(post("/api/auth/login").with(from("10.20.30.40")).contentType(MediaType.APPLICATION_JSON)
                            .content(wrong.formatted(i)))
                    .andExpect(status().isUnauthorized());
        }
        // Blocked even with the right password; another address is not.
        mvc.perform(post("/api/auth/login").with(from("10.20.30.40")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"owner\", \"password\": \"owner-password\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().exists("Retry-After"));
        mvc.perform(post("/api/auth/login").with(from("10.20.30.41")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"owner\", \"password\": \"owner-password\"}"))
                .andExpect(status().isOk());
    }

    static org.springframework.test.web.servlet.request.RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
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

    // ---------- Purchases, shifts and vault (milestones 4 and 6) ----------

    @Test
    void purchaseInCashWithShiftVoidAndCashCount() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Compras");
        String carla = newAdmin(owner, "carla", branch);
        String rates = mvc.perform(withToken(get("/api/gold/rates"), owner)).andReturn().getResponse().getContentAsString();
        String k18 = JsonPath.read(rates, "$[3].karatId");
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 263700}"))
                .andExpect(status().isOk());

        String purchase = """
                {"idempotencyKey": "%s",
                 "seller": {"documentType": "CC", "documentNumber": "1.020.304.050", "name": "Ana Pérez",
                            "phone": "3001234567", "dataConsent": true},
                 "lines": [{"description": "Anillo", "karatId": "%s", "grossGrams": 5.20, "deductionGrams": 0.30}]}""";
        String key = java.util.UUID.randomUUID().toString();

        // Without an open shift there is no purchase.
        mvc.perform(withToken(post("/api/purchases"), carla).content(purchase.formatted(key, k18)))
                .andExpect(status().isConflict());
        mvc.perform(withToken(post("/api/shifts/open"), carla).content("{\"openingCash\": 5000000}"))
                .andExpect(status().isCreated());

        String created = mvc.perform(withToken(post("/api/purchases"), carla).content(purchase.formatted(key, k18)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.matchesPattern("WEB-[0-9]{6}")))
                .andExpect(jsonPath("$.lines[0].netGrams").value(4.900))
                .andExpect(jsonPath("$.lines[0].fineGrams").value(3.675))
                .andExpect(jsonPath("$.total.exact").value(1292130.00))
                .andExpect(jsonPath("$.total.rounded").value(1292100.00))
                .andReturn().getResponse().getContentAsString();
        String purchaseId = JsonPath.read(created, "$.id");
        // Retrying with the same key returns the same purchase.
        mvc.perform(withToken(post("/api/purchases"), carla).content(purchase.formatted(key, k18)))
                .andExpect(jsonPath("$.id").value(purchaseId));

        mvc.perform(withToken(get("/api/shifts/current"), carla))
                .andExpect(jsonPath("$.expectedCash").value(3707900.00));
        mvc.perform(withToken(get("/api/vault"), carla))
                .andExpect(jsonPath("$[0].grams").value(4.900))
                .andExpect(jsonPath("$[0].fineGrams").value(3.675));
        mvc.perform(withToken(get("/api/purchases/" + purchaseId + "/receipt"), carla))
                .andExpect(jsonPath("$.seller.documentNumber").value("1020304050"));
        mvc.perform(withToken(get("/api/sellers?documentType=CC&documentNumber=1020304050"), carla))
                .andExpect(jsonPath("$.name").value("Ana Pérez"));

        // Only the owner voids; the cash returns and the gold leaves the vault.
        mvc.perform(withToken(post("/api/purchases/" + purchaseId + "/void"), carla).content("{\"reason\": \"Error\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(withToken(post("/api/purchases/" + purchaseId + "/void"), owner).content("{\"reason\": \"Error de pesaje\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VOIDED"));
        mvc.perform(withToken(get("/api/vault"), carla)).andExpect(jsonPath("$[0].grams").value(0.000));

        mvc.perform(withToken(post("/api/shifts/current/movements"), carla)
                        .content("{\"type\": \"CASH_OUT\", \"amount\": 100000, \"note\": \"Almuerzo\"}"))
                .andExpect(status().isCreated());
        mvc.perform(withToken(post("/api/shifts/current/close"), carla).content("{\"countedCash\": 4895000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expectedCash").value(4900000.00))
                .andExpect(jsonPath("$.difference").value(-5000.00));
    }

    @Test
    void smeltAndSellALotToTheRefinery() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Fundicion");
        String dario = newAdmin(owner, "dario", branch);
        String rates = mvc.perform(withToken(get("/api/gold/rates"), owner)).andReturn().getResponse().getContentAsString();
        String k18 = JsonPath.read(rates, "$[3].karatId");
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 263700}"))
                .andExpect(status().isOk());
        mvc.perform(withToken(post("/api/shifts/open"), dario).content("{\"openingCash\": 9000000}"))
                .andExpect(status().isCreated());
        String body = """
                {"idempotencyKey": "%s", "seller": {"documentType": "CC", "documentNumber": "777888", "name": "Eva",
                 "dataConsent": true}, "lines": [{"karatId": "%s", "grossGrams": %s}]}""";
        mvc.perform(withToken(post("/api/purchases"), dario).content(body.formatted(java.util.UUID.randomUUID(), k18, "4.9")))
                .andExpect(status().isCreated());
        mvc.perform(withToken(post("/api/purchases"), dario).content(body.formatted(java.util.UUID.randomUUID(), k18, "10")))
                .andExpect(status().isCreated());

        String available = mvc.perform(withToken(get("/api/smelting/available"), dario))
                .andExpect(jsonPath("$.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> lines = JsonPath.read(available, "$[*].line.id");
        String lot = mvc.perform(withToken(post("/api/smelting/lots"), dario)
                        .content("{\"purchaseLineIds\": [\"" + String.join("\", \"", lines) + "\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inputGrams").value(14.900))
                .andExpect(jsonPath("$.status").value("IN_CRUCIBLE"))
                .andReturn().getResponse().getContentAsString();
        String lotId = JsonPath.read(lot, "$.id");
        mvc.perform(withToken(get("/api/smelting/available"), dario)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(withToken(get("/api/vault"), dario)).andExpect(jsonPath("$[0].grams").value(0.000));

        mvc.perform(withToken(post("/api/smelting/lots/" + lotId + "/smelt"), dario).content("{\"grainGrams\": 14.6}"))
                .andExpect(jsonPath("$.lossPercent").value(2.01))
                .andExpect(jsonPath("$.lossAboveTolerance").value(true));
        mvc.perform(withToken(post("/api/smelting/lots/" + lotId + "/assay"), dario)
                        .content("{\"purityThousandths\": 745, \"source\": \"Laboratorio\"}"))
                .andExpect(jsonPath("$.fineGrams").value(10.877));
        mvc.perform(withToken(post("/api/smelting/lots/" + lotId + "/sell"), dario).content("""
                        {"buyer": "Fundidora del Valle", "buyerTaxId": "900111222", "pricePerFineGram": 395000,
                         "deductions": 50000}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SOLD"))
                .andExpect(jsonPath("$.sale.amountReceived").value(4246415.00))
                .andExpect(jsonPath("$.profit").value(317285.00));

        // The dashboard of the branch shows the two purchases of today and the sold lot.
        mvc.perform(withToken(get("/api/dashboard"), dario))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branchId").value(branch))
                .andExpect(jsonPath("$.purchases.count").value(2))
                .andExpect(jsonPath("$.purchases.netGrams").value(14.900))
                .andExpect(jsonPath("$.cash.openShifts").value(1))
                .andExpect(jsonPath("$.lastLot.status").value("SOLD"))
                .andExpect(jsonPath("$.lastLot.lossAboveTolerance").value(true));
    }

    @Test
    void buysInCastellanosAndTomines() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Mineros");
        String rates = mvc.perform(withToken(get("/api/gold/rates"), owner)).andReturn().getResponse().getContentAsString();
        String k18 = JsonPath.read(rates, "$[3].karatId");
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 263700}"));
        mvc.perform(withToken(post("/api/shifts/open"), owner).content("{\"branchId\": \"" + branch + "\", \"openingCash\": 9000000}"))
                .andExpect(status().isCreated());

        // Rates also per castellano and per tomín: 263,700 × 4.6 and × 0.575.
        mvc.perform(withToken(get("/api/gold/rates"), owner))
                .andExpect(jsonPath("$[3].pricePerCastellano").value(1213020.00))
                .andExpect(jsonPath("$[3].pricePerTomin").value(151627.50));
        mvc.perform(withToken(get("/api/gold/simulate?karatId=" + k18 + "&grams=1&unit=CASTELLANO"), owner))
                .andExpect(jsonPath("$.grams").value(4.600))
                .andExpect(jsonPath("$.total.exact").value(1213020.00));
        mvc.perform(withToken(get("/api/gold/weights?quantity=11&unit=TOMIN"), owner))
                .andExpect(jsonPath("$.grams").value(6.325))
                .andExpect(jsonPath("$.inEachUnit.CASTELLANO").value(1.375))
                .andExpect(jsonPath("$.breakdown").value("1 castellano 3 tomines"))
                .andExpect(jsonPath("$.equivalences.tominGrams").value(0.575));
        mvc.perform(withToken(get("/api/gold/weights"), owner))
                .andExpect(jsonPath("$.grams").doesNotExist())
                .andExpect(jsonPath("$.equivalences.castellanoGrams").value(4.6));

        // A miner brings 2 castellanos with 1 tomín of dirt: stored in grams, remembered in castellanos.
        String created = mvc.perform(withToken(post("/api/purchases"), owner).content("""
                        {"idempotencyKey": "%s", "branchId": "%s",
                         "seller": {"documentType": "CC", "documentNumber": "99887766", "name": "Barequero", "dataConsent": true},
                         "lines": [{"karatId": "%s", "grossWeight": 2, "deductionWeight": 0.125, "weightUnit": "CASTELLANO",
                                    "goldType": "SMELTED"}]}""".formatted(java.util.UUID.randomUUID(), branch, k18)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines[0].grossGrams").value(9.200))
                .andExpect(jsonPath("$.lines[0].deductionGrams").value(0.575))
                .andExpect(jsonPath("$.lines[0].netGrams").value(8.625))
                .andExpect(jsonPath("$.lines[0].weightUnit").value("CASTELLANO"))
                .andExpect(jsonPath("$.lines[0].grossInUnit").value(2.000))
                .andExpect(jsonPath("$.lines[0].unitGrams").value(4.6))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");
        mvc.perform(withToken(get("/api/purchases/" + id + "/receipt"), owner))
                .andExpect(jsonPath("$.netWeights[0]").value("1 castellano 7 tomines"));

        // The same miner was registered again with a typo: the owner merges both.
        String typo = mvc.perform(withToken(post("/api/purchases"), owner).content("""
                        {"idempotencyKey": "%s", "branchId": "%s",
                         "seller": {"documentType": "CC", "documentNumber": "99887767", "name": "Barequero", "dataConsent": true},
                         "lines": [{"karatId": "%s", "grossWeight": 1, "weightUnit": "TOMIN"}]}"""
                        .formatted(java.util.UUID.randomUUID(), branch, k18)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String survivor = JsonPath.read(created, "$.sellerId");
        String duplicate = JsonPath.read(typo, "$.sellerId");
        mvc.perform(withToken(post("/api/sellers/" + survivor + "/merge"), owner)
                        .content("{\"duplicateId\": \"" + duplicate + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(survivor))
                .andExpect(jsonPath("$.mergedInto").doesNotExist());
        mvc.perform(withToken(get("/api/purchases/" + JsonPath.read(typo, "$.id")), owner))
                .andExpect(jsonPath("$.sellerId").value(survivor));
        mvc.perform(withToken(get("/api/sellers?documentType=CC&documentNumber=99887767"), owner))
                .andExpect(jsonPath("$.id").value(survivor));
    }

    @Test
    void monitoringRequestIdsAndUnexpectedErrors() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Monitoreo");
        create(owner, "/api/stations", "{\"name\": \"Caja monitoreo\", \"branchId\": \"" + branch + "\", \"prefix\": \"MO\"}");

        // The id the frontend sends comes back; without one, a new id is generated.
        mvc.perform(withToken(get("/api/monitoring"), owner).header("X-Request-Id", "pantalla-1234"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Request-Id", "pantalla-1234"))
                .andExpect(jsonPath("$.staleAfterHours").value(24))
                .andExpect(jsonPath("$.attention").value(true))
                .andExpect(jsonPath("$.stations[?(@.prefix == 'MO')].stale").value(org.hamcrest.Matchers.contains(true)));
        mvc.perform(withToken(get("/api/monitoring"), owner).header("X-Request-Id", "abc"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Request-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));

        // An unexpected error answers 500 with the request id and is counted.
        mvc.perform(withToken(get("/api/test/failure"), owner).header("X-Request-Id", "falla-0001"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.requestId").value("falla-0001"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("falla-0001")));
        mvc.perform(withToken(get("/api/monitoring"), owner))
                .andExpect(jsonPath("$.errorsLastDay").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.lastError.requestId").value("falla-0001"))
                .andExpect(jsonPath("$.lastError.type").value("IllegalStateException"));
        // Spring's own errors keep their status: a malformed id is 400, not 500.
        mvc.perform(withToken(get("/api/purchases/no-es-un-uuid"), owner)).andExpect(status().isBadRequest());
    }

    /** Only in tests: an endpoint that always fails. */
    @org.springframework.web.bind.annotation.RestController
    static class FailingController {
        @org.springframework.web.bind.annotation.GetMapping("/api/test/failure")
        String fail() {
            throw new IllegalStateException("falla de prueba");
        }
    }

    @Test
    void marketPricesNeedRatesPermissionAndReportFailures() throws Exception {
        String owner = login("owner", "owner-password");
        // The test points the sources to a closed port: nothing is registered and the reason is shown.
        mvc.perform(withToken(post("/api/gold/market/refresh"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quote").doesNotExist())
                .andExpect(jsonPath("$.problem").value("Ninguna fuente del precio del oro respondió"))
                .andExpect(jsonPath("$.gold[0].source").value("gold-api.com"))
                .andExpect(jsonPath("$.trm.source").value("datos.gov.co"));
        mvc.perform(withToken(get("/api/gold/market"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problem").value("Ninguna fuente del precio del oro respondió"));
        mvc.perform(post("/api/gold/market/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void reportsAsJsonAndExcel() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Reportes");
        String rates = mvc.perform(withToken(get("/api/gold/rates"), owner)).andReturn().getResponse().getContentAsString();
        String k18 = JsonPath.read(rates, "$[3].karatId");
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 263700}"));
        mvc.perform(withToken(post("/api/shifts/open"), owner).content("{\"branchId\": \"" + branch + "\", \"openingCash\": 9000000}"))
                .andExpect(status().isCreated());
        mvc.perform(withToken(post("/api/purchases"), owner).content("""
                        {"idempotencyKey": "%s", "branchId": "%s",
                         "seller": {"documentType": "CC", "documentNumber": "11223344", "name": "Luis Paz", "dataConsent": true},
                         "lines": [{"karatId": "%s", "grossGrams": 5}, {"karatId": "%s", "grossGrams": 3, "goldType": "SMELTED", "pieces": 2}]}"""
                        .formatted(java.util.UUID.randomUUID(), branch, k18, k18)))
                .andExpect(status().isCreated());
        String today = java.time.LocalDate.now(java.time.ZoneId.of("America/Bogota")).toString();
        String range = "?from=" + today + "&to=" + today + "&branchId=" + branch;

        mvc.perform(withToken(get("/api/reports/summary" + range), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.purchases").value(1))
                .andExpect(jsonPath("$.totals.netGrams").value(8.000))
                .andExpect(jsonPath("$.karatTotals.length()").value(2))
                .andExpect(jsonPath("$.purchases[0].seller").value("Luis Paz"))
                .andExpect(jsonPath("$.shifts[0].status").value("OPEN"));
        mvc.perform(withToken(get("/api/reports/summary?from=" + today + "&to=2020-01-01"), owner))
                .andExpect(status().isConflict());

        byte[] xlsx = mvc.perform(withToken(get("/api/reports/export.xlsx" + range), owner))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.containsString("reporte-compras-")))
                .andReturn().getResponse().getContentAsByteArray();
        try (org.dhatim.fastexcel.reader.ReadableWorkbook book =
                     new org.dhatim.fastexcel.reader.ReadableWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
            assertThat(book.getSheets().map(org.dhatim.fastexcel.reader.Sheet::getName).toList())
                    .containsExactly("Compras", "Resumen por ley", "Turnos", "Lotes");
            List<org.dhatim.fastexcel.reader.Row> rows = book.getFirstSheet().read();
            assertThat(rows).hasSize(3);
            assertThat(rows.get(0).getCellText(0)).isEqualTo("Fecha");
            assertThat(rows.get(1).getCellText(4)).isEqualTo("Luis Paz");
            assertThat(rows.get(2).getCellText(7)).isEqualTo("Fundido");
            assertThat(rows.get(2).getCellAsNumber(12).orElseThrow()).isEqualByComparingTo("3");
        }
    }

    @Test
    void dailyOperationsHistoryUndoCorrectionsAndNumbering() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Diario");
        String rates = mvc.perform(withToken(get("/api/gold/rates"), owner)).andReturn().getResponse().getContentAsString();
        String k18 = JsonPath.read(rates, "$[3].karatId");
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 263700}"));
        mvc.perform(withToken(post("/api/shifts/open"), owner).content("{\"branchId\": \"" + branch + "\", \"openingCash\": 9000000}"))
                .andExpect(status().isCreated());

        // Continue from paper receipt books.
        mvc.perform(withToken(put("/api/receipt-numbers/next"), owner)
                        .content("{\"branchId\": \"" + branch + "\", \"nextNumber\": 9001}"))
                .andExpect(jsonPath("$.nextPurchase").value(9001));
        String body = """
                {"idempotencyKey": "%s", "branchId": "%s",
                 "seller": {"documentType": "CC", "documentNumber": "55667788", "name": "Rosa Gil", "dataConsent": true},
                 "lines": [%s]}""";
        mvc.perform(withToken(post("/api/purchases"), owner).content(body.formatted(java.util.UUID.randomUUID(), branch,
                        "{\"karatId\": \"" + k18 + "\", \"grossGrams\": 8}")))
                .andExpect(jsonPath("$.number").value("WEB-009001"))
                .andExpect(jsonPath("$.lines[0].goldType").value("LOOSE"));
        String rings = mvc.perform(withToken(post("/api/purchases"), owner).content(body.formatted(java.util.UUID.randomUUID(),
                        branch, "{\"description\": \"Anillos\", \"karatId\": \"" + k18
                                + "\", \"grossGrams\": 12.4, \"deductionGrams\": 0.4, \"goldType\": \"SMELTED\", \"pieces\": 3}")))
                .andExpect(jsonPath("$.lines[0].pieces").value(3))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(withToken(post("/api/receipt-numbers/repair?branchId=" + branch), owner))
                .andExpect(jsonPath("$.nextPurchase").value(9003));

        // Undo a lot made by mistake: the rings go back to the vault.
        String line = JsonPath.read(rings, "$.lines[0].id");
        String lot = mvc.perform(withToken(post("/api/smelting/lots"), owner)
                        .content("{\"branchId\": \"" + branch + "\", \"purchaseLineIds\": [\"" + line + "\"]}"))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(withToken(post("/api/smelting/lots/" + JsonPath.read(lot, "$.id") + "/cancel"), owner)
                        .content("{\"reason\": \"Pieza equivocada\"}"))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellation.reason").value("Pieza equivocada"));
        mvc.perform(withToken(get("/api/smelting/available?branchId=" + branch), owner))
                .andExpect(jsonPath("$.length()").value(2));

        // Sellers: search and correct.
        String found = mvc.perform(withToken(get("/api/sellers/search?q=rosa"), owner))
                .andExpect(jsonPath("$[0].documentNumber").value("55667788"))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(withToken(put("/api/sellers/" + JsonPath.read(found, "$[0].id")), owner)
                        .content("{\"name\": \"Rosa Elena Gil\", \"phone\": \"3001112233\"}"))
                .andExpect(jsonPath("$.name").value("Rosa Elena Gil"));

        // Shift history with the cash count, and receipt settings.
        mvc.perform(withToken(post("/api/shifts/current/close"), owner)
                        .content("{\"branchId\": \"" + branch + "\", \"countedCash\": 1000}"))
                .andExpect(status().isOk());
        mvc.perform(withToken(get("/api/shifts?branchId=" + branch), owner))
                .andExpect(jsonPath("$[0].status").value("CLOSED"))
                .andExpect(jsonPath("$[0].countedCash").value(1000.00));
        mvc.perform(withToken(get("/api/settings"), owner))
                .andExpect(jsonPath("$.receiptFormat").value("TICKET_80MM"))
                .andExpect(jsonPath("$.weightDecimals").value(3));

        // Edit a branch and reset a password.
        mvc.perform(withToken(put("/api/branches/" + branch), owner).content("{\"name\": \"Diario Centro\", \"address\": \"Cra 1\"}"))
                .andExpect(jsonPath("$.name").value("Diario Centro"));
        newAdmin(owner, "olvido", branch);
        String users = mvc.perform(withToken(get("/api/users"), owner)).andReturn().getResponse().getContentAsString();
        String olvido = JsonPath.<java.util.List<String>>read(users, "$[?(@.username == 'olvido')].id").getFirst();
        mvc.perform(withToken(post("/api/users/" + olvido + "/password"), owner).content("{\"newPassword\": \"nueva-clave-1\"}"))
                .andExpect(status().isNoContent());
        login("olvido", "nueva-clave-1");
    }

    @Test
    void stationUploadIsStoredOnceAndOnlyForItsBranch() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Subida");
        String r = create(owner, "/api/stations", "{\"name\": \"Caja S\", \"branchId\": \"" + branch + "\", \"prefix\": \"CS\"}");
        String stationId = JsonPath.read(r, "$.station.id");
        String secret = JsonPath.read(r, "$.secret");
        String shiftId = java.util.UUID.randomUUID().toString();
        String upload = """
                {"shifts": [{"id": "%s", "branchId": "%s", "stationId": "%s", "openingCash": {"amount": 100000},
                             "openedAt": "2026-12-02T13:00:00Z", "status": "OPEN"}],
                 "cashMovements": [{"id": "%s", "shiftId": "%s", "branchId": "%s", "type": "CASH_IN",
                                    "amount": {"amount": 5000}, "note": "Prueba", "createdAt": "2026-12-02T13:05:00Z"}]}"""
                .formatted(shiftId, branch, stationId, java.util.UUID.randomUUID(), shiftId, branch);
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/sync/upload").header("X-Station-Id", stationId).header("X-Station-Secret", secret)
                            .contentType(MediaType.APPLICATION_JSON).content(upload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accepted.length()").value(2))
                    .andExpect(jsonPath("$.rejected.length()").value(0));
        }
        String other = newBranch(owner, "Ajena");
        mvc.perform(post("/api/sync/upload").header("X-Station-Id", stationId).header("X-Station-Secret", secret)
                        .contentType(MediaType.APPLICATION_JSON).content(upload.replace(branch, other)))
                .andExpect(status().isConflict());
    }

    @Test
    void twoStationsOfABranchReceiveEachOthersChangesButNotTheirOwn() throws Exception {
        String owner = login("owner", "owner-password");
        String branch = newBranch(owner, "Dos cajas");
        String a = create(owner, "/api/stations", "{\"name\": \"Caja A\", \"branchId\": \"" + branch + "\", \"prefix\": \"DA\"}");
        String b = create(owner, "/api/stations", "{\"name\": \"Caja B\", \"branchId\": \"" + branch + "\", \"prefix\": \"DB\"}");
        String aId = JsonPath.read(a, "$.station.id");
        String aSecret = JsonPath.read(a, "$.secret");
        String bId = JsonPath.read(b, "$.station.id");
        String bSecret = JsonPath.read(b, "$.secret");

        // Station A uploads a shift opened offline.
        String shiftId = java.util.UUID.randomUUID().toString();
        mvc.perform(post("/api/sync/upload").header("X-Station-Id", aId).header("X-Station-Secret", aSecret)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"shifts": [{"id": "%s", "branchId": "%s", "stationId": "%s", "openingCash": {"amount": 50000},
                                             "openedAt": "2026-12-02T13:00:00Z", "status": "OPEN"}]}"""
                                .formatted(shiftId, branch, aId)))
                .andExpect(jsonPath("$.accepted[0]").value(shiftId));

        // Station B receives it; station A does not get its own change back.
        String forB = mvc.perform(get("/api/sync/changes?after=0").header("X-Station-Id", bId).header("X-Station-Secret", bSecret))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facts.shifts[?(@.id == '" + shiftId + "')]").exists())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/sync/changes?after=0").header("X-Station-Id", aId).header("X-Station-Secret", aSecret))
                .andExpect(jsonPath("$.facts.shifts[?(@.id == '" + shiftId + "')]").doesNotExist());

        // Asking again from B's cursor brings nothing new.
        long cursor = ((Number) JsonPath.read(forB, "$.cursor")).longValue();
        mvc.perform(get("/api/sync/changes?after=" + cursor).header("X-Station-Id", bId).header("X-Station-Secret", bSecret))
                .andExpect(jsonPath("$.cursor").value(cursor))
                .andExpect(jsonPath("$.facts.shifts.length()").value(0));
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
                         "company": {"name": "Compraventa Gómez", "taxId": "900123456", "address": "", "phone": ""},
                         "weights": {"castellanoGrams": 4.6, "tominGrams": 0.575, "realGrams": 0.287}}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rateRounding.mode").value("UP"))
                .andExpect(jsonPath("$.weights.castellanoGrams").value(4.6))
                .andExpect(jsonPath("$.weights.troyOunceGrams").value(31.1034768));

        String quote = create(owner, "/api/gold/quotes", "{\"usdPerOunce\": 3615.5, \"trm\": 3437.49, \"source\": \"Mercado\"}");
        String quoteId = JsonPath.read(quote, "$.id");

        // The admin does not set rates.
        mvc.perform(withToken(post("/api/gold/rates/auto-calculate"), beto).content("{\"quoteId\": \"" + quoteId + "\"}"))
                .andExpect(status().isForbidden());

        // Preview: saves nothing (the 18K history does not grow).
        String k18 = JsonPath.read(mvc.perform(withToken(get("/api/gold/rates"), owner)).andReturn().getResponse()
                .getContentAsString(), "$[3].karatId");
        int historyBefore = historySize(owner, k18);
        mvc.perform(withToken(post("/api/gold/rates/preview"), owner).content("{\"quoteId\": \"" + quoteId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[3].pricePerGram.exact").value(263721.06))
                .andExpect(jsonPath("$[3].pricePerGram.rounded").value(263800.00));
        org.assertj.core.api.Assertions.assertThat(historySize(owner, k18)).isEqualTo(historyBefore);

        mvc.perform(withToken(post("/api/gold/rates/auto-calculate"), owner).content("{\"quoteId\": \"" + quoteId + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(withToken(get("/api/gold/rates"), beto))
                .andExpect(jsonPath("$[3].code").value("18K"))
                .andExpect(jsonPath("$[3].rate.pricePerGram.exact").value(263721.06))
                .andExpect(jsonPath("$[3].rate.pricePerGram.rounded").value(263800.00))
                .andExpect(jsonPath("$[3].expired").value(false));

        // 4.37 g × 263,800 = 1,152,806 exact → 1,152,800 rounded down to $50.
        mvc.perform(withToken(get("/api/gold/simulate?karatId=" + k18 + "&grams=4.37"), beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.exact").value(1152806.00))
                .andExpect(jsonPath("$.total.rounded").value(1152800.00))
                .andExpect(jsonPath("$.total.difference").value(-6.00));

        // Each purchase line keeps the base its price came from (quote, TRM, margin) and, when the price is
        // changed by hand, who changed it and why: also when read back.
        mvc.perform(withToken(post("/api/shifts/open"), owner).content("{\"branchId\": \"" + branch + "\", \"openingCash\": 9000000}"))
                .andExpect(status().isCreated());
        String body = """
                {"idempotencyKey": "%s", "branchId": "%s",
                 "seller": {"documentType": "CC", "documentNumber": "55443322", "name": "Rosa Mina", "dataConsent": true},
                 "lines": [{"karatId": "%s", "grossWeight": 2 %s}]}""";
        String atBase = mvc.perform(withToken(post("/api/purchases"), owner)
                        .content(body.formatted(java.util.UUID.randomUUID(), branch, k18, "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines[0].origin.quoteId").value(quoteId))
                .andExpect(jsonPath("$.lines[0].origin.rateSource").value("Mercado"))
                .andExpect(jsonPath("$.lines[0].origin.quoteTrm").value(3437.49))
                .andExpect(jsonPath("$.lines[0].origin.margin").value(12))
                .andExpect(jsonPath("$.lines[0].origin.manual").value(false))
                .andReturn().getResponse().getContentAsString();
        String rateId = JsonPath.read(atBase, "$.lines[0].origin.rateId");
        mvc.perform(withToken(post("/api/purchases"), owner)
                        .content(body.formatted(java.util.UUID.randomUUID(), branch, k18, ", \"pricePerGram\": 260000")))
                .andExpect(status().is4xxClientError());
        String manual = mvc.perform(withToken(post("/api/purchases"), owner).content(body.formatted(
                        java.util.UUID.randomUUID(), branch, k18,
                        ", \"pricePerGram\": 260000, \"priceReason\": \"Oro con prueba de ley\"")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(withToken(get("/api/purchases/" + JsonPath.read(manual, "$.id")), owner))
                .andExpect(jsonPath("$.lines[0].pricePerGram").value(260000))
                .andExpect(jsonPath("$.lines[0].origin.rateId").value(rateId))
                .andExpect(jsonPath("$.lines[0].origin.manual").value(true))
                .andExpect(jsonPath("$.lines[0].origin.adjustmentReason").value("Oro con prueba de ley"))
                .andExpect(jsonPath("$.lines[0].origin.adjustedBy").isNotEmpty());

        // Manual rate: goes on top of the history.
        mvc.perform(withToken(put("/api/gold/rates/" + k18), owner).content("{\"pricePerGram\": 260000.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePerGram.exact").value(260000.50))
                .andExpect(jsonPath("$.pricePerGram.rounded").value(260100.00));
        mvc.perform(withToken(get("/api/gold/rates/" + k18 + "/history"), beto))
                .andExpect(jsonPath("$[0].source").value("Manual"))
                .andExpect(jsonPath("$[1].source").value("Mercado"));
        org.assertj.core.api.Assertions.assertThat(historySize(owner, k18)).isEqualTo(historyBefore + 2);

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
