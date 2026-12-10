package com.example.creditpayment.adapters.out.ledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/**
 * Simulates LedgerCentral: every POST creates a new movement (no idempotency) and failures can be scripted per
 * reference, including the dangerous case where the movement is created but the response never arrives.
 */
public class FakeLedgerCentral implements AutoCloseable {

    public enum Mode { OK, TOO_MANY_REQUESTS, UNAVAILABLE, CREATE_THEN_TIMEOUT, TIMEOUT_WITHOUT_CREATING, BAD_REQUEST }

    public record Movement(String id, String reference) {
    }

    private final ObjectMapper json = new ObjectMapper();
    private final MockWebServer server = new MockWebServer();
    private final List<Movement> movements = new CopyOnWriteArrayList<>();
    private final List<JsonNode> postBodies = new CopyOnWriteArrayList<>();
    private final List<String> apiKeys = new CopyOnWriteArrayList<>();
    private final Map<String, Deque<Mode>> scripts = new ConcurrentHashMap<>();
    private final Map<String, Mode> permanent = new ConcurrentHashMap<>();

    public FakeLedgerCentral() {
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                try {
                    return handle(request);
                } catch (IOException e) {
                    return new MockResponse().setResponseCode(500);
                }
            }
        });
        try {
            server.start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public String url() {
        return server.url("/").toString();
    }

    public void script(String reference, Mode... modes) {
        Deque<Mode> queue = new ArrayDeque<>(List.of(modes));
        scripts.put(reference, queue);
    }

    public void always(String reference, Mode mode) {
        permanent.put(reference, mode);
    }

    public void clear(String reference) {
        permanent.remove(reference);
        scripts.remove(reference);
    }

    public List<Movement> movementsFor(String reference) {
        return movements.stream().filter(m -> m.reference().equals(reference)).toList();
    }

    public List<JsonNode> postBodiesFor(String reference) {
        return postBodies.stream().filter(b -> b.path("referencia").asText().equals(reference)).toList();
    }

    public List<String> apiKeys() {
        return new ArrayList<>(apiKeys);
    }

    private Mode nextMode(String reference) {
        Mode fixed = permanent.get(reference);
        if (fixed != null) {
            return fixed;
        }
        Deque<Mode> queue = scripts.get(reference);
        Mode next = queue == null ? null : queue.pollFirst();
        return next == null ? Mode.OK : next;
    }

    private MockResponse handle(RecordedRequest request) throws IOException {
        apiKeys.add(String.valueOf(request.getHeader("X-Api-Key")));
        String path = request.getPath();
        if ("POST".equals(request.getMethod()) && path.equals("/v1/movimientos")) {
            JsonNode body = json.readTree(request.getBody().readUtf8());
            postBodies.add(body);
            String reference = body.path("referencia").asText();
            return switch (nextMode(reference)) {
                case TOO_MANY_REQUESTS -> new MockResponse().setResponseCode(429);
                case UNAVAILABLE -> new MockResponse().setResponseCode(503);
                case BAD_REQUEST -> new MockResponse().setResponseCode(400);
                case TIMEOUT_WITHOUT_CREATING -> created("late").setBodyDelay(3, TimeUnit.SECONDS);
                case CREATE_THEN_TIMEOUT -> created(create(reference)).setBodyDelay(3, TimeUnit.SECONDS);
                case OK -> created(create(reference));
            };
        }
        if ("GET".equals(request.getMethod()) && path.startsWith("/v1/movimientos?referencia=")) {
            String reference = java.net.URLDecoder.decode(path.substring(path.indexOf('=') + 1),
                    java.nio.charset.StandardCharsets.UTF_8);
            var array = json.createArrayNode();
            movementsFor(reference).forEach(m -> array.addObject().put("id_movimiento", m.id())
                    .put("referencia", m.reference()).put("valor", "1.00").put("fecha", "2026-10-30"));
            return new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
                    .setBody(array.toString());
        }
        return new MockResponse().setResponseCode(404);
    }

    private String create(String reference) {
        String id = "MV-" + UUID.randomUUID().toString().substring(0, 8);
        movements.add(new Movement(id, reference));
        return id;
    }

    private MockResponse created(String id) {
        return new MockResponse().setResponseCode(201).setHeader("Content-Type", "application/json")
                .setBody("{\"id_movimiento\":\"" + id + "\"}");
    }

    @Override
    public void close() throws IOException {
        server.shutdown();
    }
}
