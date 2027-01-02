package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeAll;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Talks to the running application over HTTP and knows nothing about its classes: organize your
 * code as you like. Every response is also checked against the contract.
 */
abstract class ApiTest {

    static final String JSON = "application/json";
    static final String MERGE_PATCH = "application/merge-patch+json";

    private static final Contract CONTRACT = Contract.original();
    private static final JsonMapper MAPPER = new JsonMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    /** Shared by all the tests, as the application is in production. */
    private static Server shared;

    @BeforeAll
    static void startOnce() {
        if (shared == null) shared = Server.start();
        for (var name : List.of("ana", "luis", "marta")) Server.agent(name + "@example.com");
        for (int i = 0; i < 10; i++) Server.agent("persona" + i + "@example.com");
    }

    /** The server that receives the next request. */
    int port() {
        return shared.port();
    }

    // --- Requests ---

    HttpResponse<String> post(String key, String body) {
        var request = request("/tickets").header("Content-Type", JSON).POST(HttpRequest.BodyPublishers.ofString(body));
        if (key != null) request.header("Idempotency-Key", key);
        return checked("POST", "/tickets", send(request));
    }

    HttpResponse<String> get(String id) {
        return checked("GET", "/tickets/{id}", send(request("/tickets/" + id)));
    }

    HttpResponse<String> getIfNoneMatch(String id, String etag) {
        return checked("GET", "/tickets/{id}", send(request("/tickets/" + id).header("If-None-Match", etag)));
    }

    HttpResponse<String> patch(String id, String etag, String body) {
        return patch(id, etag, MERGE_PATCH, body);
    }

    HttpResponse<String> patch(String id, String etag, String contentType, String body) {
        var request = request("/tickets/" + id).header("Content-Type", contentType)
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body));
        if (etag != null) request.header("If-Match", etag);
        return checked("PATCH", "/tickets/{id}", send(request));
    }

    /** Outside the 1.0.0 contract: the learner extends it. */
    HttpResponse<String> list(String query) {
        return send(request("/tickets" + query));
    }

    HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port()).resolve(path)).timeout(Duration.ofSeconds(10));
    }

    HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new AssertionError("La API no ha respondido: " + e, e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private HttpResponse<String> checked(String method, String path, HttpResponse<String> response) {
        CONTRACT.check(method, path, response);
        return response;
    }

    // --- Shortcuts ---

    static String newKey() {
        return '"' + UUID.randomUUID().toString() + '"';
    }

    static String outage(String town) {
        return """
                {"category": "OUTAGE", "town": "%s", "description": "Sin fibra desde las 21:40", "contactPhone": "600000000"}
                """.formatted(town);
    }

    /** A new ticket that exists for sure. */
    HttpResponse<String> created() {
        return created(outage("Villanueva"));
    }

    HttpResponse<String> created(String body) {
        var response = post(newKey(), body);
        assertThat(response.statusCode()).as("Registrar un aviso correcto. Respuesta: %s", response.body()).isEqualTo(201);
        return response;
    }

    static JsonNode json(HttpResponse<String> response) {
        return MAPPER.readTree(response.body());
    }

    static String id(HttpResponse<String> response) {
        return json(response).get("id").asString();
    }

    static String etag(HttpResponse<String> response) {
        return response.headers().firstValue("ETag").orElseThrow(() -> new AssertionError("Falta la cabecera ETag"));
    }

    static List<String> invalidFields(HttpResponse<String> response) {
        return json(response).get("errors").valueStream().map(error -> error.get("field").asString()).toList();
    }

    /** Sends all the requests at the same instant. */
    static List<HttpResponse<String>> atOnce(List<Callable<HttpResponse<String>>> calls) throws Exception {
        var start = new CyclicBarrier(calls.size());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<HttpResponse<String>>> futures = new ArrayList<>();
            for (var call : calls) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            List<HttpResponse<String>> responses = new ArrayList<>();
            for (var future : futures) {
                try {
                    responses.add(future.get());
                } catch (java.util.concurrent.ExecutionException e) {
                    if (e.getCause() instanceof AssertionError failure) throw failure;
                    throw e;
                }
            }
            return responses;
        }
    }
}
