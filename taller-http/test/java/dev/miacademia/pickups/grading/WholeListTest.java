package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WholeListTest extends Api {

    @Test
    void hasEveryPickup() {
        var response = get("/pickups?shop=floristeria");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).findValuesAsString("reference")).contains("FLOR-101", "FLOR-102", "FLOR-103");
    }

    @Test
    void longNotesAreStillCut() {
        String shop = newReference();
        post("/pickups", body(shop, shop, "2026-05-04T10:00:00+02:00").replace("En mano", "x".repeat(60)));

        assertThat(json(get("/pickups?shop=" + shop)).get(0).path("notes").asString()).isEqualTo("x".repeat(40));
    }
}
