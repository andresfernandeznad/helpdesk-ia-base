package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UnreadableDateTest extends Api {

    @Test
    void saysWhichFieldIsWrong() {
        var response = post("/pickups", body(newReference(), "tienda", "04/05/2026 10:00"));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(type(response)).startsWith("application/problem+json");
        assertThat(response.body()).contains("collectAt");
    }

    @Test
    void doesNotShowTheInsides() {
        var response = post("/pickups", body(newReference(), "tienda", "04/05/2026 10:00"));

        assertThat(response.body()).doesNotContainIgnoringCase("exception").doesNotContain("java.", "jackson", "dev.miacademia");
    }

    @Test
    void stillAcceptsAGoodDate() {
        assertThat(post("/pickups", body(newReference(), "tienda", "2026-05-04T10:00:00+02:00")).statusCode()).isEqualTo(201);
    }
}
