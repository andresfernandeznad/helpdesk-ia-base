package dev.miacademia.helpdesk.database.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Consultas del cambio de turno")
class ShiftQueriesTest {

    private TestDatabase db;
    private Data data;

    @BeforeEach
    void aBusyNight() {
        db = TestDatabase.migrated();
        data = new Data(db);
    }

    @Test
    void pendingByTownCountsOnlyWhatIsNotClosed() {
        data.ticket("Villanueva", "2026-11-03T22:00:00Z");
        data.assign(data.ticket("Villanueva", "2026-11-03T21:40:00Z"), data.agent("Ana"));
        data.close(data.ticket("Villanueva", "2026-11-03T20:00:00Z"), "2026-11-03T20:30:00Z");
        data.ticket("Robledal", "2026-11-03T23:00:00Z");
        data.ticket("Alameda", "2026-11-03T23:30:00Z");
        data.close(data.ticket("Solana", "2026-11-03T20:00:00Z"), "2026-11-03T20:30:00Z");

        var rows = db.query("pending-by-town");

        assertThat(column(rows, "town")).as("Más pendientes primero; si empatan, por nombre")
                .containsExactly("Villanueva", "Alameda", "Robledal");
        assertThat(numbers(rows, "pending")).containsExactly(2L, 1L, 1L);
        assertThat(rows.getFirst().get("oldest").toString()).as("El más antiguo sin cerrar de Villanueva").contains(":40:00");
    }

    @Test
    void agentLoadIncludesWhoHasNothing() {
        data.agent("Ana");
        var luis = data.agent("Luis");
        var eva = data.agent("Eva");
        data.assign(data.ticket("Villanueva", "2026-11-03T21:00:00Z"), luis);
        // Assigned but not started yet: it is pending too
        db.update("update tickets set assignee_id = ? where id = ?", luis, data.ticket("Villanueva", "2026-11-03T21:01:00Z"));
        var finished = data.ticket("Villanueva", "2026-11-03T21:02:00Z");
        data.assign(finished, eva);
        data.close(finished, "2026-11-03T22:00:00Z");

        var rows = db.query("agent-load");

        assertThat(column(rows, "name")).as("Menos carga primero; si empatan, por nombre").containsExactly("Ana", "Eva", "Luis");
        assertThat(numbers(rows, "pending")).containsExactly(0L, 0L, 2L);
    }

    @Test
    void twoAgentsWithTheSameNameAreTwoRows() {
        data.assign(data.ticket("Villanueva", "2026-11-03T21:00:00Z"), data.agent("Ana"));
        data.agent("Ana");

        assertThat(numbers(db.query("agent-load"), "pending")).containsExactly(0L, 1L);
    }

    @Test
    void unansweredFindsPendingTicketsWithoutReply() {
        var forgotten = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        var onlyNotes = data.ticket("Robledal", "2026-11-03T07:00:00Z");
        data.event(onlyNotes, "NOTE", "2026-11-03T07:10:00Z");
        var answered = data.ticket("Robledal", "2026-11-03T07:00:00Z");
        data.event(answered, "NOTE", "2026-11-03T07:05:00Z");
        data.event(answered, "REPLY", "2026-11-03T07:10:00Z");
        data.close(data.ticket("Robledal", "2026-11-03T06:00:00Z"), "2026-11-03T06:30:00Z");
        data.ticket("Robledal", "2026-11-03T12:00:00Z");
        var inProgress = data.ticket("Alameda", "2026-11-03T09:00:00Z");
        data.assign(inProgress, data.agent("Ana"));

        var rows = db.query("unanswered", "2026-11-03T12:00:00Z");

        assertThat(ids(rows)).as("Creados antes de $1, sin cerrar y sin respuesta; el más antiguo primero")
                .containsExactly(onlyNotes, forgotten, inProgress);
    }

    @Test
    void latestEventHasOneRowPerPendingTicket() {
        var busy = data.ticket("Villanueva", "2026-11-03T09:00:00Z");
        var silent = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        // Inserted out of order on purpose: the date decides, not the order of arrival
        data.event(busy, "ASSIGNED", "2026-11-03T11:00:00Z");
        data.event(busy, "REPLY", "2026-11-03T09:30:00Z");
        data.event(busy, "NOTE", "2026-11-03T10:00:00Z");
        var closed = data.ticket("Villanueva", "2026-11-03T07:00:00Z");
        data.event(closed, "REPLY", "2026-11-03T07:10:00Z");
        data.close(closed, "2026-11-03T07:30:00Z");

        var rows = db.query("latest-event");

        assertThat(ids(rows)).as("Una fila por aviso sin cerrar, del más antiguo al más nuevo").containsExactly(silent, busy);
        assertThat(rows.get(0)).containsEntry("last_type", null).containsEntry("last_at", null);
        assertThat(rows.get(1)).containsEntry("last_type", "ASSIGNED");
    }

    private static List<String> ids(List<Map<String, Object>> rows) {
        return rows.stream().map(row -> String.valueOf(row.get("id"))).toList();
    }

    private static List<Object> column(List<Map<String, Object>> rows, String name) {
        return rows.stream().map(row -> row.get(name)).toList();
    }

    private static List<Long> numbers(List<Map<String, Object>> rows, String name) {
        return rows.stream().map(row -> ((Number) row.get(name)).longValue()).toList();
    }
}
