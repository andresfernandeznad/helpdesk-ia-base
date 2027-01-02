package dev.miacademia.helpdesk.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Probar contraseñas no sale gratis")
class GuessingTest extends SecurityTest {

    private static final String WRONG = "no es esta, seguro";

    @Test
    void theSixthAttemptDoesNotCount() {
        Server.person("objetivo@example.com", "TECHNICIAN");
        for (int i = 0; i < 5; i++) expect(401, browser().login(i % 2 == 0 ? "objetivo@example.com" : "Objetivo@Example.com", WRONG));

        expect(429, browser().login("objetivo@example.com", WRONG));
        expect(429, browser().login("objetivo@example.com", Server.PASSWORD));
        expect(200, browser().login(LUIS, Server.PASSWORD));
    }

    @Test
    void anUnknownEmailIsTreatedTheSame() {
        for (int i = 0; i < 5; i++) expect(401, browser().login("inventado@example.com", WRONG));
        expect(429, browser().login("inventado@example.com", WRONG));
    }

    @Test
    void theOtherServerCountsToo() {
        Server.person("reparto@example.com", "TECHNICIAN");
        try (var other = Server.start()) {
            for (int i = 0; i < 5; i++) expect(401, (i % 2 == 0 ? browser() : new Browser(other)).login("reparto@example.com", WRONG));
            expect(429, browser().login("reparto@example.com", Server.PASSWORD));
            expect(429, new Browser(other).login("reparto@example.com", Server.PASSWORD));
        }
    }

    @Test
    void enteringStartsTheCountAgain() {
        Server.person("despistada@example.com", "TECHNICIAN");
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < 4; i++) expect(401, browser().login("despistada@example.com", WRONG));
            expect(200, browser().login("despistada@example.com", Server.PASSWORD));
        }
    }
}
