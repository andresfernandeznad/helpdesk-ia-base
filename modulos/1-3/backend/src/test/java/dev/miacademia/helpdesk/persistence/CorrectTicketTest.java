package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** support corrects one part of a ticket and the rest stays as it was. */
class CorrectTicketTest extends ApiTest {

    @Test
    void changesOnlyWhatIsSent() {
        var before = created();
        var after = patch(id(before), etag(before), """
                {"status": "IN_PROGRESS", "assignee": "marta@example.com"}
                """);

        assertThat(after.statusCode()).isEqualTo(200);
        assertThat(json(after).get("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(json(after).get("assignee").asString()).isEqualTo("marta@example.com");
        for (String field : new String[] {"id", "category", "town", "description", "contactPhone", "createdAt"}) {
            assertThat(json(after).get(field)).as("%s no se ha mencionado", field).isEqualTo(json(before).get(field));
        }
        assertThat(json(get(id(before)))).as("El cambio queda guardado").isEqualTo(json(after));
    }

    @Test
    void theEmailOfThePersonIgnoresCase() {
        var ticket = created();
        var assigned = patch(id(ticket), etag(ticket), "{\"assignee\": \"ANA@example.com\"}");

        assertThat(assigned.statusCode()).isEqualTo(200);
        assertThat(json(assigned).get("assignee").asString()).as("El correo, como está en la tabla").isEqualTo("ana@example.com");
    }

    @Test
    void nullErasesAndSilenceDoesNot() {
        var ticket = created();
        var assigned = patch(id(ticket), etag(ticket), "{\"assignee\": \"marta@example.com\"}");
        var released = patch(id(ticket), etag(assigned), "{\"assignee\": null}");

        assertThat(released.statusCode()).isEqualTo(200);
        assertThat(json(released).get("assignee").isNull()).as("assignee: null quita al técnico").isTrue();
        assertThat(json(released).get("contactPhone").asString()).as("El teléfono no se ha mencionado").isEqualTo("600000000");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            description | {"description": null}
            town        | {"town": " "}
            status      | {"status": "LOST"}
            status      | {"status": null}
            id          | {"id": "otra"}
            createdAt   | {"createdAt": "2020-01-01T00:00:00Z"}
            asignee     | {"asignee": "Marta"}
            """)
    void rejectsWhatCannotBeChanged(String field, String body) {
        var ticket = created();
        var response = patch(id(ticket), etag(ticket), body);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(invalidFields(response)).containsExactly(field);
    }

    @Test
    void ifOneFieldIsWrongNothingChanges() {
        var ticket = created();
        var response = patch(id(ticket), etag(ticket), """
                {"assignee": "marta@example.com", "town": "Otro pueblo", "status": "LOST"}
                """);
        var after = get(id(ticket));

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(json(after)).isEqualTo(json(ticket));
        assertThat(etag(after)).as("Sin cambios, la versión es la misma").isEqualTo(etag(ticket));
    }

    @Test
    void theFormatOfTheChangeMatters() {
        var ticket = created();

        assertThat(patch(id(ticket), etag(ticket), "text/plain", "{\"assignee\": \"marta@example.com\"}").statusCode()).isEqualTo(415);
    }

    @Test
    void anUnknownTicketCannotBeCorrected() {
        assertThat(patch("no-existe", "\"1\"", "{\"assignee\": \"marta@example.com\"}").statusCode()).isEqualTo(404);
    }
}
