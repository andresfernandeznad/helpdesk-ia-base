package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class CarrierLabelTest extends CarrierApi {

    @Test
    void asksForTheLabel() {
        String reference = registered();

        var response = label(reference);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).path("tracking").asString()).isEqualTo("TR1ES");
        assertThat(json(response).path("state").asString()).isEqualTo("CREADA");
        assertThat(carrier.calls).hasSize(1);
        var call = carrier.calls.getFirst();
        assertThat(call.method() + " " + call.path()).isEqualTo("POST /v1/labels");
        assertThat(call.authorization()).isEqualTo("Bearer clave-secreta-777");
        assertThat(call.key()).as("Idempotency-Key").isNotBlank();
        var sent = new JsonMapper().readTree(call.body());
        assertThat(sent.path("external_ref").asString()).isEqualTo(reference);
        assertThat(sent.path("address").asString()).isEqualTo("Calle Sol 3, 28001 Madrid");
        assertThat(sent.path("weight_g").asInt()).isEqualTo(800);
    }

    @Test
    void theirNamesStayOutside() {
        assertThat(label(registered()).body()).doesNotContain("label_id", "price_cents", "CREATED");
    }

    @Test
    void askingAgainGivesTheSameLabel() {
        String reference = registered();
        label(reference);

        var again = label(reference);

        assertThat(again.statusCode()).isEqualTo(200);
        assertThat(json(again).path("tracking").asString()).isEqualTo("TR1ES");
        assertThat(carrier.calls).hasSize(1);
    }

    @Test
    void eachPickupHasItsOwnKey() {
        label(registered());
        label(registered());

        assertThat(carrier.calls).extracting(CarrierStub.Call::key).doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @CsvSource({ "CREATED, CREADA", "COLLECTED, RECOGIDA", "DELIVERED, ENTREGADA", "AT_CUSTOMS, EN_TRAMITE" })
    void translatesTheState(String theirs, String ours) {
        carrier.then(CarrierStub.label(theirs));

        assertThat(json(label(registered())).path("state").asString()).isEqualTo(ours);
    }

    @Test
    void aNewFieldOfTheirsBreaksNothing() {
        carrier.then(CarrierStub.json(201, "{\"label_id\":\"L-1\",\"tracking\":{\"code\":\"TR1ES\",\"state\":\"CREATED\",\"eta\":null},\"carbon_g\":120}"));

        assertThat(label(registered()).statusCode()).isEqualTo(201);
    }

    @Test
    void onlyForPickupsThatCanLeave() {
        String cancelled = registered();
        post(path(cancelled) + "/cancel", null);

        assertThat(label("NO-EXISTE").statusCode()).isEqualTo(404);
        assertThat(label(cancelled).statusCode()).isEqualTo(409);
        assertThat(carrier.calls).isEmpty();
    }
}
