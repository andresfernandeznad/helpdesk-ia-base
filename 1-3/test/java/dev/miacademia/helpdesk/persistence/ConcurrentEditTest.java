package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Two copies of your application share the database, and nobody loses their work. */
class ConcurrentEditTest extends ApiTest {

    private static Server second;
    private final java.util.concurrent.atomic.AtomicInteger turn = new java.util.concurrent.atomic.AtomicInteger();

    @BeforeAll
    static void startSecond() {
        second = Server.start();
    }

    @AfterAll
    static void stopSecond() {
        second.close();
    }

    /** One request to each server, in turns: what one saves, the other has to see. */
    @Override
    int port() {
        return turn.getAndIncrement() % 2 == 0 ? super.port() : second.port();
    }

    @Test
    void theSecondEditOnOldDataIsRejected() {
        var opened = created();
        var ana = patch(id(opened), etag(opened), "{\"assignee\": \"ana@example.com\"}");
        var luis = patch(id(opened), etag(opened), "{\"assignee\": \"luis@example.com\"}");

        assertThat(ana.statusCode()).isEqualTo(200);
        assertThat(etag(ana)).as("Cada cambio produce otra versión").isNotEqualTo(etag(opened));
        assertThat(luis.statusCode()).isEqualTo(412);
        assertThat(json(get(id(opened))).get("assignee").asString()).isEqualTo("ana@example.com");
    }

    @Test
    void whoReloadsCanEdit() {
        var opened = created();
        patch(id(opened), etag(opened), "{\"assignee\": \"ana@example.com\"}");
        var retried = patch(id(opened), etag(get(id(opened))), "{\"assignee\": \"luis@example.com\"}");

        assertThat(retried.statusCode()).isEqualTo(200);
    }

    @Test
    void editingWithoutSayingTheVersionIsNotAllowed() {
        assertThat(patch(id(created()), null, "{\"assignee\": \"ana@example.com\"}").statusCode()).isEqualTo(428);
    }

    @Test
    void onlyOneOfManySimultaneousEditsWins() throws Exception {
        for (int round = 0; round < 60; round++) {
            var opened = created();
            List<Callable<HttpResponse<String>>> edits = IntStream.range(0, 10)
                    .<Callable<HttpResponse<String>>>mapToObj(
                            i -> () -> patch(id(opened), etag(opened), "{\"assignee\": \"persona%d@example.com\"}".formatted(i)))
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

        patch(id(ticket), etag(ticket), "{\"assignee\": \"ana@example.com\"}");
        assertThat(getIfNoneMatch(id(ticket), etag(ticket)).statusCode()).as("Tras un cambio").isEqualTo(200);
    }
}
