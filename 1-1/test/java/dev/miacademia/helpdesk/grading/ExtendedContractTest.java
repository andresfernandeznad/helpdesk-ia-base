package dev.miacademia.helpdesk.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Part 2: contract/openapi.yaml documents the list and breaks nothing that was there. */
class ExtendedContractTest extends ApiTest {

    private static final Path FILE = Path.of("../contract/openapi.yaml");

    @Test
    void theListFollowsYourContract() throws IOException {
        created();
        var contract = new Contract(Files.newInputStream(FILE));

        contract.check("GET", "/tickets", list("?limit=1"));
        contract.check("GET", "/tickets", list("?limit=0"));
    }

    @Test
    void theParametersAreDocumented() throws IOException {
        assertThat(yours().at("/paths/~1tickets/get/parameters").valueStream().map(p -> p.path("name").asString("")))
                .as("Parámetros de GET /tickets en tu contrato").contains("town", "status", "limit", "cursor");
    }

    @Test
    void whatWasDocumentedIsStillThere() throws IOException {
        JsonNode yours = yours();
        JsonNode original = read(getClass().getResourceAsStream("/grading/openapi-1.0.0.yaml"));

        for (var path : original.get("paths").properties()) {
            for (String method : new String[] {"get", "post", "patch"}) {
                for (String status : path.getValue().path(method).path("responses").propertyNames()) {
                    assertThat(yours.path("paths").path(path.getKey()).path(method).path("responses").has(status))
                            .as("%s %s → %s sigue en el contrato", method.toUpperCase(), path.getKey(), status).isTrue();
                }
            }
        }
        for (var property : original.at("/components/schemas/Ticket/properties").properties()) {
            assertThat(yours.at("/components/schemas/Ticket/properties").has(property.getKey()))
                    .as("Ticket.%s sigue en el contrato", property.getKey()).isTrue();
        }
        for (String schema : new String[] {"Ticket", "NewTicket"}) {
            assertThat(yours.at("/components/schemas/" + schema + "/required").valueStream().map(JsonNode::asString))
                    .as("Campos obligatorios de %s", schema)
                    .containsAll(original.at("/components/schemas/" + schema + "/required").valueStream().map(JsonNode::asString).toList());
        }
    }

    @Test
    void theVersionOfTheContractGoesUp() throws IOException {
        assertThat(yours().at("/info/version").asString()).as("info.version").isNotBlank().isNotEqualTo("1.0.0");
    }

    private static JsonNode yours() throws IOException {
        return read(Files.newInputStream(FILE));
    }

    private static JsonNode read(InputStream yaml) {
        return new YAMLMapper().readTree(yaml);
    }
}
