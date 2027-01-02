package dev.miacademia.compensations;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** How much is given back for a month. It knows nothing about databases or the web. */
public final class CompensationRules {

  /** Months are those of the customers' calendar. */
  public static final ZoneId ZONE = ZoneId.of("Europe/Madrid");

  private static final Duration SHORTEST = Duration.ofHours(4);
  private static final int SMALLEST_CENTS = 100;

  private CompensationRules() {}

  /** The credit, in cents, or 0 if there is none. */
  public static int creditCents(int feeCents, YearMonth month, List<Outage> outages) {
    Instant from = startOf(month);
    Instant to = startOf(month.plusMonths(1));

    Duration without = Duration.ZERO;
    for (Outage outage : joined(outages, to)) {
      if (Duration.between(outage.start(), outage.end()).compareTo(SHORTEST) < 0) continue;
      Instant start = outage.start().isAfter(from) ? outage.start() : from;
      Instant end = outage.end().isBefore(to) ? outage.end() : to;
      if (end.isAfter(start)) without = without.plus(Duration.between(start, end));
    }

    int cents = BigDecimal.valueOf(feeCents)
        .multiply(BigDecimal.valueOf(without.toMinutes()))
        .divide(BigDecimal.valueOf(Duration.between(from, to).toMinutes()), 0, RoundingMode.HALF_UP)
        .intValueExact();
    return cents < SMALLEST_CENTS ? 0 : cents;
  }

  public static Instant startOf(YearMonth month) {
    return month.atDay(1).atStartOfDay(ZONE).toInstant();
  }

  /** In order, and with those that overlap or touch made one. One that is not fixed lasts until {@code now}. */
  private static List<Outage> joined(List<Outage> outages, Instant now) {
    List<Outage> sorted = outages.stream()
        .map(outage -> outage.end() == null ? new Outage(outage.start(), now) : outage)
        .sorted(Comparator.comparing(Outage::start))
        .toList();
    List<Outage> joined = new ArrayList<>();
    for (Outage next : sorted) {
      Outage last = joined.isEmpty() ? null : joined.getLast();
      if (last == null || next.start().isAfter(last.end())) {
        joined.add(next);
      } else {
        joined.set(joined.size() - 1, new Outage(last.start(), next.end()));
      }
    }
    return joined;
  }
}
