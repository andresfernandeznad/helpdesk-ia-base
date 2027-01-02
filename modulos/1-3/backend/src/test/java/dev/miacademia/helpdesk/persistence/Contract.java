package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.InputStream;
import java.net.http.HttpResponse;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Checks that a real response is one of those documented in the OpenAPI contract. */
final class Contract {

    private static final JsonMapper JSON = new JsonMapper();

    private final JsonNode root;
    private final SchemaRegistry schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    Contract(InputStream yaml) {
        root = new YAMLMapper().readTree(yaml);
    }

    /** The contract as it was given, whatever happens later to contract/openapi.yaml. */
    static Contract original() {
        return new Contract(Contract.class.getResourceAsStream("/grading/openapi-1.0.0.yaml"));
    }

    void check(String method, String path, HttpResponse<String> response) {
        String call = method + " " + path + " → " + response.statusCode();
        JsonNode documented = resolve(
                root.path("paths").path(path).path(method.toLowerCase()).path("responses").path("" + response.statusCode()));
        assertThat(documented.isMissingNode()).as("%s no está en el contrato. Cuerpo: %s", call, response.body()).isFalse();

        for (var header : documented.path("headers").properties()) {
            if (header.getValue().path("required").asBoolean(false)) {
                assertThat(response.headers().firstValue(header.getKey())).as("%s: cabecera %s", call, header.getKey()).isPresent();
            }
        }
        if (!documented.has("content")) {
            assertThat(response.body()).as("%s no lleva cuerpo", call).isEmpty();
            return;
        }
        var content = documented.get("content").properties().iterator().next();
        assertThat(response.headers().firstValue("Content-Type").orElse("(sin Content-Type)"))
                .as("%s: tipo de contenido", call).startsWith(content.getKey());
        String errors = schemaOf(content.getValue().get("schema")).validate(JSON.readTree(response.body())).stream()
                .map(error -> error.getInstanceLocation() + " " + error.getMessage())
                .collect(Collectors.joining("; "));
        assertThat(errors).as("%s: el cuerpo no cumple el contrato", call).isEmpty();
    }

    /** The schema plus `components`, so that its references still resolve. */
    private Schema schemaOf(JsonNode schema) {
        ObjectNode document = JSON.createObjectNode();
        document.setAll((ObjectNode) schema);
        document.set("components", root.get("components"));
        return schemas.getSchema(document);
    }

    private JsonNode resolve(JsonNode node) {
        return node.has("$ref") ? root.at(node.get("$ref").asString().substring(1)) : node;
    }
}
