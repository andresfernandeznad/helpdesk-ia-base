package dev.miacademia.compensations;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What can be done with the credits. */
@Service
public class Settlements {

  private final Credits credits;
  private final Clock clock;

  public Settlements(Credits credits, Clock clock) {
    this.credits = credits;
    this.clock = clock;
  }

  /** Calculates the credits of a month that has ended. Doing it again only adds those that are missing. */
  @Transactional
  public int settle(YearMonth month) {
    Instant from = CompensationRules.startOf(month);
    Instant to = CompensationRules.startOf(month.plusMonths(1));
    if (clock.instant().isBefore(to)) throw new MonthNotEnded(month);

    int created = 0;
    for (Customer customer : credits.affected(from, to)) {
      int cents = CompensationRules.creditCents(customer.feeCents(), month, credits.outages(customer.id(), from, to));
      if (cents > 0 && credits.save(customer.id(), month, cents)) created++;
    }
    return created;
  }

  public List<Credit> of(YearMonth month) {
    return credits.of(month);
  }

  /** Approving twice is the same as approving once. */
  @Transactional
  public Credit approve(long id) {
    credits.approve(id, clock.instant());
    return credits.byId(id).orElseThrow(() -> new CreditNotFound(id));
  }

  public static class MonthNotEnded extends RuntimeException {
    public MonthNotEnded(YearMonth month) {
      super("El mes %s todavía no ha terminado".formatted(month));
    }
  }

  public static class CreditNotFound extends RuntimeException {
    public CreditNotFound(long id) {
      super("No existe el abono %d".formatted(id));
    }
  }
}
