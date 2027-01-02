package dev.miacademia.helpdesk.database.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Repartir sin pisarse")
class TakeNextTicketTest {

    private TestDatabase db;
    private Data data;
    private long ana;
    private long luis;

    @BeforeEach
    void twoAgents() {
        db = TestDatabase.migrated();
        data = new Data(db);
        ana = data.agent("Ana");
        luis = data.agent("Luis");
    }

    @Test
    void highPriorityFirstAndThenTheOldest() {
        // Inserted from newest to oldest on purpose: the date decides, not the order of arrival
        var recent = data.ticket("Villanueva", "2026-11-03T09:00:00Z");
        var old = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        var low = data.ticket("Villanueva", "2026-11-03T07:00:00Z");
        var urgent = data.ticket("Villanueva", "2026-11-03T10:00:00Z");
        db.update("update tickets set priority = 'LOW' where id = ?", low);
        db.update("update tickets set priority = 'HIGH' where id = ?", urgent);

        assertThat(List.of(take(ana), take(ana), take(ana), take(ana))).containsExactly(urgent, old, recent, low);
    }

    @Test
    void takingATicketAssignsItAndLeavesATrace() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");

        assertThat(take(ana)).isEqualTo(id);

        assertThat(db.update("select status, assignee_id from tickets where id = ?", id).getFirst())
                .containsEntry("status", "IN_PROGRESS").containsEntry("assignee_id", ana);
        assertThat(db.update("select type, agent_id from ticket_events where ticket_id = ?", id))
                .containsExactly(Map.of("type", "ASSIGNED", "agent_id", ana));
    }

    @Test
    void withNothingToTakeThereAreNoRowsAndNoTrace() {
        data.assign(data.ticket("Villanueva", "2026-11-03T08:00:00Z"), luis);
        data.close(data.ticket("Villanueva", "2026-11-03T08:00:00Z"), "2026-11-03T09:00:00Z");

        assertThat(db.query("take-next-ticket", ana)).isEmpty();
        assertThat(db.update("select id from ticket_events")).isEmpty();
    }

    @Test
    void nobodyWaitsForATicketThatIsBeingTaken() throws SQLException {
        var first = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        var second = data.ticket("Villanueva", "2026-11-03T09:00:00Z");

        try (var slow = db.connect(); var fast = db.connect()) {
            slow.setAutoCommit(false);
            assertThat(take(slow, ana)).isEqualTo(first);
            // The first one has not committed yet
            try (var statement = fast.createStatement()) {
                statement.execute("set lock_timeout = '2s'");
            }
            assertThat(take(fast, luis)).as("El segundo agente debe llevarse el siguiente, sin esperar").isEqualTo(second);
            slow.rollback();
        }
        assertThat(take(luis)).as("Si el primero se arrepiente, el aviso vuelve a estar libre").isEqualTo(first);
    }

    @Test
    void twentyAgentsAtOnceTakeTwentyDifferentTickets() throws Exception {
        for (int i = 0; i < 20; i++) data.ticket("Villanueva", "2026-11-03T08:%02d:00Z".formatted(i));
        var start = new CyclicBarrier(20);
        List<Future<String>> futures = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                var agent = i % 2 == 0 ? ana : luis;
                futures.add(executor.submit(() -> {
                    try (var connection = db.connect()) {
                        start.await();
                        return take(connection, agent);
                    }
                }));
            }
        }
        List<String> taken = new ArrayList<>();
        for (var future : futures) taken.add(future.get());

        assertThat(taken).as("Ningún aviso repartido dos veces").doesNotContainNull().doesNotHaveDuplicates().hasSize(20);
        assertThat(db.update("select id from ticket_events where type = 'ASSIGNED'")).hasSize(20);
    }

    private String take(long agent) {
        return id(db.query("take-next-ticket", agent));
    }

    private static String take(Connection connection, long agent) throws SQLException {
        return id(TestDatabase.query(connection, "take-next-ticket", agent));
    }

    private static String id(List<Map<String, Object>> rows) {
        return rows.isEmpty() ? null : String.valueOf(rows.getFirst().get("id"));
    }
}
