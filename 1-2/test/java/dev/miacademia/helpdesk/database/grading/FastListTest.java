package dev.miacademia.helpdesk.database.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Three years of tickets: 200,000, almost all closed and most of them from the same town, in pairs with the same date. */
@DisplayName("Listado rápido con 200.000 avisos")
class FastListTest {

    private static final int PAGE = 20;
    private static final int MAX_BLOCKS = 60;
    private static TestDatabase db;

    @BeforeAll
    static void threeYearsOfTickets() {
        db = TestDatabase.migrated();
        db.update("""
                insert into tickets (category, town, description, status, created_at, closed_at)
                select case when n % 4 = 0 then 'OUTAGE' else 'QUESTION' end,
                       case when n % 10 < 7 then 'Villanueva' else 'Pueblo ' || n % 50 end,
                       'Aviso número ' || n || ' ' || repeat('x', 150),
                       case when n % 401 in (1, 2) then 'OPEN' when n % 401 in (3, 4) then 'IN_PROGRESS' else 'CLOSED' end,
                       timestamptz '2023-11-01 00:00Z' + n / 2 * interval '16 minutes',
                       case when n % 401 in (1, 2, 3, 4) then null else timestamptz '2023-11-01 00:00Z' + n / 2 * interval '16 minutes' + interval '2 hours' end
                from generate_series(1, 200000) as n
                """);
        db.update("vacuum analyze tickets");
    }

    @Test
    void theLatestPendingTicketsOfATown() {
        var rows = db.query("pending-page", "Villanueva", PAGE);
        var expected = db.update("""
                select id from tickets where town = 'Villanueva' and closed_at is null order by created_at desc, id desc limit 20
                """);

        assertThat(rows).extracting(row -> row.get("id")).as("Los 20 pendientes más recientes, en orden")
                .containsExactlyElementsOf(expected.stream().map(row -> row.get("id")).toList());
    }

    @Test
    void theOrderDoesNotDependOnTheIndex() throws SQLException {
        try (var connection = db.connect(); var statement = connection.createStatement()) {
            statement.execute("set enable_indexscan = off; set enable_indexonlyscan = off; set enable_bitmapscan = off");
            assertThat(TestDatabase.query(connection, "pending-page", "Villanueva", PAGE)).extracting(row -> row.get("id"))
                    .as("Con fechas iguales, el orden lo tiene que decidir la consulta")
                    .containsExactlyElementsOf(db.query("pending-page", "Villanueva", PAGE).stream().map(row -> row.get("id")).toList());
        }
    }

    @Test
    void readsOnlyAFewBlocks() {
        var plan = db.explain("pending-page", "Villanueva", PAGE);

        // Blocks and not milliseconds: they do not depend on how fast the computer is
        assertThat(blocks(plan)).as("Bloques leídos (máximo %s). Plan: %s", MAX_BLOCKS, nodes(plan)).isLessThanOrEqualTo(MAX_BLOCKS);
        assertThat(nodes(plan)).as("El índice ya puede dar las filas en orden").doesNotContain("Sort", "Incremental Sort");
    }

    @Test
    void indexesAreNotFree() {
        var indexes = db.update("select indexname from pg_indexes where schemaname = 'public' and tablename = 'tickets'");
        assertThat(indexes).as("Cada índice hace más lenta cada escritura. Con la clave primaria y dos más basta").hasSizeLessThanOrEqualTo(3);
    }

    private static int blocks(String plan) {
        // The first counters belong to the root of the plan, which adds up all its children
        return first(plan, "Shared Hit Blocks") + first(plan, "Shared Read Blocks");
    }

    private static int first(String plan, String counter) {
        var matcher = Pattern.compile('"' + counter + "\": (\\d+)").matcher(plan);
        assertThat(matcher.find()).as("El plan no dice %s", counter).isTrue();
        return Integer.parseInt(matcher.group(1));
    }

    private static List<String> nodes(String plan) {
        return Pattern.compile("\"Node Type\": \"([^\"]+)\"").matcher(plan).results().map(match -> match.group(1)).toList();
    }
}
