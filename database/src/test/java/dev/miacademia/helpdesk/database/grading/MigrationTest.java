package dev.miacademia.helpdesk.database.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import dev.miacademia.helpdesk.database.grading.TestDatabase.DatabaseError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Cambiar el esquema sin perder datos")
class MigrationTest {

    private TestDatabase db;
    private Data data;
    private String outage;
    private String billing;
    private String closed;

    @BeforeEach
    void aDatabaseAlreadyInUse() {
        db = TestDatabase.empty().migrateTo("1");
        data = new Data(db);
        outage = data.ticket("OUTAGE", "Villanueva", "2026-11-03T08:00:00Z");
        billing = data.ticket("BILLING", "Villanueva", "2026-11-03T09:00:00Z");
        closed = data.ticket("OUTAGE", "Robledal", "2026-11-01T09:00:00Z");
        data.close(closed, "2026-11-02T09:00:00Z");
        db.migrateTo("latest");
    }

    @Test
    void existingTicketsGetTheirPriority() {
        assertThat(priority(outage)).isEqualTo("HIGH");
        assertThat(priority(closed)).isEqualTo("HIGH");
        assertThat(priority(billing)).isEqualTo("NORMAL");
    }

    @Test
    void nothingElseChanges() {
        assertThat(db.update("select id from tickets")).hasSize(3);
        assertThat(db.update("select town, category, status, description from tickets where id = ?", closed).getFirst())
                .containsEntry("town", "Robledal").containsEntry("category", "OUTAGE")
                .containsEntry("status", "CLOSED").containsEntry("description", "Sin señal");
    }

    @Test
    void theOldApplicationCanStillInsert() {
        // While the new version is being deployed, the old one does not know that priority exists
        assertThat(priority(data.ticket("QUESTION", "Robledal", "2026-11-04T08:00:00Z"))).isEqualTo("NORMAL");
    }

    @Test
    void priorityIsMandatoryAndHasThreeValues() {
        for (var value : new String[] {"LOW", "NORMAL", "HIGH"}) {
            db.update("update tickets set priority = ? where id = ?", value, billing);
        }
        assertThat(rejection("update tickets set priority = null where id = ?")).isEqualTo("23502");
        assertThat(rejection("update tickets set priority = 'URGENT' where id = ?")).isEqualTo("23514");
    }

    private String rejection(String sql) {
        var error = catchThrowableOfType(DatabaseError.class, () -> db.update(sql, billing));
        assertThat(error).as("PostgreSQL debería rechazar: %s", sql).isNotNull();
        return error.state();
    }

    private Object priority(String ticket) {
        return db.update("select priority from tickets where id = ?", ticket).getFirst().get("priority");
    }
}
