package dev.miacademia.helpdesk.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Objective 4: two people edit the same ticket and nobody loses their work. */
class ConcurrentEditTest extends ApiTest {

    @Test
    void theSecondEditOnOldDataIsRejected() {
        var opened = created();
        var ana = patch(id(opened), etag(opened), "{\"assignee\": \"Ana\"}");
        var luis = patch(id(opened), etag(opened), "{\"assignee\": \"Luis\"}");

        assertThat(ana.statusCode()).isEqualTo(200);
        assertThat(etag(ana)).as("Cada cambio produce otra versión").isNotEqualTo(etag(opened));
        assertThat(luis.statusCode()).isEqualTo(412);
        assertThat(json(get(id(opened))).get("assignee").asString()).isEqualTo("Ana");
    }

    @Test
    void whoReloadsCanEdit() {
        var opened = created();
        patch(id(opened), etag(opened), "{\"assignee\": \"Ana\"}");
        var retried = patch(id(opened), etag(get(id(opened))), "{\"assignee\": \"Luis\"}");

        assertThat(retried.statusCode()).isEqualTo(200);
    }

    @Test
    void editingWithoutSayingTheVersionIsNotAllowed() {
        assertThat(patch(id(created()), null, "{\"assignee\": \"Ana\"}").statusCode()).isEqualTo(428);
    }

    @Test
    void onlyOneOfManySimultaneousEditsWins() throws Exception {
        for (int round = 0; round < 300; round++) {
            var opened = created();
            List<Callable<HttpResponse<String>>> edits = IntStream.range(0, 10)
                    .<Callable<HttpResponse<String>>>mapToObj(
                            i -> () -> patch(id(opened), etag(opened), "{\"assignee\": \"Persona %d\"}".formatted(i)))
                    .toList();
            var accepted = atOnce(edits).stream().filter(response -> response.statusCode() == 200).toList();

            assertThat(accepted).as("Ediciones aceptadas de 10 simultáneas sobre la misma versión").hasSize(1);
            assertThat(json(get(id(opened)))).isEqualTo(json(accepted.getFirst()));
        }
    }

    @Test
    void whatHasNotChangedIsNotDownloadedAgain() {
        var ticket = created();
        assertThat(getIfNoneMatch(id(ticket), etag(ticket)).statusCode()).isEqualTo(304);

        patch(id(ticket), etag(ticket), "{\"assignee\": \"Ana\"}");
        assertThat(getIfNoneMatch(id(ticket), etag(ticket)).statusCode()).as("Tras un cambio").isEqualTo(200);
    }
}
