package com.example.creditpayment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.creditpayment.adapters.out.ledger.FakeLedgerCentral;
import com.example.creditpayment.adapters.out.ledger.FakeLedgerCentral.Mode;
import com.example.creditpayment.application.usecase.LedgerDispatcher;
import com.example.creditpayment.application.port.CreditRepository;
import com.example.creditpayment.application.port.LedgerOutbox;
import com.example.creditpayment.application.port.PaymentRepository;
import com.example.creditpayment.domain.model.Allocation;
import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.ExtraPaymentType;
import com.example.creditpayment.domain.model.Payment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LedgerOutboxFlowTest {

    private static final FakeLedgerCentral LEDGER = new FakeLedgerCentral();
    private static final String APP = "Bearer test-token-app";

    @DynamicPropertySource
    static void ledger(DynamicPropertyRegistry registry) {
        registry.add("app.ledger.base-url", LEDGER::url);
        registry.add("app.ledger.api-key", () -> "ledger-key");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:ledger-flow;DB_CLOSE_DELAY=-1;MODE=PostgreSQL");
    }

    @AfterAll
    static void stop() throws Exception {
        LEDGER.close();
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    LedgerDispatcher dispatcher;
    @Autowired
    CreditRepository credits;
    @Autowired
    PaymentRepository payments;
    @Autowired
    LedgerOutbox outbox;
    @Autowired
    PlatformTransactionManager transactionManager;

    @Test
    void flushedJpaWritesAndJdbcOutboxStillRollBackTogether() {
        BigDecimal before = credits.findByCreditNumber("LI-000164").orElseThrow().totalBalance();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            Credit credit = credits.findByCreditNumberForUpdate("LI-000164").orElseThrow();
            BigDecimal amount = new BigDecimal("200000.00");
            Payment payment = new Payment(UUID.randomUUID(), credit.getCreditNumber(), Channel.APP, "ROLLBACK-1",
                    amount, "encrypted-account", "9031", ExtraPaymentType.REDUCIR_CUOTA,
                    Instant.parse("2026-10-30T16:00:00Z"));
            payment.recordOutcome(credit.applyPayment(amount), credit);
            credits.save(credit);
            payments.save(payment);
            List<Allocation> concepts = payment.getApplications().stream()
                    .map(application -> new Allocation(application.getConcept(), application.getAmount())).toList();
            outbox.enqueue(payment.getId(), payment.getChannelReference(), payment.getCreditNumber(),
                    payment.getAmount(), concepts, payment.getCreatedAt());
            assertThat(jdbc.queryForObject("select count(*) from ledger_outbox where reference = 'ROLLBACK-1'",
                    Integer.class)).isEqualTo(1);
            status.setRollbackOnly();
        });

        assertThat(credits.findByCreditNumber("LI-000164").orElseThrow().totalBalance()).isEqualByComparingTo(before);
        assertThat(payments.findByChannelAndChannelReference(Channel.APP, "ROLLBACK-1")).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from ledger_outbox where reference = 'ROLLBACK-1'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from payment_applications a join payments p on a.payment_id = p.id "
                        + "where p.channel_reference = 'ROLLBACK-1'", Integer.class)).isZero();
    }

    private int pay(String credit, String reference, String amount) throws Exception {
        return mvc.perform(post("/credits/" + credit + "/payments").header("Authorization", APP)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"referencia_canal\":\"%s\",\"canal\":\"APP\",\"valor\":\"%s\",\"cuenta_origen\":\"4152887799031\"}"
                        .formatted(reference, amount))).andReturn().getResponse().getStatus();
    }

    private Map<String, Object> outboxRow(String reference) {
        return jdbc.queryForMap("select * from ledger_outbox where reference = ?", reference);
    }

    private void drain(String reference) throws Exception {
        for (int i = 0; i < 40; i++) {
            String status = (String) outboxRow(reference).get("STATUS");
            if (status.equals("SENT") || status.equals("FAILED")) {
                return;
            }
            dispatcher.runOnce();
            Thread.sleep(10);
        }
    }

    @Test
    void acceptedPaymentIsVisibleAndQueuedBeforeAnyLedgerCall() throws Exception {
        LEDGER.always("OUT-1", Mode.UNAVAILABLE);

        assertThat(pay("LI-000101", "OUT-1", "100000.00")).isEqualTo(201);

        assertThat(outboxRow("OUT-1").get("STATUS")).isEqualTo("PENDING");
        assertThat(LEDGER.postBodiesFor("OUT-1")).isEmpty();
        mvc.perform(get("/credits/LI-000101").header("Authorization", APP)).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo_total").value("35498500.62"));

        dispatcher.runOnce();
        assertThat(outboxRow("OUT-1").get("STATUS")).isEqualTo("PENDING");
        assertThat(LEDGER.movementsFor("OUT-1")).isEmpty();

        LEDGER.clear("OUT-1");
        drain("OUT-1");
        assertThat(outboxRow("OUT-1").get("STATUS")).isEqualTo("SENT");
        assertThat(LEDGER.movementsFor("OUT-1")).hasSize(1);
    }

    @Test
    void happyPathPostsExactlyOnceWithConcepts() throws Exception {
        pay("LI-000122", "OUT-2", "200000.00");
        // A channel retry must not enqueue a second ledger event.
        pay("LI-000122", "OUT-2", "200000.00");

        drain("OUT-2");

        assertThat(jdbc.queryForObject("select count(*) from ledger_outbox where reference = 'OUT-2'", Integer.class))
                .isEqualTo(1);
        assertThat(LEDGER.postBodiesFor("OUT-2")).hasSize(1);
        assertThat(LEDGER.postBodiesFor("OUT-2").get(0).get("conceptos").get(0).get("concepto").asText())
                .isEqualTo("SEGURO");
        assertThat(outboxRow("OUT-2").get("LEDGER_MOVEMENT_ID")).isEqualTo(LEDGER.movementsFor("OUT-2").get(0).id());
        assertThat(LEDGER.apiKeys()).contains("ledger-key");
    }

    @Test
    void rateLimitedPostIsRetriedAndStillRegisteredOnce() throws Exception {
        LEDGER.script("OUT-3", Mode.TOO_MANY_REQUESTS, Mode.UNAVAILABLE);
        pay("LI-000129", "OUT-3", "300000.00");

        drain("OUT-3");

        assertThat(outboxRow("OUT-3").get("STATUS")).isEqualTo("SENT");
        assertThat(LEDGER.movementsFor("OUT-3")).hasSize(1);
        assertThat(outboxRow("OUT-3").get("ATTEMPTS")).isEqualTo(3);
    }

    @Test
    void timeoutAfterLedgerCreatedTheMovementDoesNotPostAgain() throws Exception {
        LEDGER.script("OUT-4", Mode.CREATE_THEN_TIMEOUT);
        pay("LI-000136", "OUT-4", "50000.00");

        drain("OUT-4");

        assertThat(outboxRow("OUT-4").get("STATUS")).isEqualTo("SENT");
        assertThat(LEDGER.movementsFor("OUT-4")).hasSize(1);
        assertThat(LEDGER.postBodiesFor("OUT-4")).hasSize(1);
    }

    @Test
    void timeoutBeforeLedgerCreatedAnythingPostsOnceAfterReconciling() throws Exception {
        LEDGER.script("OUT-5", Mode.TIMEOUT_WITHOUT_CREATING);
        pay("LI-000143", "OUT-5", "50000.00");

        drain("OUT-5");

        assertThat(outboxRow("OUT-5").get("STATUS")).isEqualTo("SENT");
        assertThat(LEDGER.movementsFor("OUT-5")).hasSize(1);
    }

    @Test
    void permanentRejectionIsMarkedFailedForOperators() throws Exception {
        LEDGER.always("OUT-6", Mode.BAD_REQUEST);
        pay("LI-000157", "OUT-6", "50000.00");

        drain("OUT-6");

        assertThat(outboxRow("OUT-6").get("STATUS")).isEqualTo("FAILED");
        assertThat(LEDGER.movementsFor("OUT-6")).isEmpty();
    }

    @Test
    void concurrentDispatchersNeverSendTheSameMessageTwice() throws Exception {
        List<String> references = new java.util.ArrayList<>();
        String[] credits = {"LI-000164", "LI-000171", "LI-000178", "LI-000185", "LI-000192", "LI-000199"};
        for (int i = 0; i < 12; i++) {
            String reference = "OUT-7-" + i;
            references.add(reference);
            assertThat(pay(credits[i % credits.length], reference, "10000.00")).isEqualTo(201);
        }

        for (int round = 0; round < 5; round++) {
            CompletableFuture.allOf(CompletableFuture.runAsync(dispatcher::runOnce),
                    CompletableFuture.runAsync(dispatcher::runOnce),
                    CompletableFuture.runAsync(dispatcher::runOnce)).join();
        }

        for (String reference : references) {
            assertThat(LEDGER.movementsFor(reference)).as(reference).hasSize(1);
            assertThat(LEDGER.postBodiesFor(reference)).as(reference).hasSize(1);
        }
    }
}
