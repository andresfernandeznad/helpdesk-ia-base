package dev.miacademia.helpdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Entrar y salir")
class LoginTest extends SecurityTest {

    @Test
    void withTheRightPasswordYouAreSomebody() {
        var browser = browser();
        expect(401, browser.get("/session"));

        var me = Browser.json(expect(200, browser.login("ANA@example.com", Server.PASSWORD)));
        assertThat(me.get("email").asString()).isEqualTo(ANA);
        assertThat(me.get("role").asString()).isEqualTo("COORDINATOR");
        assertThat(Browser.json(expect(200, browser.get("/session")))).as("GET /session dice lo mismo que al entrar").isEqualTo(me);
        assertThat(me.propertyNames()).as("Ni rastro de la contraseña").containsExactlyInAnyOrder("name", "email", "role");
    }

    @Test
    void theAnswerDoesNotSayWhoIsInTheTeam() {
        Server.person("nueva@example.com", "TECHNICIAN");
        var wrongPassword = expect(401, browser().login("nueva@example.com", "no es esta, seguro"));
        var unknownPerson = expect(401, browser().login("nadie@example.com", "no es esta, seguro"));

        assertThat(unknownPerson.body()).as("Misma respuesta con un correo que no existe").isEqualTo(wrongPassword.body());
    }

    @Test
    void theTimeDoesNotSayItEither() {
        long known = Long.MAX_VALUE;
        long unknown = Long.MAX_VALUE;
        browser().login("calienta@example.com", "no es esta, seguro");
        for (int i = 0; i < 4; i++) {
            Server.person("lenta" + i + "@example.com", "TECHNICIAN");
            known = Math.min(known, time("lenta" + i + "@example.com"));
            unknown = Math.min(unknown, time("fantasma" + i + "@example.com"));
        }
        assertThat(unknown).as("Milisegundos con un correo que no existe. Con uno que sí: %d", known).isGreaterThan(known / 3);
    }

    private static long time(String email) {
        var browser = browser();
        browser.get("/session");
        long start = System.nanoTime();
        browser.login(email, "no es esta, seguro");
        return (System.nanoTime() - start) / 1_000_000;
    }

    @Test
    void theCookieIsProtected() {
        var flags = Arrays.stream(browser().as(LUIS).sessionCookie().toLowerCase().split(";")).map(String::strip).toList();

        assertThat(flags).as("JavaScript no puede leerla y solo viaja cifrada").contains("httponly", "secure");
        assertThat(flags).as("Otra web no la envía al cambiar datos").containsAnyOf("samesite=lax", "samesite=strict");
    }

    @Test
    void leavingEndsTheSessionOnTheServer() {
        var browser = browser().as(LUIS);
        var copy = browser();
        copy.cookies.putAll(browser.cookies);

        expect(204, browser.delete("/session"));
        expect(401, copy.get("/session"));
    }

    /** Whoever planted a session in your browser must not find it open after you log in. */
    @Test
    void loggingInChangesTheSession() {
        var attacker = browser().as(LUIS);
        var victim = browser();
        victim.cookies.putAll(attacker.cookies);

        victim.as(ANA);
        var who = attacker.get("/session");
        if (who.statusCode() == 200) assertThat(Browser.json(who).get("email").asString()).as("Con la cookie de antes de entrar").isNotEqualTo(ANA);
    }

    @Test
    void withoutPasswordNobodyEnters() {
        Server.sql("insert into agents (name, email) values ('Sin clave', 'sinclave@example.com')");
        var noPassword = expect(401, browser().login("sinclave@example.com", "null"));
        assertThat(noPassword.body()).as("Misma respuesta que con un correo que no existe").isEqualTo(expect(401, browser().login("tampoco@example.com", "null")).body());
        expect(422, browser().login("sinclave@example.com", ""));
    }
}
