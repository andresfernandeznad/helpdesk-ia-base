package dev.miacademia.helpdesk.database.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Informe de tiempos de respuesta")
class ResponseTimesTest {

    private static final String FROM = "2026-11-01T00:00:00+01:00";
    private static final String TO = "2026-12-01T00:00:00+01:00";

    private TestDatabase db;
    private Data data;

    @BeforeEach
    void emptyMonth() {
        db = TestDatabase.migrated();
        data = new Data(db);
    }

    @Test
    void aMonthWithoutTicketsHasNoRows() {
        assertThat(db.query("response-times", FROM, TO)).isEmpty();
    }

    @Test
    void onlyTheFirstReplyCountsAndEachTicketCountsOnce() {
        var id = data.ticket("Villanueva", "2026-11-03T08:00:00Z");
        data.event(id, "REPLY", "2026-11-03T12:00:00Z");
        data.event(id, "REPLY", "2026-11-03T08:30:00Z");
        data.event(id, "NOTE", "2026-11-03T08:05:00Z");
        data.event(id, "ASSIGNED", "2026-11-03T08:01:00Z");

        assertRow(onlyRow(), "Villanueva", 1, 1, 30.0);
    }

    @Test
    void unansweredTicketsCountButDoNotImproveTheMedian() {
        reply("Villanueva", "2026-11-03T08:00:00Z", "2026-11-03T08:10:00Z");
        reply("Villanueva", "2026-11-04T08:00:00Z", "2026-11-04T10:00:00Z");
        data.ticket("Villanueva", "2026-11-05T08:00:00Z");
        data.event(data.ticket("Villanueva", "2026-11-05T08:00:00Z"), "NOTE", "2026-11-05T08:01:00Z");

        assertRow(onlyRow(), "Villanueva", 4, 2, 65.0);
    }

    @Test
    void aTownWithoutRepliesHasNoMedian() {
        data.ticket("Robledal", "2026-11-05T08:00:00Z");

        assertRow(onlyRow(), "Robledal", 1, 0, null);
    }

    @Test
    void itIsTheMedianAndNotTheAverage() {
        reply("Villanueva", "2026-11-03T08:00:00Z", "2026-11-03T08:10:00Z");
        reply("Villanueva", "2026-11-03T08:00:00Z", "2026-11-03T08:20:00Z");
        reply("Villanueva", "2026-11-03T08:00:00Z", "2026-11-06T08:00:00Z");

        assertRow(onlyRow(), "Villanueva", 3, 3, 20.0);
    }

    @Test
    void theMonthIncludesItsFirstInstantAndNotTheNextOne() {
        data.ticket("Villanueva", "2026-10-31T22:59:59Z");
        data.ticket("Villanueva", "2026-10-31T23:00:00Z");
        data.ticket("Villanueva", "2026-11-30T22:59:59.999Z");
        data.ticket("Villanueva", "2026-11-30T23:00:00Z");

        assertRow(onlyRow(), "Villanueva", 2, 0, null);
    }

    @Test
    void aReplyAfterTheMonthStillCounts() {
        reply("Villanueva", "2026-11-30T20:00:00Z", "2026-12-01T20:00:00Z");

        assertRow(onlyRow(), "Villanueva", 1, 1, 1440.0);
    }

    @Test
    void closedTicketsCountAndTownsAreSortedByName() {
        var closed = data.ticket("Robledal", "2026-11-03T08:00:00Z");
        data.event(closed, "REPLY", "2026-11-03T08:15:00Z");
        data.close(closed, "2026-11-03T09:00:00Z");
        reply("Alameda", "2026-11-03T08:00:00Z", "2026-11-03T08:05:00Z");

        var rows = db.query("response-times", FROM, TO);

        assertThat(rows).hasSize(2);
        assertRow(rows.get(0), "Alameda", 1, 1, 5.0);
        assertRow(rows.get(1), "Robledal", 1, 1, 15.0);
    }

    private void reply(String town, String createdAt, String repliedAt) {
        data.event(data.ticket(town, createdAt), "REPLY", repliedAt);
    }

    private Map<String, Object> onlyRow() {
        List<Map<String, Object>> rows = db.query("response-times", FROM, TO);
        assertThat(rows).as("Una fila por municipio").hasSize(1);
        return rows.getFirst();
    }

    private static void assertRow(Map<String, Object> row, String town, long tickets, long answered, Double median) {
        assertThat(row).containsEntry("town", town);
        assertThat(((Number) row.get("tickets")).longValue()).as("tickets de %s", town).isEqualTo(tickets);
        assertThat(((Number) row.get("answered")).longValue()).as("answered de %s", town).isEqualTo(answered);
        if (median == null) assertThat(row.get("median_minutes")).as("Sin respuestas no hay mediana").isNull();
        else assertThat(((Number) row.get("median_minutes")).doubleValue()).as("median_minutes de %s", town).isCloseTo(median, within(0.01));
    }
}
