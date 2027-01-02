package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MisspelledFieldTest extends Api {

    @Test
    void aChangeThatIsNotUnderstoodIsRejected() {
        var response = patch(path(registered()), "{\"adress\":\"Calle Luna 9, 28004 Madrid\"}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(type(response)).startsWith("application/problem+json");
        assertThat(response.body()).contains("adress");
    }

    @Test
    void alsoWhenRegistering() {
        String reference = newReference();
        String body = body(reference, "tienda", "2026-05-04T10:00:00+02:00").replace("notes", "note");

        assertThat(post("/pickups", body).statusCode()).isEqualTo(400);
        assertThat(get(path(reference)).statusCode()).isEqualTo(404);
    }

    @Test
    void stillChangesOnlyWhatArrives() {
        String path = path(registered());

        assertThat(patch(path, "{\"notes\":\"Por la tarde\"}").statusCode()).isEqualTo(200);
        assertThat(json(get(path)).path("notes").asString()).isEqualTo("Por la tarde");
        assertThat(json(get(path)).path("address").asString()).isEqualTo("Calle Sol 3, 28001 Madrid");
    }
}
