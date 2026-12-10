package com.example.creditpayment.adapters.out.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.creditpayment.application.port.LedgerGateway.LedgerRejectedException;
import com.example.creditpayment.application.port.LedgerGateway.LedgerUnavailableException;
import com.example.creditpayment.config.LedgerProperties;
import com.example.creditpayment.domain.model.Allocation;
import com.example.creditpayment.domain.model.PaymentConcept;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Contract of how this service consumes LedgerCentral (section 4.2 of the statement). */
class LedgerCentralClientContractTest {

    private final ObjectMapper json = new ObjectMapper();
    private MockWebServer server;
    private LedgerCentralClient client;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        LedgerProperties properties = new LedgerProperties();
        properties.setBaseUrl(server.url("/").toString());
        properties.setApiKey("secret-ledger-key");
        properties.setRequestTimeoutMs(400);
        client = new LedgerCentralClient(properties, json);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    void postSendsReferenceCreditValueAndConceptsWithApiKey() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(201).setBody("{\"id_movimiento\":\"MV-1\"}"));

        String id = client.createMovement("APP-5530912", "LI-000143", new BigDecimal("533080.89"),
                List.of(new Allocation(PaymentConcept.SEGURO, new BigDecimal("28080.00")),
                        new Allocation(PaymentConcept.MORA, new BigDecimal("80880.52"))));

        RecordedRequest request = server.takeRequest(1, TimeUnit.SECONDS);
        assertThat(id).isEqualTo("MV-1");
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getPath()).isEqualTo("/v1/movimientos");
        assertThat(request.getHeader("X-Api-Key")).isEqualTo("secret-ledger-key");
        assertThat(request.getHeader("Content-Type")).startsWith("application/json");
        JsonNode body = json.readTree(request.getBody().readUtf8());
        assertThat(body.get("referencia").asText()).isEqualTo("APP-5530912");
        assertThat(body.get("numero_credito").asText()).isEqualTo("LI-000143");
        assertThat(body.get("valor").asText()).isEqualTo("533080.89");
        assertThat(body.get("conceptos")).hasSize(2);
        assertThat(body.get("conceptos").get(0).get("concepto").asText()).isEqualTo("SEGURO");
        assertThat(body.get("conceptos").get(0).get("valor").asText()).isEqualTo("28080.00");
    }

    @Test
    void getQueriesByReferenceAndParsesMovements() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "[{\"id_movimiento\":\"MV-7\",\"referencia\":\"APP-1\",\"valor\":\"10.00\",\"fecha\":\"2026-10-30\"}]"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("[]"));

        assertThat(client.findMovementIds("APP-1")).containsExactly("MV-7");
        assertThat(client.findMovementIds("APP-2")).isEmpty();

        RecordedRequest request = server.takeRequest(1, TimeUnit.SECONDS);
        assertThat(request.getMethod()).isEqualTo("GET");
        assertThat(request.getPath()).isEqualTo("/v1/movimientos?referencia=APP-1");
        assertThat(request.getHeader("X-Api-Key")).isEqualTo("secret-ledger-key");
    }

    @Test
    void rateLimitAndMaintenanceAreRetryableFailures() {
        server.enqueue(new MockResponse().setResponseCode(429));
        server.enqueue(new MockResponse().setResponseCode(503));
        server.enqueue(new MockResponse().setResponseCode(503));

        assertThatThrownBy(() -> client.createMovement("R-1", "LI-1", BigDecimal.ONE, List.of()))
                .isInstanceOf(LedgerUnavailableException.class);
        assertThatThrownBy(() -> client.createMovement("R-1", "LI-1", BigDecimal.ONE, List.of()))
                .isInstanceOf(LedgerUnavailableException.class);
        assertThatThrownBy(() -> client.findMovementIds("R-1")).isInstanceOf(LedgerUnavailableException.class);
    }

    @Test
    void clientErrorsAreNotRetryable() {
        server.enqueue(new MockResponse().setResponseCode(400));

        assertThatThrownBy(() -> client.createMovement("R-1", "LI-1", BigDecimal.ONE, List.of()))
                .isInstanceOf(LedgerRejectedException.class);
    }

    @Test
    void slowResponseBecomesAnAmbiguousFailure() {
        server.enqueue(new MockResponse().setResponseCode(201).setBody("{\"id_movimiento\":\"MV-9\"}")
                .setBodyDelay(2, TimeUnit.SECONDS));

        assertThatThrownBy(() -> client.createMovement("R-1", "LI-1", BigDecimal.ONE, List.of()))
                .isInstanceOf(LedgerUnavailableException.class);
    }
}
