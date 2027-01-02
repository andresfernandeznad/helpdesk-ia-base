package dev.miacademia.helpdesk.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

/** Objective 5: the customer presses "Send" several times and there is only one ticket. */
class SafeRetryTest extends ApiTest {

    @Test
    void aRetryReturnsTheSameTicket() {
        String key = newKey();
        var first = post(key, outage("Villanueva"));
        var second = post(key, outage("Villanueva"));

        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(json(second)).isEqualTo(json(first));
        assertThat(second.headers().firstValue("Location")).isEqualTo(first.headers().firstValue("Location"));
    }

    @Test
    void aLateRetryReturnsTheResultOfTheFirstAttempt() {
        String key = newKey();
        var first = post(key, outage("Villanueva"));
        patch(id(first), etag(first), "{\"assignee\": \"Marta\"}");
        var retry = post(key, outage("Villanueva"));

        assertThat(json(retry)).as("El resultado guardado, no el aviso de ahora").isEqualTo(json(first));
        assertThat(json(get(id(first))).get("assignee").asString()).as("El reintento no deshace cambios").isEqualTo("Marta");
    }

    @Test
    void theSameKeyWithOtherContentIsRejected() {
        String key = newKey();
        post(key, outage("Villanueva"));

        assertThat(post(key, outage("Otro pueblo")).statusCode()).isEqualTo(422);
    }

    @Test
    void twoCustomersWithTheSameProblemHaveTwoTickets() {
        assertThat(id(created(outage("Villanueva")))).isNotEqualTo(id(created(outage("Villanueva"))));
    }

    @Test
    void theKeyIsRequired() {
        assertThat(post(null, outage("Villanueva")).statusCode()).isEqualTo(400);
    }

    @Test
    void aRejectedAttemptDoesNotUseUpTheKey() {
        String key = newKey();
        assertThat(post(key, "{}").statusCode()).isEqualTo(422);

        assertThat(post(key, outage("Villanueva")).statusCode()).isEqualTo(201);
    }

    @Test
    void simultaneousAttemptsCreateOneTicket() throws Exception {
        // Checking first and saving later only fails now and then: many rounds make it show up.
        for (int round = 0; round < 300; round++) {
            String key = newKey();
            Callable<HttpResponse<String>> attempt = () -> post(key, outage("Villanueva"));
            var responses = atOnce(Collections.nCopies(10, attempt));

            assertThat(responses).as("Cada intento devuelve el aviso (201) o dice que hay otro en curso (409)")
                    .allSatisfy(response -> assertThat(response.statusCode()).isIn(201, 409));
            var ids = responses.stream().filter(response -> response.statusCode() == 201).map(ApiTest::id).distinct().toList();
            assertThat(ids).as("Avisos creados con 10 envíos simultáneos").hasSize(1);
            assertThat(id(post(key, outage("Villanueva")))).as("Un reintento posterior").isEqualTo(ids.getFirst());
        }
    }
}
