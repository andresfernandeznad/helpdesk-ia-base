package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Nadie actúa en tu nombre")
class ForgeryTest extends SecurityTest {

    /** If a forged request does get through, the other tests still have their people. */
    private static final String SPARE = "suplente@example.com";

    @BeforeAll
    static void addSpare() {
        Server.person(SPARE, "TECHNICIAN");
    }

    @Test
    void anotherSiteCannotUseYourSession() {
        var id = ticketFor(LUIS);
        var ana = browser().as(ANA).withoutToken();

        expect(403, ana.patch(id, "{\"status\": \"CLOSED\"}"));
        expect(403, ana.post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}"));
        expect(403, ana.delete("/team/" + SPARE));
        expect(403, ana.delete("/session"));
        expect(200, ana.get("/tickets/" + id));
        assertThat(Server.sql("select status from tickets where id = ?::uuid", id).getFirst().get("status")).isEqualTo("OPEN");
    }

    @Test
    void anInventedTokenIsNotEnough() {
        var ana = browser().as(ANA).withoutToken();
        expect(403, ana.send("DELETE", "/team/" + SPARE, null, Map.of("X-XSRF-TOKEN", "00000000-0000-0000-0000-000000000000")));
    }

    @Test
    void anotherOriginIsNotInvitedToReadTheAnswers() {
        var id = ticketFor(LUIS);
        var answer = browser().as(ANA).send("GET", "/tickets/" + id, null, Map.of("Origin", "https://otra-web.example"));
        assertThat(answer.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();

        var preflight = browser().send("OPTIONS", "/tickets/" + id, null, Map.of("Origin", "https://otra-web.example", "Access-Control-Request-Method", "PATCH"));
        assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    void theHistoryIsSignedByTheSession() {
        var id = ticketFor(LUIS);
        var luis = browser().as(LUIS);

        var note = Browser.json(expect(201, luis.post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}")));
        assertThat(note.get("agent").asString()).isEqualTo(LUIS);

        var forged = Browser.json(expect(422, luis.post("/tickets/" + id + "/events", "{\"type\": \"REPLY\", \"agent\": \"ana@example.com\"}")));
        assertThat(forged.get("errors").get(0).get("field").asString()).isEqualTo("agent");
        assertThat(Server.sql("select 1 from ticket_events where ticket_id = ?::uuid and type = 'REPLY'", id)).isEmpty();
    }
}
