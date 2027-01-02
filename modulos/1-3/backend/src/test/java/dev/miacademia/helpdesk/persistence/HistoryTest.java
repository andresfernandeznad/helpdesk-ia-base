package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Historial, o todo o nada")
class HistoryTest extends ApiTest {

    @Test
    void assigningLeavesATrace() {
        var ticket = created();
        var assigned = patch(id(ticket), etag(ticket), "{\"assignee\": \"ana@example.com\"}");
        var moved = patch(id(ticket), etag(assigned), "{\"assignee\": \"luis@example.com\"}");
        // Neither of these assigns the ticket to anyone
        var described = patch(id(ticket), etag(moved), "{\"description\": \"Ya hay luz\", \"assignee\": \"luis@example.com\"}");
        patch(id(ticket), etag(described), "{\"assignee\": null}");

        var events = json(events(id(ticket)));
        assertThat(events.valueStream().map(event -> event.get("type").asString() + " " + event.get("agent").asString()))
                .containsExactly("ASSIGNED ana@example.com", "ASSIGNED luis@example.com");
        assertThat(events.get(0).get("createdAt").isString()).isTrue();
    }

    @Test
    void repliesAndNotesAreAddedToTheHistory() {
        var ticket = created();

        assertThat(addEvent(id(ticket), "{\"type\": \"REPLY\", \"agent\": \"ana@example.com\"}").statusCode()).isEqualTo(201);
        assertThat(addEvent(id(ticket), "{\"type\": \"NOTE\"}").statusCode()).isEqualTo(201);

        var events = json(events(id(ticket)));
        assertThat(events.valueStream().map(event -> event.get("type").asString())).containsExactly("REPLY", "NOTE");
        assertThat(events.get(1).get("agent").isNull()).isTrue();
        assertThat(json(events(id(created())))).as("El historial de otro aviso").isEmpty();
    }

    @Test
    void wrongEventsSayWhatToCorrect() {
        var id = id(created());

        var unknownType = addEvent(id, "{\"type\": \"ASSIGNED\"}");
        assertThat(unknownType.statusCode()).as("ASSIGNED solo lo pone la aplicación").isEqualTo(422);
        assertThat(invalidFields(unknownType)).containsExactly("type");
        var unknownAgent = addEvent(id, "{\"type\": \"NOTE\", \"agent\": \"nadie@example.com\"}");
        assertThat(unknownAgent.statusCode()).isEqualTo(422);
        assertThat(invalidFields(unknownAgent)).containsExactly("agent");
        assertThat(events("no-existe").statusCode()).isEqualTo(404);
        assertThat(addEvent("2f1d3c52-7a4e-4a52-8f5e-0a8f6c1b0d11", "{\"type\": \"NOTE\"}").statusCode()).isEqualTo(404);
    }

    @Test
    void anUnknownAssigneeIsRejected() {
        var ticket = created();
        var response = patch(id(ticket), etag(ticket), "{\"assignee\": \"nadie@example.com\"}");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(invalidFields(response)).containsExactly("assignee");
    }

    @Test
    void ifTheTraceCannotBeSavedNeitherIsTheChange() {
        var ticket = created();
        // The database rejects every new event of this ticket, as a full disk or a bug would
        Server.sql("""
                create or replace function reject_event() returns trigger language plpgsql as
                $$ begin raise exception 'rejected by the test'; end $$
                """);
        Server.sql("create trigger reject_event before insert on ticket_events for each row when (new.ticket_id = '%s') execute function reject_event()"
                .formatted(id(ticket)));
        try {
            var response = send(request("/tickets/" + id(ticket)).header("Content-Type", MERGE_PATCH).header("If-Match", etag(ticket))
                    .method("PATCH", HttpRequest.BodyPublishers.ofString("{\"status\": \"IN_PROGRESS\", \"assignee\": \"ana@example.com\"}")));

            assertThat(response.statusCode()).as("No se ha podido guardar").isGreaterThanOrEqualTo(500);
            assertThat(response.body()).as("Sin detalles internos").doesNotContain("rejected by the test", "ticket_events", "Exception");
        } finally {
            Server.sql("drop trigger reject_event on ticket_events");
        }
        assertThat(json(get(id(ticket)))).as("El aviso, tal como estaba").isEqualTo(json(ticket));
        assertThat(etag(get(id(ticket)))).isEqualTo(etag(ticket));
    }

    @Test
    void ifTheChangeCannotBeSavedNeitherIsTheTrace() {
        var ticket = created();
        Server.sql("""
                create or replace function reject_change() returns trigger language plpgsql as
                $$ begin raise exception 'rejected by the test'; end $$
                """);
        Server.sql("create trigger reject_change before update on tickets for each row when (new.id = '%s') execute function reject_change()"
                .formatted(id(ticket)));
        try {
            var response = send(request("/tickets/" + id(ticket)).header("Content-Type", MERGE_PATCH).header("If-Match", etag(ticket))
                    .method("PATCH", HttpRequest.BodyPublishers.ofString("{\"assignee\": \"ana@example.com\"}")));

            assertThat(response.statusCode()).as("No se ha podido guardar").isGreaterThanOrEqualTo(500);
        } finally {
            Server.sql("drop trigger reject_change on tickets");
        }
        assertThat(json(events(id(ticket)))).as("Nadie ha llegado a tener el caso").isEmpty();
    }

    @Test
    void ifTheTicketIsNotCreatedTheKeyIsNotUsedUp() {
        Server.sql("""
                create or replace function reject_ticket() returns trigger language plpgsql as
                $$ begin raise exception 'rejected by the test'; end $$
                """);
        Server.sql("create trigger reject_ticket before insert on tickets for each row when (new.town = 'Averiada') execute function reject_ticket()");
        String key = newKey();
        try {
            var failed = send(request("/tickets").header("Content-Type", JSON).header("Idempotency-Key", key)
                    .POST(HttpRequest.BodyPublishers.ofString(outage("Averiada"))));
            assertThat(failed.statusCode()).isGreaterThanOrEqualTo(500);
        } finally {
            Server.sql("drop trigger reject_ticket on tickets");
        }

        var retry = post(key, outage("Averiada"));
        assertThat(retry.statusCode()).as("Reintentar cuando la base de datos ya funciona").isEqualTo(201);
        assertThat(get(id(retry)).statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> events(String ticket) {
        return send(request("/tickets/" + ticket + "/events"));
    }

    private HttpResponse<String> addEvent(String ticket, String body) {
        return send(request("/tickets/" + ticket + "/events").header("Content-Type", JSON).POST(HttpRequest.BodyPublishers.ofString(body)));
    }

}
