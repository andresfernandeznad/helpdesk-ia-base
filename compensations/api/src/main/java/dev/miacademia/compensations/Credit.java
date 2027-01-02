package dev.miacademia.compensations;

import java.time.Instant;
import java.time.YearMonth;

/** What is given back to a customer for a month. {@code approvedAt} is null until somebody approves it. */
public record Credit(long id, String customer, YearMonth month, int amountCents, Instant approvedAt) {

  public boolean approved() {
    return approvedAt != null;
  }
}
