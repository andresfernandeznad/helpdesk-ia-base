package dev.miacademia.pickups.grading;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Talks to the API as any client would. It knows nothing about the classes of the learner. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = { "carrier.url=http://localhost:1", "carrier.key=sin-usar" })
abstract class Api {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = new JsonMapper();

    @LocalServerPort
    private int port;

    static String newReference() {
        return "T-" + UUID.randomUUID().toString().substring(0, 8);
    }

    static String body(String reference, String shop, String collectAt) {
        return """
                {"reference":"%s","shop":"%s","address":"Calle Sol 3, 28001 Madrid","grams":800,"collectAt":"%s","notes":"En mano"}"""
                .formatted(reference, shop, collectAt);
    }

    /** Registers a pickup and returns its reference. */
    String registered() {
        String reference = newReference();
        HttpResponse<String> response = post("/pickups", body(reference, "tienda", "2026-05-04T10:00:00+02:00"));
        if (response.statusCode() != 201) {
            throw new AssertionError("No se ha podido registrar una recogida: " + response.statusCode() + " " + response.body());
        }
        return reference;
    }

    static String path(String reference) {
        return "/pickups/" + URLEncoder.encode(reference, StandardCharsets.UTF_8);
    }

    HttpResponse<String> get(String path) {
        return send("GET", path, null);
    }

    HttpResponse<String> post(String path, String json) {
        return send("POST", path, json);
    }

    HttpResponse<String> patch(String path, String json) {
        return send("PATCH", path, json);
    }

    HttpResponse<String> send(String method, String path, String json, String... headers) {
        HttpRequest.Builder request = request(path);
        if (json != null) {
            request.header("Content-Type", "application/json");
        }
        if (headers.length > 0) {
            request.headers(headers);
        }
        return send(request.method(method, json == null ? BodyPublishers.noBody() : BodyPublishers.ofString(json)).build());
    }

    HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(20));
    }

    static HttpResponse<String> send(HttpRequest request) {
        try {
            return HTTP.send(request, BodyHandlers.ofString());
        } catch (Exception e) {
            throw new AssertionError("La API no ha contestado a " + request.method() + " " + request.uri().getPath(), e);
        }
    }

    static JsonNode json(HttpResponse<String> response) {
        return JSON.readTree(response.body());
    }

    static String type(HttpResponse<?> response) {
        return response.headers().firstValue("Content-Type").orElse("(sin Content-Type)");
    }
}
