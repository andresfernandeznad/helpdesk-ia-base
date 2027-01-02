package dev.miacademia.visits;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Visits {
  private static final Logger log = LoggerFactory.getLogger(Visits.class);

  /** Where a technician starts the day. */
  private static final String BASE = "28000";

  private final JdbcClient jdbc;
  private final Travel travel;
  private final Confirmations confirmations;

  public Visits(JdbcClient jdbc, Travel travel, Confirmations confirmations) {
    this.jdbc = jdbc;
    this.travel = travel;
    this.confirmations = confirmations;
  }

  /** The visits that start on that day, in the order in which they start. */
  public List<Visit> on(LocalDate day) {
    ZoneId zone = ZoneId.systemDefault();
    List<Row> rows = jdbc.sql("""
            select id, customer_id, technician_id, starts_at, minutes, notes from visits
            where starts_at >= :from and starts_at < :to order by starts_at, technician_id""")
        .param("from", utc(day.atStartOfDay(zone).toInstant()))
        .param("to", utc(day.plusDays(1).atStartOfDay(zone).toInstant()))
        .query(Visits::row).list();
    List<Visit> visits = new ArrayList<>();
    for (Row row : rows) visits.add(complete(row));
    return visits;
  }

  public Optional<Visit> byId(long id) {
    return jdbc.sql("select id, customer_id, technician_id, starts_at, minutes, notes from visits where id = :id")
        .param("id", id).query(Visits::row).optional().map(this::complete);
  }

  private Visit complete(Row row) {
    String customer = jdbc.sql("select name from customers where id = :id").param("id", row.customerId())
        .query(String.class).single();
    String technician = jdbc.sql("select name from technicians where id = :id").param("id", row.technicianId())
        .query(String.class).single();
    return new Visit(row.id(), customer, technician, row.startsAt(), row.minutes(), row.notes());
  }

  /** Books a visit if the technician can get there, do it and not be late for the next one. */
  @Transactional
  public Visit book(NewVisit visit) {
    log.info("Nueva reserva: " + visit);
    // One booking at a time for each technician, so that two never take the same time
    jdbc.sql("select id from technicians where id = :id for update").param("id", visit.technicianId())
        .query(Long.class).optional().orElseThrow(() -> new UnknownException("technician " + visit.technicianId()));
    Customer customer = jdbc.sql("select name, phone, postcode from customers where id = :id")
        .param("id", visit.customerId()).query(Customer.class).optional()
        .orElseThrow(() -> new UnknownException("customer " + visit.customerId()));
    String from = jdbc.sql("""
            select c.postcode from visits v join customers c on c.id = v.customer_id
            where v.technician_id = :technician and v.starts_at < :start order by v.starts_at desc limit 1""")
        .param("technician", visit.technicianId()).param("start", utc(visit.startsAt()))
        .query(String.class).optional().orElse(BASE);
    int minutes = travel.minutes(from, customer.postcode());
    Instant leaves = visit.startsAt().minusSeconds(60L * minutes);
    Instant ends = visit.startsAt().plusSeconds(60L * visit.minutes());
    boolean busy = jdbc.sql("""
            select exists (select 1 from visits where technician_id = :technician
              and starts_at - travel * interval '1 minute' < :ends
              and starts_at + minutes * interval '1 minute' > :leaves)""")
        .param("technician", visit.technicianId()).param("leaves", utc(leaves)).param("ends", utc(ends))
        .query(Boolean.class).single();
    if (busy) {
      log.error("El técnico " + visit.technicianId() + " ya está ocupado");
      throw new BusyException();
    }
    long id = jdbc.sql("""
            insert into visits (customer_id, technician_id, starts_at, minutes, travel, notes)
            values (:customer, :technician, :start, :minutes, :travel, :notes) returning id""")
        .param("customer", visit.customerId()).param("technician", visit.technicianId())
        .param("start", utc(visit.startsAt())).param("minutes", visit.minutes()).param("travel", minutes)
        .param("notes", visit.notes() == null ? "" : visit.notes()).query(Long.class).single();
    confirmations.send(id, customer.name(), customer.phone());
    return byId(id).orElseThrow();
  }

  private static Row row(ResultSet rs, int n) throws SQLException {
    return new Row(rs.getLong("id"), rs.getLong("customer_id"), rs.getLong("technician_id"),
        rs.getObject("starts_at", OffsetDateTime.class).toInstant(), rs.getInt("minutes"), rs.getString("notes"));
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }

  private record Row(long id, long customerId, long technicianId, Instant startsAt, int minutes, String notes) {}

  private record Customer(String name, String phone, String postcode) {}

  static class BusyException extends RuntimeException {}

  static class UnknownException extends RuntimeException {
    UnknownException(String what) {
      super("Unknown " + what);
    }
  }
}
