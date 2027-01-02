package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;

/** What the tests share. They talk to your application over HTTP and know nothing about its classes. */
abstract class SecurityTest {

    static final String ANA = "ana@example.com";
    static final String LUIS = "luis@example.com";
    static final String EVA = "eva@example.com";
    static final String PHONE = "600123123";

    /** Shared by all the tests, as the application is in production. */
    static Server server;

    @BeforeAll
    static void startOnce() {
        if (server == null) server = Server.start();
        Server.person(ANA, "COORDINATOR");
        Server.person(LUIS, "TECHNICIAN");
        Server.person(EVA, "TECHNICIAN");
    }

    static Browser browser() {
        return new Browser(server);
    }

    /** A customer registers an outage, without logging in. Returns its id. */
    static String ticket() {
        return ticket(PHONE);
    }

    static String ticket(String phone) {
        return ticket(phone, "Sin fibra en casa de Carmen");
    }

    static String ticket(String phone, String description) {
        var response = browser().send("POST", "/tickets", """
                {"category": "OUTAGE", "town": "Villanueva", "description": "%s", "contactPhone": %s}
                """.formatted(description, phone == null ? null : '"' + phone + '"'), Map.of("Idempotency-Key", '"' + UUID.randomUUID().toString() + '"'));
        assertThat(response.statusCode()).as("Registrar un aviso sin entrar. Respuesta: %s", response.body()).isEqualTo(201);
        return Browser.json(response).get("id").asString();
    }

    /** A new ticket that the coordinator has given to somebody. */
    static String ticketFor(String email) {
        var id = ticket();
        expect(200, browser().as(ANA).patch(id, "{\"assignee\": \"" + email + "\"}"));
        return id;
    }

    static HttpResponse<String> expect(int status, HttpResponse<String> response) {
        assertThat(response.statusCode()).as("%s %s. Respuesta: %s", response.request().method(), response.request().uri().getPath(), response.body()).isEqualTo(status);
        if (status >= 400) assertThat(response.headers().firstValue("Content-Type").orElse("")).as("Los errores siguen el contrato").startsWith("application/problem+json");
        return response;
    }
}
