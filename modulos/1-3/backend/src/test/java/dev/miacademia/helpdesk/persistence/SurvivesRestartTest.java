package dev.miacademia.helpdesk.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Sobrevivir a un reinicio")
class SurvivesRestartTest extends ApiTest {

    private Server server;

    @Override
    int port() {
        return server.port();
    }

    private void restart() {
        if (server != null) server.close();
        server = Server.start();
    }

    @Test
    void ticketsAndVersionsAreStillThere() {
        try {
            restart();
            var created = created(outage("Villanueva"));
            var edited = patch(id(created), etag(created), "{\"status\": \"IN_PROGRESS\", \"assignee\": \"ana@example.com\"}");
            assertThat(edited.statusCode()).isEqualTo(200);

            restart();

            var found = get(id(created));
            assertThat(found.statusCode()).as("El aviso después de reiniciar").isEqualTo(200);
            assertThat(json(found)).isEqualTo(json(edited));
            assertThat(etag(found)).as("La versión también se guarda").isEqualTo(etag(edited));
        } finally {
            server.close();
        }
    }

    @Test
    void aRetryAfterTheRestartDoesNotDuplicate() {
        try {
            restart();
            String key = newKey();
            var first = post(key, outage("Villanueva"));

            restart();

            var retry = post(key, outage("Villanueva"));
            assertThat(retry.statusCode()).isEqualTo(201);
            assertThat(json(retry)).isEqualTo(json(first));
        } finally {
            server.close();
        }
    }

    @Test
    void theSchemaComesFromTheMigrations() {
        try {
            restart();
            assertThat(Server.sql("select version from flyway_schema_history where success and version is not null"))
                    .as("Migraciones aplicadas al arrancar: las tres de antes y alguna nueva").hasSizeGreaterThan(3);
        } finally {
            server.close();
        }
    }

    @Test
    void ticketsAreInTheTablesOfTheSchema() {
        try {
            restart();
            var ticket = created(outage("Robledal"));
            patch(id(ticket), etag(ticket), "{\"status\": \"CLOSED\", \"assignee\": \"ana@example.com\"}");

            assertThat(Server.sql("""
                    select t.town, t.status, a.email, t.closed_at is not null as has_date from tickets t
                    join agents a on a.id = t.assignee_id where t.id = ?::uuid
                    """, id(ticket)).getFirst())
                    .containsEntry("town", "Robledal").containsEntry("status", "CLOSED")
                    .containsEntry("email", "ana@example.com").containsEntry("has_date", true);
            var reopened = patch(id(ticket), etag(get(id(ticket))), "{\"status\": \"OPEN\"}");
            assertThat(reopened.statusCode()).as("Reabrir un aviso cerrado").isEqualTo(200);
        } finally {
            server.close();
        }
    }
}
