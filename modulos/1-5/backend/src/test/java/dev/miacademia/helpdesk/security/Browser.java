package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Behaves like the web application in a browser: it keeps the cookies and repeats the value of
 * XSRF-TOKEN in the X-XSRF-TOKEN header. Angular does the same without writing anything.
 */
final class Browser {

    private static final JsonMapper MAPPER = new JsonMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    final Map<String, String> cookies = new LinkedHashMap<>();
    /** Every Set-Cookie header received, whole. */
    final List<String> received = new ArrayList<>();
    private int port;
    private boolean sendsToken = true;

    Browser(Server server) {
        this.port = server.port();
    }

    /** The next requests go to another server, with the same cookies. */
    Browser movesTo(Server server) {
        this.port = server.port();
        return this;
    }

    /** What a page of another site achieves: the browser adds the cookies, but the page cannot read them. */
    Browser withoutToken() {
        sendsToken = false;
        return this;
    }

    HttpResponse<String> get(String path) {
        return send("GET", path, null, Map.of());
    }

    HttpResponse<String> post(String path, String body) {
        return send("POST", path, body, Map.of());
    }

    HttpResponse<String> delete(String path) {
        return send("DELETE", path, null, Map.of());
    }

    /** Changes a ticket from the version that it has now. */
    HttpResponse<String> patch(String id, String body) {
        long version = ((Number) Server.sql("select version from tickets where id = ?::uuid", id).getFirst().get("version")).longValue();
        return patch(id, '"' + Long.toString(version) + '"', body);
    }

    HttpResponse<String> patch(String id, String etag, String body) {
        return send("PATCH", "/tickets/" + id, body, Map.of("If-Match", etag, "Content-Type", "application/merge-patch+json"));
    }

    HttpResponse<String> login(String email, String password) {
        if (!cookies.containsKey("XSRF-TOKEN")) get("/session");
        return post("/session", MAPPER.writeValueAsString(Map.of("email", email, "password", password)));
    }

    /** Logs in, and fails the test if it is not possible. */
    Browser as(String email) {
        var response = login(email, Server.PASSWORD);
        assertThat(response.statusCode()).as("Entrar como %s. Respuesta: %s", email, response.body()).isEqualTo(200);
        return this;
    }

    HttpResponse<String> send(String method, String path, String body, Map<String, String> headers) {
        var all = new LinkedHashMap<String, String>();
        if (body != null) all.put("Content-Type", "application/json");
        if (sendsToken && cookies.containsKey("XSRF-TOKEN")) all.put("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        if (!cookies.isEmpty()) all.put("Cookie", cookies.entrySet().stream().map(c -> c.getKey() + "=" + c.getValue()).collect(Collectors.joining("; ")));
        all.putAll(headers);
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(10))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        all.forEach(request::header);
        try {
            var response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
            response.headers().allValues("Set-Cookie").forEach(this::keep);
            return response;
        } catch (IOException e) {
            throw new AssertionError("La API no ha respondido: " + e, e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private void keep(String header) {
        received.add(header);
        var pair = header.split(";", 2)[0].split("=", 2);
        if (pair[1].isEmpty() || header.toLowerCase().contains("max-age=0")) cookies.remove(pair[0]);
        else cookies.put(pair[0], pair[1]);
    }

    /** The cookie that keeps the session, whatever its name is. */
    String sessionCookie() {
        return received.stream().filter(header -> !header.startsWith("XSRF-TOKEN=") && !header.split(";", 2)[0].endsWith("=")).reduce((first, last) -> last)
                .orElseThrow(() -> new AssertionError("Al entrar no ha llegado ninguna cookie de sesión"));
    }

    static JsonNode json(HttpResponse<String> response) {
        return MAPPER.readTree(response.body());
    }
}
