package com.example.creditpayment.adapters.out.ledger;

import com.example.creditpayment.application.port.LedgerGateway;
import com.example.creditpayment.config.LedgerProperties;
import com.example.creditpayment.domain.model.Allocation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/** HTTP client for LedgerCentral (POST /v1/movimientos, GET /v1/movimientos?referencia=). */
@Component
public class LedgerCentralClient implements LedgerGateway {

    private final HttpClient http;
    private final ObjectMapper json;
    private final String baseUrl;
    private final String apiKey;
    private final Duration requestTimeout;

    public LedgerCentralClient(LedgerProperties properties, ObjectMapper json) {
        this.json = json;
        this.baseUrl = properties.getBaseUrl().replaceAll("/+$", "");
        this.apiKey = properties.getApiKey();
        this.requestTimeout = Duration.ofMillis(properties.getRequestTimeoutMs());
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()))
                .version(HttpClient.Version.HTTP_1_1).build();
    }

    @Override
    public String createMovement(String reference, String creditNumber, BigDecimal amount,
                                 List<Allocation> concepts) {
        ObjectNode body = json.createObjectNode().put("referencia", reference)
                .put("numero_credito", creditNumber).put("valor", amount.toPlainString());
        ArrayNode array = body.putArray("conceptos");
        concepts.forEach(c -> array.addObject().put("concepto", c.concept().name())
                .put("valor", c.amount().toPlainString()));
        HttpRequest request = request("/v1/movimientos").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() != 201) {
            throw failure(response.statusCode());
        }
        return parse(response.body()).path("id_movimiento").asText();
    }

    @Override
    public List<String> findMovementIds(String reference) {
        String query = URLEncoder.encode(reference, StandardCharsets.UTF_8);
        HttpResponse<String> response = send(request("/v1/movimientos?referencia=" + query).GET().build());
        if (response.statusCode() != 200) {
            throw failure(response.statusCode());
        }
        List<String> ids = new ArrayList<>();
        parse(response.body()).forEach(node -> ids.add(node.path("id_movimiento").asText()));
        return ids;
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(requestTimeout)
                .header("X-Api-Key", apiKey).header("Accept", "application/json");
    }

    private HttpResponse<String> send(HttpRequest request) {
        // HttpRequest.timeout only covers the response headers; the future deadline bounds the whole exchange.
        CompletableFuture<HttpResponse<String>> call = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        try {
            return call.get(requestTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            call.cancel(true);
            throw new LedgerUnavailableException("LedgerCentral call timed out", e);
        } catch (ExecutionException e) {
            throw new LedgerUnavailableException("LedgerCentral call failed: "
                    + e.getCause().getClass().getSimpleName(), e.getCause());
        } catch (InterruptedException e) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            throw new LedgerUnavailableException("Interrupted while calling LedgerCentral", e);
        }
    }

    private static RuntimeException failure(int status) {
        if (status == 429 || status >= 500) {
            return new LedgerUnavailableException("LedgerCentral responded " + status, null);
        }
        return new LedgerRejectedException("LedgerCentral rejected the request with " + status);
    }

    private JsonNode parse(String body) {
        try {
            return json.readTree(body);
        } catch (IOException e) {
            throw new LedgerUnavailableException("Unreadable LedgerCentral response", e);
        }
    }
}
