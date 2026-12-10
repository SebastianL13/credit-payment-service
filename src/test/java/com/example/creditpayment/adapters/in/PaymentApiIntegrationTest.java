package com.example.creditpayment.adapters.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Each test uses its own seed credit so the tests stay independent while sharing one in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentApiIntegrationTest {

    private static final String APP = "Bearer test-token-app";
    private static final String WEB = "Bearer test-token-web";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;

    private static String body(String channel, String reference, String amount, String account) {
        return """
                {"referencia_canal":"%s","canal":"%s","valor":"%s","cuenta_origen":"%s"}"""
                .formatted(reference, channel, amount, account);
    }

    private MvcResult pay(String auth, String credit, String body) throws Exception {
        return mvc.perform(post("/credits/" + credit + "/payments").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private JsonNode creditOf(String credit) throws Exception {
        String content = mvc.perform(get("/credits/" + credit).header("Authorization", APP))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(content);
    }

    @Test
    void rejectsMissingOrInvalidCredentials() throws Exception {
        mvc.perform(get("/credits/LI-000101")).andExpect(status().isUnauthorized());
        mvc.perform(get("/credits/LI-000101").header("Authorization", "Bearer wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/credits/LI-000101/payments").contentType(MediaType.APPLICATION_JSON)
                .content(body("APP", "R-401", "1.00", "4152887799031"))).andExpect(status().isUnauthorized());
    }

    @Test
    void appliesPaymentAndReflectsItImmediatelyInTheCreditQuery() throws Exception {
        MvcResult result = pay(APP, "LI-000150", body("APP", "APP-APPLY-1", "200000.00", "4152887799031"));

        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        JsonNode payment = json.readTree(result.getResponse().getContentAsString());
        assertThat(payment.get("estado_pago").asText()).isEqualTo("APLICADO");
        assertThat(payment.get("aplicacion").get(0).get("concepto").asText()).isEqualTo("SEGURO");
        assertThat(payment.get("aplicacion").get(1).get("concepto").asText()).isEqualTo("INTERES_CORRIENTE");
        assertThat(payment.get("aplicacion").get(2).get("concepto").asText()).isEqualTo("CAPITAL_CUOTA");
        assertThat(result.getResponse().getContentAsString()).doesNotContain("4152887799031");

        JsonNode credit = creditOf("LI-000150");
        assertThat(credit.get("saldo_capital").asText()).isEqualTo("8852190.67");
        assertThat(credit.get("valor_exigible").asText()).isEqualTo("842190.67");
        assertThat(credit.get("documento_cliente").asText()).isEqualTo("******8856");
    }

    @Test
    void retryWithSameReferenceReturnsOriginalPaymentWithoutApplyingItTwice() throws Exception {
        String request = body("WEB", "WEB-RETRY-1", "100000.00", "0057120044518");

        MvcResult first = pay(WEB, "LI-000164", request);
        MvcResult retry = pay(WEB, "LI-000164", request);

        assertThat(first.getResponse().getStatus()).isEqualTo(201);
        assertThat(retry.getResponse().getStatus()).isEqualTo(200);
        assertThat(json.readTree(retry.getResponse().getContentAsString()).get("id_pago"))
                .isEqualTo(json.readTree(first.getResponse().getContentAsString()).get("id_pago"));
        assertThat(creditOf("LI-000164").get("saldo_total").asText()).isEqualTo("2544460.13");
        Integer rows = jdbc.queryForObject(
                "select count(*) from payments where channel='WEB' and channel_reference='WEB-RETRY-1'", Integer.class);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void reusingAReferenceForADifferentPaymentIsRejected() throws Exception {
        pay(APP, "LI-000199", body("APP", "APP-REUSE-1", "10000.00", "4152887799031"));

        MvcResult conflicting = pay(APP, "LI-000199", body("APP", "APP-REUSE-1", "20000.00", "4152887799031"));

        assertThat(conflicting.getResponse().getStatus()).isEqualTo(422);
    }

    @Test
    void concurrentRetriesOfTheSameReferenceCreateASinglePayment() throws Exception {
        String request = body("APP", "APP-RACE-1", "50000.00", "4152887799031");

        List<Integer> statuses = runConcurrently(12, i -> pay(APP, "LI-000213", request).getResponse().getStatus());

        assertThat(statuses).allMatch(s -> s == 200 || s == 201);
        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1);
        Integer rows = jdbc.queryForObject(
                "select count(*) from payments where channel_reference='APP-RACE-1'", Integer.class);
        assertThat(rows).isEqualTo(1);
        assertThat(creditOf("LI-000213").get("saldo_total").asText()).isEqualTo("23241590.85");
    }

    @Test
    void concurrentPaymentsOnTheSameCreditAreSerializedWithoutLostUpdates() throws Exception {
        String before = creditOf("LI-000220").get("saldo_total").asText();

        List<Integer> statuses = runConcurrently(10,
                i -> pay(APP, "LI-000220", body("APP", "APP-SERIAL-" + i, "10000.00", "4152887799031"))
                        .getResponse().getStatus());

        assertThat(statuses).containsOnly(201);
        String after = creditOf("LI-000220").get("saldo_total").asText();
        assertThat(new java.math.BigDecimal(before).subtract(new java.math.BigDecimal(after)))
                .isEqualByComparingTo("100000.00");
    }

    @Test
    void validationAndBusinessErrors() throws Exception {
        assertThat(pay(APP, "LI-000999", body("APP", "APP-404", "1.00", "4152887799031")).getResponse().getStatus())
                .isEqualTo(404);
        assertThat(pay(APP, "LI-000101", body("APP", "APP-BAD-1", "-5", "4152887799031")).getResponse().getStatus())
                .isEqualTo(400);
        assertThat(pay(APP, "LI-000101", body("APP", "APP-BAD-2", "10.123", "4152887799031")).getResponse()
                .getStatus()).isEqualTo(400);
        assertThat(pay(APP, "LI-000101", body("APP", "APP-BAD-3", "10", "12ab")).getResponse().getStatus())
                .isEqualTo(400);
        assertThat(pay(APP, "LI-000101", body("OTRO", "APP-BAD-4", "10", "4152887799031")).getResponse()
                .getStatus()).isEqualTo(400);
        assertThat(pay(APP, "LI-000108", body("APP", "APP-CANC-1", "10.00", "4152887799031")).getResponse()
                .getStatus()).isEqualTo(422);
        assertThat(pay(APP, "LI-000185", body("APP", "APP-OVER-1", "99999999.00", "4152887799031")).getResponse()
                .getStatus()).isEqualTo(422);
        assertThat(pay(APP, "LI-000101", body("WEB", "WEB-MISMATCH", "10.00", "4152887799031")).getResponse()
                .getStatus()).isEqualTo(403);
    }

    @Test
    void errorsNeverLeakTheDocumentOrTheAccount() throws Exception {
        MvcResult cancelled = pay(APP, "LI-000108", body("APP", "APP-LEAK-1", "10.00", "4152887799031"));

        String content = cancelled.getResponse().getContentAsString();
        assertThat(content).doesNotContain("4152887799031").doesNotContain("1017225639");
    }

    @Test
    void storesTheSourceAccountEncryptedKeepingOnlyLastFourDigits() throws Exception {
        pay(APP, "LI-000157", body("APP", "APP-ENC-1", "10000.00", "4152887799031"));

        String stored = jdbc.queryForObject(
                "select source_account_encrypted from payments where channel_reference='APP-ENC-1'", String.class);
        String last4 = jdbc.queryForObject(
                "select source_account_last4 from payments where channel_reference='APP-ENC-1'", String.class);

        assertThat(stored).doesNotContain("4152887799031").isNotBlank();
        assertThat(last4).isEqualTo("9031");
    }

    @Test
    void spanishContractPathsRemainAvailableAsAliases() throws Exception {
        mvc.perform(get("/credits/LI-000101").header("Authorization", APP)).andExpect(status().isOk());
        mvc.perform(get("/credits/LI-000101/payments").header("Authorization", APP)).andExpect(status().isOk());
        assertThat(pay(APP, "LI-000227", body("APP", "APP-ALIAS-1", "10000.00", "4152887799031"))
                .getResponse().getStatus()).isEqualTo(201);
        assertThat(mvc.perform(post("/credits/LI-000227/payments").header("Authorization", APP)
                .contentType(MediaType.APPLICATION_JSON).content(body("APP", "APP-ALIAS-2", "10000.00", "4152887799031")))
                .andReturn().getResponse().getStatus()).isEqualTo(201);
    }

    @Test
    void listsPaymentsWithTheirApplicationsFilteredByDate() throws Exception {
        pay(APP, "LI-000178", body("APP", "APP-LIST-1", "100000.00", "4152887799031"));
        String today = java.time.LocalDate.now(com.example.creditpayment.config.AppConfig.BUSINESS_ZONE).toString();

        mvc.perform(get("/credits/LI-000178/payments?desde=" + today + "&hasta=" + today).header("Authorization", APP))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].referencia_canal").value("APP-LIST-1"))
                .andExpect(jsonPath("$[0].aplicacion[0].concepto").value("SEGURO"));
        mvc.perform(get("/credits/LI-000178/payments?desde=2000-01-01&hasta=2000-01-31").header("Authorization", APP))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/credits/LI-000178/payments?desde=2026-02-01&hasta=2026-01-01").header("Authorization", APP))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/credits/LI-000178/payments?desde=not-a-date").header("Authorization", APP))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/credits/LI-999999/payments").header("Authorization", APP)).andExpect(status().isNotFound());
    }

    private <T> List<T> runConcurrently(int threads, ThrowingFunction<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<T>> calls = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int index = i;
                calls.add(() -> task.apply(index));
            }
            List<T> results = new ArrayList<>();
            for (Future<T> future : pool.invokeAll(calls)) {
                results.add(future.get());
            }
            return results.stream().collect(Collectors.toList());
        } finally {
            pool.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface ThrowingFunction<T> {
        T apply(int index) throws Exception;
    }
}
