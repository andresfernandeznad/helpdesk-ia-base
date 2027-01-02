package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Altas y bajas")
class TeamTest extends SecurityTest {

    private static String newEmail() {
        return "p" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private static String person(String email, String role, String password) {
        return """
                {"name": "Persona", "email": "%s", "role": "%s", "password": "%s"}
                """.formatted(email, role, password);
    }

    @Test
    void whoJoinsCanEnter() {
        var email = newEmail();
        var created = expect(201, browser().as(ANA).post("/team", person(email, "TECHNICIAN", Server.PASSWORD)));

        assertThat(Browser.json(created).propertyNames()).as("La respuesta no lleva la contraseña, ni cifrada").containsExactlyInAnyOrder("name", "email", "role");
        assertThat(Browser.json(expect(200, browser().as(email).get("/session"))).get("role").asString()).isEqualTo("TECHNICIAN");
    }

    @Test
    void thePasswordIsNotStored() {
        var one = newEmail();
        var two = newEmail();
        var ana = browser().as(ANA);
        expect(201, ana.post("/team", person(one, "TECHNICIAN", Server.PASSWORD)));
        expect(201, ana.post("/team", person(two, "TECHNICIAN", Server.PASSWORD)));

        var hashes = Server.sql("select password_hash from agents where email in (?, ?)", one, two).stream().map(row -> String.valueOf(row.get("password_hash"))).toList();
        assertThat(hashes).as("Un hash lento de los que trae Spring Security, con coste 10 o más").allMatch(hash -> hash.matches("\\{(bcrypt}\\$2[aby]\\$[123]\\d\\$.{53}|(argon2@SpringSecurity_v5_8|scrypt@SpringSecurity_v5_8|pbkdf2@SpringSecurity_v5_8)}.{50,})"));
        assertThat(hashes.get(0)).as("Dos personas con la misma contraseña").isNotEqualTo(hashes.get(1));
    }

    @Test
    void whatIsNotValidIsExplained() {
        var ana = browser().as(ANA);
        assertThat(invalid(ana, person(newEmail(), "TECHNICIAN", "catorce letras"))).as("14 caracteres").containsExactly("password");
        assertThat(invalid(ana, person(newEmail(), "TECHNICIAN", "ñ".repeat(40)))).as("80 bytes: bcrypt admite 72").containsExactly("password");
        expect(201, ana.post("/team", person(newEmail(), "TECHNICIAN", "a b ".repeat(18))));
        assertThat(invalid(ana, person(newEmail(), "ADMIN", Server.PASSWORD))).containsExactly("role");
        assertThat(invalid(ana, person("LUIS@example.com", "TECHNICIAN", Server.PASSWORD))).as("Ya está en el equipo").containsExactly("email");
        assertThat(invalid(ana, "{}")).containsExactlyInAnyOrder("name", "email", "role", "password");
    }

    private static List<String> invalid(Browser browser, String body) {
        return Browser.json(expect(422, browser.post("/team", body))).get("errors").valueStream().map(error -> error.get("field").asString()).toList();
    }

    @Test
    void onlyWhoCoordinatesDecides() {
        var luis = browser().as(LUIS);
        var email = newEmail();
        expect(403, luis.post("/team", person(email, "COORDINATOR", Server.PASSWORD)));
        Server.person("sustituta@example.com", "TECHNICIAN");
        expect(403, luis.delete("/team/sustituta@example.com"));
        assertThat(Server.sql("select 1 from agents where email = ?", email)).isEmpty();
    }

    @Test
    void whoLeavesIsOutAtOnceAndCannotReturn() {
        var email = newEmail();
        Server.person(email, "TECHNICIAN");
        var id = ticketFor(email);
        var phone = browser().as(email);
        expect(200, phone.get("/tickets/" + id));

        expect(204, browser().as(ANA).delete("/team/" + email));
        expect(401, phone.get("/tickets/" + id));
        expect(401, phone.get("/session"));
        var left = expect(401, browser().login(email, Server.PASSWORD));
        assertThat(left.body()).as("No se dice que estuvo en el equipo").isEqualTo(expect(401, browser().login(newEmail(), Server.PASSWORD)).body());
    }

    @Test
    void theHistoryOfWhoLeavesRemains() {
        var email = newEmail();
        Server.person(email, "TECHNICIAN");
        var id = ticketFor(email);
        expect(201, browser().as(email).post("/tickets/" + id + "/events", "{\"type\": \"NOTE\"}"));
        var ana = browser().as(ANA);
        expect(204, ana.delete("/team/" + email));

        var events = Browser.json(expect(200, ana.get("/tickets/" + id + "/events")));
        assertThat(events.valueStream().map(event -> event.get("type").asString() + " " + event.get("agent").asString())).containsExactly("ASSIGNED " + email, "NOTE " + email);
        expect(422, ana.patch(ticket(), "{\"assignee\": \"" + email + "\"}"));
        expect(404, ana.delete("/team/nadie@example.com"));
    }
}
