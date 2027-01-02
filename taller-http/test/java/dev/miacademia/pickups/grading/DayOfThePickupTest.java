package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DayOfThePickupTest extends Api {

    @ParameterizedTest
    @CsvSource({
            "2026-05-05T00:30:00+02:00, 2026-05-05",
            "2026-05-04T23:59:00+02:00, 2026-05-04",
            "2026-01-10T00:30:00+01:00, 2026-01-10",
            "2026-05-04T22:30:00Z,      2026-05-05",
            "2026-05-04T20:00:00-05:00, 2026-05-05",
    })
    void isTheDayInSpain(String collectAt, String day) {
        String shop = newReference();
        post("/pickups", body(shop, shop, collectAt));

        assertThat(json(get(path(shop))).path("day").asString()).isEqualTo(day);
        assertThat(json(get("/pickups?shop=" + shop + "&day=" + day)).size()).as("recogidas de ese día").isEqualTo(1);
    }
}
