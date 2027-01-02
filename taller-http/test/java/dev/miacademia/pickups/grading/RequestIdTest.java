package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class RequestIdTest extends Api {

    private String idOf(String path, String... headers) {
        return send("GET", path, null, headers).headers().firstValue("X-Request-Id").orElse("");
    }

    @Test
    void everyAnswerHasItsOwn() {
        assertThat(idOf("/pickups/FLOR-101")).isNotBlank().isNotEqualTo(idOf("/pickups/FLOR-101"));
        assertThat(idOf("/pickups/NO-EXISTE")).as("también en un 404").isNotBlank();
        assertThat(idOf("/nada")).as("también en una ruta que no existe").isNotBlank();
    }

    @Test
    void keepsTheOneThatArrives() {
        assertThat(idOf("/pickups/FLOR-101", "X-Request-Id", "panel-123")).isEqualTo("panel-123");
    }

    @Test
    void doesNotTrustStrangeOnes() {
        assertThat(idOf("/pickups/FLOR-101", "X-Request-Id", "a b;c=<script>")).isNotBlank().doesNotContain("<", " ");
        assertThat(idOf("/pickups/FLOR-101", "X-Request-Id", "a".repeat(5000))).hasSizeBetween(1, 200);
    }

    @Test
    void isInTheLog(CapturedOutput output) {
        send("POST", "/pickups", body(newReference(), "tienda", "2026-05-04T10:00:00+02:00"), "X-Request-Id", "traza-777");

        assertThat(output.getAll().lines().filter(line -> line.contains("Pickup registered"))).last().asString().contains("traza-777");
    }
}
