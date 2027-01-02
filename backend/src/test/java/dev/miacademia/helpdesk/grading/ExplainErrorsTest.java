package dev.miacademia.helpdesk.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Objective 2: whoever sends something wrong learns what to fix. */
class ExplainErrorsTest extends ApiTest {

    @Test
    void namesEveryMissingField() {
        var response = post(newKey(), "{}");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(invalidFields(response)).containsExactlyInAnyOrder("category", "town", "description");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            town        | {"category": "OUTAGE", "town": "   ", "description": "Sin fibra"}
            description | {"category": "OUTAGE", "town": "Villanueva", "description": ""}
            category    | {"category": "FIRE", "town": "Villanueva", "description": "Sin fibra"}
            """)
    void namesOnlyTheFieldThatIsWrong(String field, String body) {
        var response = post(newKey(), body);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(invalidFields(response)).containsExactly(field);
    }

    @Test
    void namesEveryWrongFieldAtOnce() {
        var response = post(newKey(), """
                {"category": "FIRE", "town": " ", "description": ""}
                """);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(invalidFields(response)).containsExactlyInAnyOrder("category", "town", "description");
    }

    @Test
    void theDescriptionHasALimit() {
        var response = post(newKey(), """
                {"category": "OUTAGE", "town": "Villanueva", "description": "%s"}
                """.formatted("a".repeat(2001)));

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(invalidFields(response)).containsExactly("description");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"category\": ", "", "no es JSON"})
    void aBodyThatCannotBeReadIsA400(String body) {
        var response = post(newKey(), body);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThatNothingInternalIsShown(response);
    }

    @Test
    void theStatusOfTheBodyMatchesTheResponse() {
        for (var response : new HttpResponse[] {get("no-existe"), post(newKey(), "{}"), post(newKey(), "{")}) {
            assertThat(json(response).get("status").asInt()).isEqualTo(response.statusCode());
            assertThatNothingInternalIsShown(response);
        }
    }

    @SuppressWarnings("unchecked")
    private static void assertThatNothingInternalIsShown(HttpResponse<?> response) {
        assertThat(((HttpResponse<String>) response).body()).as("El error no enseña detalles internos")
                .doesNotContain("Exception", "jackson", "springframework", "dev.miacademia", "java.", "\"trace\"");
    }
}
