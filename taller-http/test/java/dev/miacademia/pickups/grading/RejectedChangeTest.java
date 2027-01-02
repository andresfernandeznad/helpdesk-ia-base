package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** FLOR-102 is one of the sample pickups, and the courier already has it. */
class RejectedChangeTest extends Api {

    @Test
    void cancellingACollectedPickupIsNotASuccess() {
        var response = post("/pickups/FLOR-102/cancel", null);

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(type(response)).startsWith("application/problem+json");
        assertThat(json(get("/pickups/FLOR-102")).path("status").asString()).isEqualTo("RECOGIDA");
    }

    @Test
    void changingACollectedPickupIsNotASuccess() {
        var response = patch("/pickups/FLOR-102", "{\"notes\":\"Otra\"}");

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(type(response)).startsWith("application/problem+json");
    }

    @Test
    void changingACancelledPickupIsNotASuccess() {
        String path = path(registered());

        assertThat(post(path + "/cancel", null).statusCode()).isEqualTo(200);
        assertThat(patch(path, "{\"notes\":\"Otra\"}").statusCode()).isEqualTo(409);
    }
}
