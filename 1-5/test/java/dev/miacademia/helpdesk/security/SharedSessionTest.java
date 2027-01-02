package dev.miacademia.helpdesk.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Una sesión en los dos servidores")
class SharedSessionTest extends SecurityTest {

    @Test
    void whoEntersInOneIsInsideTheOther() {
        try (var other = Server.start()) {
            var browser = browser().as(LUIS);
            expect(200, browser.movesTo(other).get("/session"));
            expect(200, browser.movesTo(server).get("/session"));
        }
    }

    @Test
    void whoLeavesOneLeavesBoth() {
        try (var other = Server.start()) {
            var browser = browser().as(LUIS);
            var copy = browser();
            copy.cookies.putAll(browser.cookies);

            expect(204, browser.movesTo(other).delete("/session"));
            expect(401, copy.get("/session"));
        }
    }

    @Test
    void aRestartDoesNotThrowAnybodyOut() {
        Browser browser;
        try (var before = Server.start()) {
            browser = new Browser(before).as(LUIS);
        }
        try (var after = Server.start()) {
            expect(200, browser.movesTo(after).get("/session"));
        }
    }
}
