package dev.miacademia.compensations;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InheritedRuleTest {

  private static final Instant START = Instant.parse("2026-04-10T00:00:00Z");

  @Test
  @DisplayName("el cálculo del abono ya no tiene el fallo, y lo demás sigue igual")
  void fixed() {
    assertThat(cents(outage(0, 10), outage(2, 3))).as("Falla el cálculo con varios cortes").isEqualTo(1000);
    assertThat(cents(outage(0, 5), outage(4, 8))).as("Dos cortes que se solapan").isEqualTo(800);
    assertThat(cents(outage(0, 5), outage(20, 26))).as("Dos cortes separados").isEqualTo(1100);
    assertThat(cents(outage(0, 3))).as("Un corte corto").isZero();
  }

  private static int cents(Outage... outages) {
    return CompensationRules.creditCents(72000, YearMonth.of(2026, 4), List.of(outages));
  }

  private static Outage outage(int from, int to) {
    return new Outage(START.plusSeconds(from * 3600L), START.plusSeconds(to * 3600L));
  }
}
