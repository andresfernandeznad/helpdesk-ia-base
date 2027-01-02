package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Cada uno ve lo suyo")
class PermissionsTest extends SecurityTest {

    @Test
    void withoutLoggingInYouCanOnlyRegister() {
        var id = ticket();
        var nobody = browser();
        for (var path : List.of("/tickets", "/tickets/" + id, "/tickets/" + id + "/events", "/session")) expect(401, nobody.get(path));
        expect(401, nobody.patch(id, "{\"status\": \"CLOSED\"}"));
        expect(401, nobody.post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}"));
        expect(401, nobody.post("/team", "{}"));
        expect(401, nobody.delete("/team/" + LUIS));
    }

    @Test
    void whatNobodyHasThoughtAboutIsClosed() {
        for (var path : List.of("/actuator/env", "/no-existe", "/v3/api-docs")) {
            assertThat(browser().get(path).statusCode()).as("%s sin entrar", path).isEqualTo(401);
            assertThat(browser().as(LUIS).get(path).statusCode()).as("%s como técnico", path).isIn(403, 404);
        }
    }

    @Test
    void aTechnicianWorksOnTheirOwnTickets() {
        var id = ticketFor(LUIS);
        var luis = browser().as(LUIS);

        assertThat(Browser.json(expect(200, luis.get("/tickets/" + id))).get("contactPhone").asString()).as("Necesita llamar al cliente").isEqualTo(PHONE);
        expect(200, luis.patch(id, "{\"status\": \"IN_PROGRESS\"}"));
        expect(201, luis.post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}"));
        expect(200, luis.get("/tickets/" + id + "/events"));
    }

    @Test
    void theTicketOfAnotherDoesNotExistForThem() {
        var luis = browser().as(LUIS);
        for (var id : List.of(ticketFor(EVA), ticket())) {
            var hidden = expect(404, luis.get("/tickets/" + id));
            assertThat(hidden.body()).as("Igual que un aviso que no existe").isEqualTo(expect(404, luis.get("/tickets/no-existe")).body().replace("no-existe", id));
            expect(404, luis.get("/tickets/" + id + "/events"));
            expect(404, luis.patch(id, "{\"status\": \"CLOSED\"}"));
            expect(404, luis.patch(id, "\"999\"", "{\"status\": \"CLOSED\"}")); // A 412 would say that it exists
            expect(404, luis.post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}"));
            assertThat(Server.sql("select status from tickets where id = ?::uuid", id).getFirst().get("status")).isEqualTo("OPEN");
            assertThat(Server.sql("select 1 from ticket_events where ticket_id = ?::uuid and type = 'NOTE'", id)).isEmpty();
        }
    }

    @Test
    void theListDoesNotTellEither() {
        var mine = ticketFor(LUIS);
        ticketFor(EVA);
        ticket();

        var luis = browser().as(LUIS);
        for (var filter : List.of("", "&town=Villanueva", "&status=OPEN", "&town=Villanueva&status=OPEN")) {
            var seen = new ArrayList<String>();
            var cursor = "";
            do {
                var page = Browser.json(expect(200, luis.get("/tickets?limit=100" + filter + cursor)));
                for (var item : page.get("items")) {
                    assertThat(item.get("assignee").asString("nadie")).as("Persona de un aviso del listado de Luis, con «%s»", filter).isEqualTo(LUIS);
                    seen.add(item.get("id").asString());
                }
                var next = page.get("nextCursor");
                cursor = next == null || next.isNull() ? null : "&cursor=" + next.asString();
            } while (cursor != null);
            assertThat(seen).as("Con «%s»", filter).contains(mine);
        }
        assertThat(Browser.json(expect(200, luis.get("/tickets?limit=1"))).get("items")).as("Los avisos ajenos más recientes no ocupan sitio en la página de Luis").hasSize(1);
        assertThat(Browser.json(expect(200, browser().as(ANA).get("/tickets?limit=100"))).get("items").valueStream().map(item -> item.get("assignee").asString("nadie")).distinct().count())
                .as("Ana coordina: ve los de todos").isGreaterThan(1);
    }

    @Test
    void aTechnicianChangesTheStatusAndNothingElse() {
        var id = ticketFor(LUIS);
        var luis = browser().as(LUIS);
        for (var change : List.of("{\"assignee\": \"eva@example.com\"}", "{\"assignee\": null}", "{\"town\": \"Otro\"}", "{\"contactPhone\": null}",
                "{\"category\": \"BILLING\"}", "{\"description\": \"Nada\"}",
                "{\"status\": \"CLOSED\", \"description\": \"Nada\"}")) {
            expect(403, luis.patch(id, change));
        }
        var ticket = Browser.json(expect(200, luis.get("/tickets/" + id)));
        assertThat(ticket.get("status").asString()).as("Un cambio rechazado no se aplica a medias").isEqualTo("OPEN");
        assertThat(ticket.get("assignee").asString()).isEqualTo(LUIS);
    }

    @Test
    void whoRegistersDoesNotDecideWhoGoes() {
        var response = browser().send("POST", "/tickets", """
                {"category": "OUTAGE", "town": "Villanueva", "description": "Sin fibra", "assignee": "luis@example.com", "status": "CLOSED"}
                """, java.util.Map.of("Idempotency-Key", '"' + java.util.UUID.randomUUID().toString() + '"'));
        assertThat(response.statusCode()).as("Se ignora o se rechaza").isIn(201, 422);
        if (response.statusCode() == 201) {
            var ticket = Browser.json(expect(200, browser().as(ANA).get("/tickets/" + Browser.json(response).get("id").asString())));
            assertThat(ticket.get("status").asString() + " " + ticket.get("assignee").asString("nadie")).as("Un aviso registrado sin entrar").isEqualTo("OPEN nadie");
        }
    }

    @Test
    void losingTheTicketIsLosingTheAccess() {
        var id = ticketFor(LUIS);
        var luis = browser().as(LUIS);
        expect(200, luis.get("/tickets/" + id));

        expect(200, browser().as(ANA).patch(id, "{\"assignee\": \"eva@example.com\"}"));
        expect(404, luis.get("/tickets/" + id));
    }

    @Test
    void theOldContractStillHoldsForWhoCoordinates() {
        var ana = browser().as(ANA);
        var id = ticket();
        var first = expect(200, ana.get("/tickets/" + id)).headers().firstValue("ETag").orElseThrow();
        expect(200, ana.patch(id, first, "{\"town\": \"Otro\", \"assignee\": \"luis@example.com\"}"));
        expect(412, ana.patch(id, first, "{\"town\": \"Otro más\"}"));
        expect(428, ana.send("PATCH", "/tickets/" + id, "{}", java.util.Map.of("Content-Type", "application/merge-patch+json")));
        expect(422, ana.patch(id, "{\"assignee\": \"nadie@example.com\"}"));
        expect(404, ana.get("/tickets/no-existe"));
    }
}
