package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Checks the answers of the API against contract/pickups.yaml, the learner's own file. */
class HonestContractTest extends CarrierApi {

    private static final Path FILE = Path.of("contract/pickups.yaml");
    private static final String ONE = "/pickups/{reference}";

    private static void check(String method, String path, HttpResponse<String> response) {
        try (InputStream yaml = Files.newInputStream(FILE)) {
            new Contract(yaml).check(method, path, response);
        } catch (IOException e) {
            throw new AssertionError("No se puede leer " + FILE, e);
        }
    }

    @Test
    void describesWhatTheApiAnswers() {
        String reference = newReference();
        String body = body(reference, "tienda", "2026-05-04T10:00:00+02:00");

        check("POST", "/pickups", post("/pickups", body));
        check("POST", "/pickups", post("/pickups", body));
        check("POST", "/pickups", post("/pickups", "{"));
        check("GET", "/pickups", get("/pickups?shop=floristeria"));
        check("GET", "/pickups", get("/pickups"));
        check("GET", ONE, get(path(reference)));
        check("GET", ONE, get("/pickups/FLOR-103"));
        check("GET", ONE, get("/pickups/NO-EXISTE"));
        check("PATCH", ONE, patch(path(reference), "{\"notes\":\"Otra\"}"));
        check("PATCH", ONE, patch(path(reference), "{"));
        check("PATCH", ONE, patch("/pickups/NO-EXISTE", "{}"));
        check("POST", ONE + "/cancel", post(path(reference) + "/cancel", null));
        check("POST", ONE + "/cancel", post("/pickups/NO-EXISTE/cancel", null));
    }

    @Test
    void describesTheNewRoutes() {
        String reference = registered();

        check("POST", ONE + "/label", post(path(reference) + "/label", null));
        check("POST", ONE + "/label", post(path(reference) + "/label", null));
        check("POST", ONE + "/label", post("/pickups/NO-EXISTE/label", null));
        carrier.always(CarrierStub.json(401, "{}"));
        check("POST", ONE + "/label", post(path(registered()) + "/label", null));
        check("POST", "/exports", post("/exports", "{\"shop\":\"floristeria\"}"));
        check("GET", ONE + "/receipt", get(path(reference) + "/receipt"));
    }

    @Test
    void marksTheOldAddress() throws IOException {
        var schemas = new YAMLMapper().readTree(Files.readString(FILE)).path("components").path("schemas");

        assertThat(schemas.path("NewPickup").path("properties").path("address").path("deprecated").asBoolean(false)).isTrue();
        assertThat(schemas.path("NewPickup").path("properties").has("location")).isTrue();
        assertThat(schemas.path("Pickup").path("properties").has("location")).isTrue();
    }

    @Test
    void doesNotPromiseRoutesThatDoNotExist() throws IOException {
        var paths = new YAMLMapper().readTree(Files.readString(FILE)).path("paths");

        assertThat(paths.path(ONE).has("delete")).as("DELETE %s no existe en la API", ONE).isFalse();
    }

    @Test
    void isComplete() throws IOException {
        var root = new YAMLMapper().readTree(Files.readString(FILE));
        var paths = root.path("paths");

        assertThat(paths.path(ONE + "/receipt").has("put")).as("PUT %s/receipt", ONE).isTrue();
        assertThat(paths.path("/exports/{id}").has("get")).as("GET /exports/{id}").isTrue();
        assertThat(paths.path("/exports/{id}/file").has("get")).as("GET /exports/{id}/file").isTrue();
        assertThat(paths.path(ONE + "/cancel").path("post").path("responses").has("409")).as("409 al anular").isTrue();
        var schemas = root.path("components").path("schemas");
        assertThat(schemas.path("Pickup").path("properties").has("day")).as("Pickup.day").isTrue();
        assertThat(schemas.path("Pickup").path("additionalProperties").asBoolean(true)).as("Pickup no admite campos sin documentar").isFalse();
        assertThat(schemas.path("PickupChange").path("properties").has("location")).as("PickupChange.location").isTrue();
    }
}
