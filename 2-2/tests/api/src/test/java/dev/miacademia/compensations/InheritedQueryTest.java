package dev.miacademia.compensations;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.YearMonth;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Against the PostgreSQL of the workflow. */
@SpringBootTest
@Transactional
class InheritedQueryTest {

  private static final YearMonth APRIL = YearMonth.of(2026, 4);

  @Autowired Credits credits;
  @Autowired Settlements settlements;

  @Test
  @DisplayName("la liquidación ya no tiene el fallo, y lo demás sigue igual")
  void fixed() {
    customer("Empezó antes", "2026-03-31T00:00:00Z", "2026-04-01T00:00:00Z");
    customer("Empezó dentro", "2026-04-10T00:00:00Z", "2026-04-10T05:00:00Z");
    customer("Sin arreglar", "2026-04-30T12:00:00Z", null);
    customer("Otro mes", "2026-02-10T00:00:00Z", "2026-02-11T00:00:00Z");
    settlements.settle(APRIL);
    assertThat(credits.of(APRIL)).filteredOn(c -> c.customer().matches("Empezó.*|Sin arreglar|Otro mes"))
        .as("Cliente, céntimos").extracting(c -> c.customer() + ": " + c.amountCents())
        .containsExactlyInAnyOrder("Empezó antes: 200", "Empezó dentro: 500", "Sin arreglar: 1000");
  }

  private void customer(String name, String start, String end) {
    credits.addOutage(credits.addCustomer(name, 72000), Instant.parse(start), end == null ? null : Instant.parse(end));
  }
}
