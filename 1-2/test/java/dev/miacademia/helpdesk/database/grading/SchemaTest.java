package dev.miacademia.helpdesk.database.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import dev.miacademia.helpdesk.database.grading.TestDatabase.DatabaseError;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Esquema que rechaza datos imposibles")
class SchemaTest {

    private static final String NOT_NULL = "23502";
    private static final String FOREIGN_KEY = "23503";
    private static final String UNIQUE = "23505";
    private static final String CHECK = "23514";

    private TestDatabase db;
    private Data data;

    @BeforeEach
    void firstVersion() {
        db = TestDatabase.empty().migrateTo("1");
        data = new Data(db);
    }

    @Test
    void aNewTicketGetsItsKeyStatusAndDate() {
        var ticket = db.update("""
                insert into tickets (category, town, description) values ('OUTAGE', 'Villanueva', 'Sin fibra')
                returning id, status, assignee_id, contact_phone, closed_at, abs(extract(epoch from now() - created_at)) < 60 as recent
                """).getFirst();

        assertThat(ticket.get("id")).as("La clave del aviso tiene que ser un uuid").isInstanceOf(UUID.class);
        assertThat(ticket).containsEntry("status", "OPEN").containsEntry("recent", true)
                .containsEntry("assignee_id", null).containsEntry("contact_phone", null).containsEntry("closed_at", null);
    }

    @Test
    void datesAreInstants() {
        var types = db.update("""
                select table_name || '.' || column_name as name, data_type from information_schema.columns
                where table_schema = 'public' and column_name in ('created_at', 'closed_at') and table_name in ('tickets', 'ticket_events')
                """);

        assertThat(types).hasSize(3).allSatisfy(column -> assertThat(column.get("data_type"))
                .as("Tipo de %s", column.get("name")).isEqualTo("timestamp with time zone"));
    }

    @ParameterizedTest
    @CsvSource({"category", "town", "description", "status", "created_at"})
    void aTicketNeedsItsBasicData(String column) {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        rejects(NOT_NULL, "update tickets set " + column + " = null where id = ?", id);
    }

    @ParameterizedTest
    @CsvSource({"category, FIRE", "category, outage", "status, DONE", "town, '   '", "town, ''", "description, ' '"})
    void aTicketRejectsValuesOutsideTheContract(String column, String value) {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        rejects(CHECK, "update tickets set " + column + " = ? where id = ?", value, id);
    }

    @ParameterizedTest
    @CsvSource({"town, 100", "description, 2000"})
    void textsHaveAMaximumLength(String column, int max) {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        db.update("update tickets set " + column + " = ? where id = ?", "ñ".repeat(max), id);

        // varchar(n) answers 22001 and a check, 23514. Both are valid.
        var error = catchThrowableOfType(DatabaseError.class,
                () -> db.update("update tickets set " + column + " = ? where id = ?", "ñ".repeat(max + 1), id));
        assertThat(error).as("Un texto de %s caracteres en %s", max + 1, column).isNotNull();
        assertThat(error.state()).isIn("22001", CHECK);
    }

    @Test
    void onlyAClosedTicketHasAClosingDate() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");

        rejects(CHECK, "update tickets set status = 'CLOSED' where id = ?", id);
        rejects(CHECK, "update tickets set closed_at = now() where id = ?", id);
        data.close(id, "2026-11-03T09:00:00Z");
    }

    @Test
    void aTicketCannotBeClosedBeforeItWasCreated() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        rejects(CHECK, "update tickets set status = 'CLOSED', closed_at = '2026-11-03T07:59:59Z' where id = ?", id);
    }

    @Test
    void anAssigneeMustExistAndCannotDisappear() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        rejects(FOREIGN_KEY, "update tickets set assignee_id = 999 where id = ?", id);

        var ana = data.agent("Ana");
        data.assign(id, ana);
        rejects(FOREIGN_KEY, "delete from agents where id = ?", ana);
    }

    @Test
    void twoAgentsCannotShareAnEmail() {
        db.update("insert into agents (name, email) values ('Ana', 'ana@example.com')");
        rejects(UNIQUE, "insert into agents (name, email) values ('Otra Ana', 'Ana@Example.com')");
    }

    @Test
    void anEventBelongsToATicketAndHasAKnownType() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        data.event(id, "REPLY", "2026-11-03T08:30:00Z");
        data.event(id, "NOTE", "2026-11-03T08:31:00Z");
        data.event(id, "ASSIGNED", "2026-11-03T08:32:00Z");

        rejects(CHECK, "insert into ticket_events (ticket_id, type) values (?, 'SMOKE_SIGNAL')", id);
        rejects(NOT_NULL, "insert into ticket_events (ticket_id, type) values (null, 'REPLY')");
        rejects(NOT_NULL, "insert into ticket_events (ticket_id, type) values (?, null)", id);
        rejects(FOREIGN_KEY, "insert into ticket_events (ticket_id, type) values (?, 'REPLY')", UUID.randomUUID());
    }

    @Test
    void aTicketWithHistoryCannotBeDeleted() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        data.event(id, "REPLY", "2026-11-03T08:30:00Z");
        rejects(FOREIGN_KEY, "delete from tickets where id = ?", id);
    }

    @Test
    void anEventHasADateAndMayHaveAnAuthor() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        var ana = data.agent("Ana");
        var event = db.update("""
                insert into ticket_events (ticket_id, type, agent_id) values (?, 'REPLY', ?)
                returning abs(extract(epoch from now() - created_at)) < 60 as recent
                """, id, ana).getFirst();

        assertThat(event).as("Sin otra fecha, un evento es de ahora").containsEntry("recent", true);
        rejects(NOT_NULL, "update ticket_events set created_at = null");
        rejects(FOREIGN_KEY, "insert into ticket_events (ticket_id, type, agent_id) values (?, 'REPLY', 999)", id);
        rejects(FOREIGN_KEY, "delete from agents where id = ?", ana);
    }

    @Test
    void anAgentNeedsANameAndAnEmail() {
        rejects(NOT_NULL, "insert into agents (name) values ('Ana')");
        rejects(NOT_NULL, "insert into agents (email) values ('ana@example.com')");
    }

    private void rejects(String state, String sql, Object... parameters) {
        var error = catchThrowableOfType(DatabaseError.class, () -> db.update(sql, parameters));
        assertThat(error).as("PostgreSQL debería rechazar: %s %s", sql.strip(), java.util.Arrays.toString(parameters)).isNotNull();
        // RESTRICT answers 23001 and NO ACTION, 23503. Both protect the row.
        var accepted = state.equals(FOREIGN_KEY) ? new String[] {FOREIGN_KEY, "23001"} : new String[] {state};
        assertThat(error.state()).as("Motivo del rechazo de: %s (%s)", sql.strip(), error.getMessage()).isIn((Object[]) accepted);
    }
}
