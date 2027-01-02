package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** Part 2: the pending tickets of a town, newest first. */
class PendingListTest extends ApiTest {

    /** Every test works in its own town. */
    private final String town = "Pueblo-" + UUID.randomUUID();

    @Test
    void walksThroughEveryTicketOnce() {
        var expected = createMany(7);

        assertThat(ids(allPages("?town=" + town + "&limit=3"))).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void newestFirst() {
        createMany(5);

        assertThat(allPages("?town=" + town + "&limit=2"))
                .extracting(ticket -> OffsetDateTime.parse(ticket.get("createdAt").asString()).toInstant())
                .isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    void nothingIsRepeatedOrLostWhileNewTicketsArrive() {
        var before = createMany(6);
        List<JsonNode> seen = new ArrayList<>();
        String cursor = null;
        do {
            var page = page("?town=" + town + "&limit=2", cursor);
            page.get("items").forEach(seen::add);
            cursor = nextCursor(page);
            if (seen.size() <= 6) createMany(1);
        } while (cursor != null);

        assertThat(ids(seen)).as("Avisos vistos al recorrer las páginas").doesNotHaveDuplicates().containsAll(before);
    }

    @Test
    void ticketsOfTheSameInstantAreNotLost() throws Exception {
        List<java.util.concurrent.Callable<HttpResponse<String>>> storm = IntStream.range(0, 60)
                .<java.util.concurrent.Callable<HttpResponse<String>>>mapToObj(i -> () -> created(outage(town))).toList();
        var expected = atOnce(storm).stream().map(ApiTest::id).toList();

        assertThat(ids(allPages("?town=" + town + "&limit=1"))).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void filtersByTown() {
        created(outage("Pueblo-" + UUID.randomUUID()));
        var mine = createMany(2);

        assertThat(ids(allPages("?town=" + town))).containsExactlyInAnyOrderElementsOf(mine);
    }

    @Test
    void withoutATownThereAreTicketsOfAll() {
        var last = createMany(1).getFirst();

        assertThat(ids(list(page("?limit=50", null)))).contains(last);
    }

    private static List<JsonNode> list(JsonNode page) {
        return page.get("items").valueStream().toList();
    }

    @Test
    void filtersByOneOrMoreStatuses() {
        String open = createMany(1).getFirst();
        String inProgress = createWithStatus("IN_PROGRESS");
        createWithStatus("CLOSED");

        assertThat(ids(allPages("?town=" + town + "&status=OPEN"))).containsExactly(open);
        assertThat(ids(allPages("?town=" + town + "&status=OPEN&status=IN_PROGRESS")))
                .containsExactlyInAnyOrder(open, inProgress);
    }

    @Test
    void theServerSetsAMaximum() {
        var expected = createMany(120);
        var first = page("?town=" + town + "&limit=100000", null);

        assertThat(first.get("items").size()).as("Avisos en una página, pidiendo 100000").isBetween(1, 100);
        assertThat(ids(allPages("?town=" + town + "&limit=100000"))).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void aTownWithoutTicketsIsAnEmptyList() {
        var page = page("?town=" + town, null);

        assertThat(page.get("items")).isEmpty();
        assertThat(nextCursor(page)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"limit=0", "limit=-1", "limit=muchos", "status=LOST", "cursor=inventado"})
    void aWrongRequestIsAnErrorOfTheClient(String query) {
        var response = list("?town=" + town + "&" + query);

        assertThat(response.statusCode()).as("GET /tickets?%s", query).isBetween(400, 499);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertThat(response.body()).doesNotContain("Exception", "springframework", "dev.miacademia", "java.");
    }

    // --- Shortcuts ---

    private List<String> createMany(int count) {
        return IntStream.range(0, count).mapToObj(i -> id(created(outage(town)))).toList();
    }

    private String createWithStatus(String status) {
        var ticket = created(outage(town));
        assertThat(patch(id(ticket), etag(ticket), "{\"status\": \"%s\"}".formatted(status)).statusCode()).isEqualTo(200);
        return id(ticket);
    }

    private List<JsonNode> allPages(String query) {
        List<JsonNode> tickets = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            assertThat(pages++).as("El recorrido no termina nunca").isLessThan(200);
            var page = page(query, cursor);
            page.get("items").forEach(tickets::add);
            cursor = nextCursor(page);
        } while (cursor != null);
        return tickets;
    }

    private JsonNode page(String query, String cursor) {
        String full = cursor == null ? query : query + "&cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8);
        var response = list(full);
        assertThat(response.statusCode()).as("GET /tickets%s → %s", full, response.body()).isEqualTo(200);
        var page = json(response);
        assertThat(page.path("items").isArray()).as("La respuesta lleva una lista «items»: %s", response.body()).isTrue();
        return page;
    }

    private static String nextCursor(JsonNode page) {
        var cursor = page.path("nextCursor");
        return cursor.isMissingNode() || cursor.isNull() ? null : cursor.asString();
    }

    private static List<String> ids(List<JsonNode> tickets) {
        return tickets.stream().map(ticket -> ticket.get("id").asString()).toList();
    }

    /** Counts the SQL statements of the application, whatever it uses to send them. */
    @Test
    void aPageDoesNotNeedAQueryPerTicket() {
        for (int i = 0; i < 30; i++) {
            Server.agent("lista" + i + "@example.com");
            var ticket = created(outage(town));
            patch(id(ticket), etag(ticket), "{\"assignee\": \"lista%d@example.com\"}".formatted(i));
        }
        try (var counted = Server.start(StatementCounter.class)) {
            var path = java.net.URI.create("http://localhost:" + counted.port() + "/tickets?limit=50&town=" + town);
            StatementCounter.reset();
            var response = send(java.net.http.HttpRequest.newBuilder(path));

            assertThat(json(response).get("items").size()).isEqualTo(30);
            assertThat(json(response).get("items").valueStream().map(ticket -> ticket.get("assignee").asString()).distinct()).hasSize(30);
            assertThat(StatementCounter.count()).as("Consultas para 30 avisos de 30 personas distintas (máximo 4)").isBetween(1, 4);
            assertThat(StatementCounter.sql()).as("La consulta de los avisos pide a PostgreSQL un máximo de filas")
                    .anyMatch(sql -> sql.contains("tickets") && (sql.contains("limit ") || sql.contains("fetch first") || sql.contains("fetch next")));
        }
    }
}
