package dev.miacademia.routes.correccion;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import dev.miacademia.routes.RoutesApplication;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootVersion;
import org.springframework.context.ConfigurableApplicationContext;

/** Talks to the running program through HTTP, so it does not depend on any class that moves between versions. */
@DisplayName("Sube de versión sin que nadie lo note")
class UpgradeTest {

    private static HttpServer holidays;
    private static ConfigurableApplicationContext app;

    @BeforeAll
    static void start() throws Exception {
        holidays = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        holidays.createContext("/holidays/2026", exchange -> {
            byte[] body = "[\"2026-04-03\",\"2026-04-08\"]".getBytes(UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        holidays.start();
        app = SpringApplication.run(RoutesApplication.class, "--server.port=0",
                "--holidays.url=http://localhost:" + holidays.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        if (app != null) app.close();
        if (holidays != null) holidays.stop(0);
    }

    private static HttpResponse<String> get(String path) throws Exception {
        var uri = URI.create("http://localhost:" + app.getEnvironment().getProperty("local.server.port") + path);
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void runsOnSpringBoot4() {
        assertThat(SpringBootVersion.getVersion()).as("Versión de Spring Boot").startsWith("4.");
    }

    @Test
    void theJsonIsTheSame() throws Exception {
        var norte = get("/routes/norte?from=2026-03-31");
        assertThat(norte.statusCode()).as("Estado de GET /routes/norte").isEqualTo(200);
        assertThat(norte.body().replaceAll("\\s", "")).as("JSON de la ruta norte, campo a campo")
                .contains("\"zone\":\"norte\"")
                .contains("\"next_deliveries\":[\"2026-03-31\",\"2026-04-07\",\"2026-04-10\"]")
                .contains("\"cutoff\":\"17:30:00\"")
                .contains("\"surcharge\":\"0.00\"")
                .doesNotContain("nextDeliveries")
                .doesNotContain("notice");

        assertThat(get("/routes/sierra?from=2026-04-02").body()).as("JSON de la ruta de la sierra")
                .contains("[\"2026-04-15\",\"2026-04-22\",\"2026-04-29\"]")
                .contains("\"surcharge\":\"3.50\"")
                .contains("\"notice\":\"Con nieve, al día siguiente\"");
    }

    @Test
    void theErrorsAreTheSame() throws Exception {
        assertThat(get("/routes/luna").statusCode()).as("Una zona que no existe").isEqualTo(404);
        assertThat(get("/routes/norte?from=ayer").statusCode()).as("Una fecha que no lo es").isEqualTo(400);
    }
}
