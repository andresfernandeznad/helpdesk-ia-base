package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ExportTest extends Api {

    @Test
    void answersAtOnceAndFinishesLater() throws InterruptedException {
        Instant start = Instant.now();

        var accepted = post("/exports", "{\"shop\":\"floristeria\"}");

        assertThat(accepted.statusCode()).isEqualTo(202);
        assertThat(Duration.between(start, Instant.now())).as("no espera al fichero").isLessThan(Duration.ofMillis(1500));
        String location = accepted.headers().firstValue("Location").orElse("");
        assertThat(location).contains("/exports/");
        location = location.substring(location.indexOf("/exports/"));

        var running = json(get(location));
        assertThat(running.path("status").asString()).isEqualTo("EN_CURSO");
        assertThat(get(location + "/file").statusCode()).as("todavía no hay fichero").isEqualTo(409);

        Instant limit = Instant.now().plusSeconds(10);
        var job = running;
        while (job.path("status").asString().equals("EN_CURSO") && Instant.now().isBefore(limit)) {
            Thread.sleep(200);
            job = json(get(location));
        }
        assertThat(job.path("status").asString()).isEqualTo("LISTA");
        var file = get(job.path("file").asString());
        assertThat(file.statusCode()).isEqualTo(200);
        assertThat(type(file)).startsWith("text/csv");
        assertThat(file.body()).startsWith("referencia;direccion;estado").contains("FLOR-101").doesNotContain("LIBRO-7");
    }

    @Test
    void anUnknownJobIs404() {
        assertThat(get("/exports/no-existe").statusCode()).isEqualTo(404);
    }

    @Test
    void needsAShop() {
        assertThat(post("/exports", "{}").statusCode()).isEqualTo(400);
    }
}
