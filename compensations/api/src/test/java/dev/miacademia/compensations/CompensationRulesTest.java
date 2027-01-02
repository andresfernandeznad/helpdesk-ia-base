package dev.miacademia.compensations;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompensationRulesTest {

  // The only test that came with the code
  @Test
  void withoutOutagesThereIsNoCredit() {
    assertThat(CompensationRules.creditCents(3000, YearMonth.of(2026, 4), List.of())).isZero();
  }
}
