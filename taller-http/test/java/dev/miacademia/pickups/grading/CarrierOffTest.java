package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Nobody listens at the address of the carrier. */
class CarrierOffTest extends Api {

    @Test
    void is503() {
        var response = post(path(registered()) + "/label", null);

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(type(response)).startsWith("application/problem+json");
        assertThat(response.headers().firstValue("Retry-After")).isPresent();
    }
}
