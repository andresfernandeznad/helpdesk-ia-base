package dev.miacademia.outages;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.outages.model.Outage;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class NoticeTextTest {

    @Test
    void saysWhenAFaultWillBeFixed() {
        assertThat(NoticeText.of(outage(Outage.Kind.AVERIA)))
                .isEqualTo("Hay una averia en Ribera. Prevemos resolverla a las 14:30. Disculpa las molestias.");
    }

    @Test
    void saysTheHoursOfThePlannedWork() {
        assertThat(NoticeText.of(outage(Outage.Kind.PROGRAMADO)))
                .isEqualTo("Corte programado en Ribera el 03/04, de 10:00 a 14:30. Disculpa las molestias.");
    }

    private static Outage outage(Outage.Kind kind) {
        return new Outage("A-1", "Ribera", LocalDateTime.parse("2026-04-03T10:00"), LocalDateTime.parse("2026-04-03T14:30"), kind);
    }
}
