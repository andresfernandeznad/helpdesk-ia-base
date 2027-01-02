package dev.miacademia.compensations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** It came with the code. Whoever wrote it says that it always passed on their computer. */
class AprilReportTest {

  private static final YearMonth APRIL = YearMonth.of(2026, 4);
  private static final List<Credit> CREDITS = new ArrayList<>();

  @Test
  void theLastDayOfAprilIsOnePartOfThirty() {
    Instant start = LocalDateTime.of(2026, 4, 30, 0, 0).atZone(ZoneId.systemDefault()).toInstant();
    Outage wholeDay = new Outage(start, start.plus(Duration.ofHours(24)));
    assertThat(CompensationRules.creditCents(3000, APRIL, List.of(wholeDay))).isEqualTo(100);
  }

  @Test
  void decemberHasNotEnded() {
    Settlements settlements = new Settlements(mock(), Clock.systemUTC());
    assertThatThrownBy(() -> settlements.settle(YearMonth.of(2026, 12))).isInstanceOf(Settlements.MonthNotEnded.class);
  }

  @Test
  void pendingCreditsAreNotInTheFile() {
    CREDITS.add(new Credit(1, "Luis", APRIL, 900, null));
    assertThat(CreditExport.csv(CREDITS).lines()).hasSize(1);
  }

  @Test
  void theFileGoesByName() {
    CREDITS.add(approved(2, "Zoe"));
    CREDITS.add(approved(3, "Ana"));
    assertThat(CreditExport.csv(CREDITS).lines()).containsExactly("cliente;mes;importe", "Ana;2026-04;5,00", "Zoe;2026-04;5,00");
  }

  private static Credit approved(long id, String customer) {
    return new Credit(id, customer, APRIL, 500, Instant.parse("2026-05-02T10:00:00Z"));
  }
}
