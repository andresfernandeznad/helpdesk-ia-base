package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AddressMigrationTest extends Api {

    private static final String LOCATION = "\"location\":{\"street\":\"Calle Sol 3\",\"postcode\":\"28001\",\"city\":\"Madrid\"}";
    private static final String OLD = "\"address\":\"Calle Sol 3, 28001 Madrid\"";

    private static String modern(String reference) {
        return body(reference, "tienda", "2026-05-04T10:00:00+02:00").replace(OLD, LOCATION);
    }

    private static void assertDeprecated(HttpResponse<String> response) {
        assertThat(response.headers().firstValue("Deprecation").orElse("")).as("Deprecation").isEqualTo("@1782864000");
        assertThat(response.headers().firstValue("Sunset").orElse("")).as("Sunset").matches("Sun, 31 Jan 2027 \\d{2}:\\d{2}:\\d{2} GMT");
    }

    @Test
    void theOldWayStillWorksAndWarns() {
        var response = post("/pickups", body(newReference(), "tienda", "2026-05-04T10:00:00+02:00"));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).path("address").asString()).isEqualTo("Calle Sol 3, 28001 Madrid");
        assertDeprecated(response);
        assertDeprecated(patch(path(registered()), "{\"address\":\"Calle Luna 9, 28004 Madrid\"}"));
    }

    @Test
    void theNewWayDoesNotWarnAndOldReadersUnderstandIt() {
        String reference = newReference();

        var response = post("/pickups", modern(reference));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.headers().firstValue("Deprecation")).isEmpty();
        var saved = json(get(path(reference)));
        assertThat(saved.path("location").path("postcode").asString()).isEqualTo("28001");
        assertThat(saved.path("address").asString()).isEqualTo("Calle Sol 3, 28001 Madrid");
    }

    @Test
    void theListHasBothToo() {
        String shop = newReference();
        post("/pickups", modern(shop).replace("\"tienda\"", "\"" + shop + "\""));

        var first = json(get("/pickups?shop=" + shop)).get(0);

        assertThat(first.path("location").path("city").asString()).isEqualTo("Madrid");
        assertThat(first.path("address").asString()).isEqualTo("Calle Sol 3, 28001 Madrid");
    }

    @Test
    void changingOneChangesTheOther() {
        String reference = newReference();
        post("/pickups", modern(reference));

        patch(path(reference), "{\"address\":\"Calle Luna 9, 28004 Madrid\"}");

        var saved = json(get(path(reference)));
        assertThat(saved.path("address").asString()).isEqualTo("Calle Luna 9, 28004 Madrid");
        assertThat(saved.path("location").path("street").asString("")).as("la dirección anterior no puede quedarse").isNotEqualTo("Calle Sol 3");

        patch(path(reference), "{" + LOCATION + "}");
        assertThat(json(get(path(reference))).path("address").asString()).isEqualTo("Calle Sol 3, 28001 Madrid");
    }

    @Test
    void rejectsTheSameWhenChanging() {
        String path = path(registered());

        assertThat(patch(path, "{" + OLD + "," + LOCATION + "}").statusCode()).as("las dos a la vez").isEqualTo(400);
        assertThat(patch(path, "{" + LOCATION.replace("28001", "1") + "}").statusCode()).as("código postal 1").isEqualTo(400);
        assertThat(patch(path, "{\"notes\":\"Otra\"}").statusCode()).as("ninguna").isEqualTo(200);
    }

    @Test
    void leavesInTheLogWhoStillUsesTheOldWay(CapturedOutput output) {
        String shop = newReference();

        post("/pickups", body(newReference(), shop, "2026-05-04T10:00:00+02:00"));

        assertThat(output.getAll()).as("registro con la tienda").contains(shop);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            OLD + "," + LOCATION,
            "\"notes\":\"sin dirección\"",
            "\"location\":{\"street\":\"Calle Sol 3\",\"postcode\":\"2800\",\"city\":\"Madrid\"}",
            "\"location\":{\"street\":\"Calle Sol 3\",\"city\":\"Madrid\"}",
    })
    void rejectsWhatIsNotAnAddress(String address) {
        String body = "{\"reference\":\"" + newReference() + "\",\"shop\":\"tienda\",\"grams\":5,\"collectAt\":\"2026-05-04T10:00:00+02:00\"," + address + "}";

        var response = post("/pickups", body);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(type(response)).startsWith("application/problem+json");
    }
}
