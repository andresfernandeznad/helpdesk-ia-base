package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Part 2: personal data have an expiry date. */
@DisplayName("Datos con fecha de caducidad")
class PrivacyTest extends SecurityTest {

    private static String closed(String phone, int daysAgo) {
        return close(ticket(phone), daysAgo);
    }

    private static String close(String id, int daysAgo) {
        Server.sql("update tickets set status = 'CLOSED', created_at = now() - make_interval(days => ? + 1), closed_at = now() - make_interval(days => ?) where id = ?::uuid", daysAgo, daysAgo, id);
        return id;
    }

    private static String randomPhone() {
        return "6" + (10_000_000 + new java.util.Random().nextInt(89_999_999));
    }

    private static int clean() {
        return Browser.json(expect(200, browser().as(ANA).post("/privacy/cleanup", "{}"))).get("cleaned").asInt();
    }

    @Test
    void oldCasesLoseTheirPersonalDataAndNothingElse() {
        var id = close(ticketFor(LUIS), 366);
        var ana = browser().as(ANA);
        expect(201, ana.post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}"));
        var before = Browser.json(ana.get("/tickets/" + id));
        clean();

        var after = Browser.json(expect(200, ana.get("/tickets/" + id)));
        assertThat(after.get("contactPhone").isNull()).as("El teléfono ya no está").isTrue();
        assertThat(after.get("description").asString()).as("El texto libre también puede llevar nombres").isEqualTo("[borrado]");
        for (var kept : List.of("id", "category", "town", "status", "assignee", "createdAt")) assertThat(after.get(kept)).as(kept).isEqualTo(before.get(kept));
        assertThat(Browser.json(expect(200, ana.get("/tickets/" + id + "/events")))).as("El historial sigue").hasSize(2);
    }

    @Test
    void noCopyIsLeftInAnyTable() {
        var phone = randomPhone();
        var name = "Carmen" + randomPhone();
        close(ticket(phone, "Sin fibra en casa de " + name), 400);

        var changedPhone = randomPhone();
        var changed = ticket(changedPhone);
        expect(200, browser().as(ANA).patch(changed, "{\"contactPhone\": \"" + randomPhone() + "\"}"));
        close(changed, 400);

        var withoutPhone = "Jorge" + randomPhone();
        close(ticket(null, "Avisar a " + withoutPhone), 400);
        clean();

        assertThat(tablesWith(phone)).as("Tablas donde sigue el teléfono").isEmpty();
        assertThat(tablesWith(name)).as("Tablas donde sigue el texto, que lleva un nombre").isEmpty();
        assertThat(tablesWith(changedPhone)).as("Tablas donde sigue un teléfono que se corrigió después de registrar el aviso").isEmpty();
        assertThat(tablesWith(withoutPhone)).as("Tablas donde sigue el texto de un aviso sin teléfono").isEmpty();
    }

    private static List<String> tablesWith(String text) {
        return Server.sql("select table_name from information_schema.tables where table_schema = 'public' and table_type = 'BASE TABLE'").stream()
                .map(row -> (String) row.get("table_name"))
                .filter(table -> !Server.sql("select 1 from \"" + table + "\" as row where row::text like ? limit 1", "%" + text + "%").isEmpty()).toList();
    }

    @Test
    void whatIsStillNeededStays() {
        var recentPhone = randomPhone();
        var recent = closed(recentPhone, 364);
        var openPhone = randomPhone();
        var open = ticket(openPhone);
        Server.sql("update tickets set created_at = now() - interval '900 days' where id = ?::uuid", open);
        clean();

        var ana = browser().as(ANA);
        assertThat(Browser.json(ana.get("/tickets/" + recent)).get("contactPhone").asString()).as("Cerrado hace 364 días").isEqualTo(recentPhone);
        assertThat(Browser.json(ana.get("/tickets/" + open)).get("contactPhone").asString()).as("Sin cerrar, aunque sea muy antiguo").isEqualTo(openPhone);
    }

    @Test
    void repeatingItFindsNothingToDo() {
        closed(randomPhone(), 500);
        closed(randomPhone(), 500);
        assertThat(clean()).as("Avisos limpiados la primera vez").isGreaterThanOrEqualTo(2);
        assertThat(clean()).as("Y la segunda").isZero();
    }

    @Test
    void whoHadItOpenFindsOutThatItHasChanged() {
        var id = closed(randomPhone(), 366);
        var ana = browser().as(ANA);
        var etag = ana.get("/tickets/" + id).headers().firstValue("ETag").orElseThrow();
        clean();

        expect(412, ana.patch(id, etag, "{\"town\": \"Otro\"}"));
    }

    @Test
    void aRecentRetryStillWorks() {
        var body = "{\"category\": \"QUESTION\", \"town\": \"Villar\", \"description\": \"Una duda\"}";
        var key = Map.of("Idempotency-Key", '"' + UUID.randomUUID().toString() + '"');
        var first = expect(201, browser().send("POST", "/tickets", body, key));
        closed(randomPhone(), 366);
        clean();

        assertThat(expect(201, browser().send("POST", "/tickets", body, key)).body()).as("Limpiar lo antiguo no olvida las claves recientes").isEqualTo(first.body());
    }

    @Test
    void onlyWhoCoordinatesCanDoIt() {
        expect(403, browser().as(LUIS).post("/privacy/cleanup", "{}"));
        var nobody = browser();
        nobody.get("/session"); // It brings the token: what is missing is the person
        expect(401, nobody.post("/privacy/cleanup", "{}"));
    }
}
