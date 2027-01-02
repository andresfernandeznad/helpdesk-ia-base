package dev.miacademia.helpdesk.database.grading;

import java.util.UUID;

/** Shortcuts to fill the database. All the people are invented. */
final class Data {

    private final TestDatabase db;

    Data(TestDatabase db) {
        this.db = db;
    }

    long agent(String name) {
        return ((Number) db.update("insert into agents (name, email) values (?, ?) returning id",
                name, UUID.randomUUID() + "@example.com").getFirst().get("id")).longValue();
    }

    String ticket(String town, String createdAt) {
        return ticket("QUESTION", town, createdAt);
    }

    String ticket(String category, String town, String createdAt) {
        return db.update("insert into tickets (category, town, description, created_at) values (?, ?, 'Sin señal', ?) returning id",
                category, town, createdAt).getFirst().get("id").toString();
    }

    void assign(String ticket, long agent) {
        db.update("update tickets set status = 'IN_PROGRESS', assignee_id = ? where id = ?", agent, ticket);
    }

    void close(String ticket, String closedAt) {
        db.update("update tickets set status = 'CLOSED', closed_at = ? where id = ?", closedAt, ticket);
    }

    void event(String ticket, String type, String createdAt) {
        db.update("insert into ticket_events (ticket_id, type, created_at) values (?, ?, ?)", ticket, type, createdAt);
    }
}
