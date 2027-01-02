package dev.miacademia.helpdesk.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Objective 1: a customer registers a ticket and follows it with its key. */
class RegisterTicketTest extends ApiTest {

    @Test
    void registersATicketWithTheDataOfTheCustomer() {
        var ticket = json(created(outage("Villanueva")));

        assertThat(ticket.get("category").asString()).isEqualTo("OUTAGE");
        assertThat(ticket.get("town").asString()).isEqualTo("Villanueva");
        assertThat(ticket.get("description").asString()).isEqualTo("Sin fibra desde las 21:40");
        assertThat(ticket.get("contactPhone").asString()).isEqualTo("600000000");
        assertThat(ticket.get("status").asString()).as("Un aviso nuevo").isEqualTo("OPEN");
        assertThat(ticket.get("assignee").isNull()).as("Un aviso nuevo no tiene técnico").isTrue();
        assertThat(Duration.between(OffsetDateTime.parse(ticket.get("createdAt").asString()).toInstant(), Instant.now()).abs())
                .as("createdAt es el momento del registro").isLessThan(Duration.ofMinutes(1));
    }

    @Test
    void theAddressInTheResponseLeadsToTheTicket() {
        var created = created();
        String location = created.headers().firstValue("Location").orElseThrow();

        var found = send(request("/tickets").uri(created.uri().resolve(location)));

        assertThat(found.statusCode()).as("GET %s (cabecera Location)", location).isEqualTo(200);
        assertThat(json(found)).isEqualTo(json(created));
    }

    @Test
    void findsTheTicketWithItsKey() {
        var created = created();
        var found = get(id(created));

        assertThat(found.statusCode()).isEqualTo(200);
        assertThat(json(found)).isEqualTo(json(created));
        assertThat(etag(found)).as("La misma versión tiene el mismo ETag").isEqualTo(etag(created));
    }

    @Test
    void thePhoneIsOptional() {
        var ticket = json(created("""
                {"category": "QUESTION", "town": "Villanueva", "description": "¿Llega la fibra a la calle Mayor?"}
                """));

        assertThat(ticket.get("contactPhone").isNull()).isTrue();
    }

    @Test
    void twoTicketsHaveDifferentKeys() {
        assertThat(id(created())).isNotEqualTo(id(created()));
    }

    @Test
    void anUnknownKeyIsNotAServerFailure() {
        assertThat(get("no-existe").statusCode()).isEqualTo(404);
    }

    @Test
    void theMomentOfRegistrationHasMilliseconds() {
        for (int i = 0; i < 5; i++) {
            var createdAt = OffsetDateTime.parse(json(created()).get("createdAt").asString());

            assertThat(createdAt.getNano() % 1_000_000).as("createdAt, %s, más allá de los milisegundos", createdAt).isZero();
        }
    }

    @Test
    void theVersionIsStrong() {
        assertThat(etag(created())).as("If-Match no admite un ETag débil (W/)").startsWith("\"").endsWith("\"");
    }
}
