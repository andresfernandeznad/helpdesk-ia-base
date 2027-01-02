package dev.miacademia.visits;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** The free times of a day. Working them out is slow, so the answers are kept. */
@Service
public class Slots {
  private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

  private final JdbcClient jdbc;
  private final Map<String, List<Slot>> cache = new ConcurrentHashMap<>();

  public Slots(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** @param query the whole query string of the request, which says what was asked for */
  public List<Slot> free(String query, String postcode, LocalDate day) {
    return cache.computeIfAbsent(query, key -> find(postcode, day));
  }

  private List<Slot> find(String postcode, LocalDate day) {
    record Taken(long technicianId, Instant startsAt) {}
    Set<Taken> taken = new HashSet<>(jdbc.sql("""
            select technician_id, starts_at from visits where starts_at >= :from and starts_at < :to""")
        .param("from", day.atStartOfDay(MADRID).toOffsetDateTime())
        .param("to", day.plusDays(1).atStartOfDay(MADRID).toOffsetDateTime())
        .query((rs, n) -> new Taken(rs.getLong(1), rs.getObject(2, OffsetDateTime.class).toInstant())).list());
    record Technician(long id, String name) {}
    List<Slot> slots = new ArrayList<>();
    for (Technician t : jdbc.sql("select id, name from technicians order by id").query(Technician.class).list()) {
      for (LocalTime time = LocalTime.of(8, 0); time.isBefore(LocalTime.of(20, 0)); time = time.plusMinutes(45)) {
        Instant start = day.atTime(time).atZone(MADRID).toInstant();
        if (!taken.contains(new Taken(t.id(), start))) slots.add(new Slot(t.id(), t.name(), postcode, start));
      }
    }
    return slots;
  }
}
