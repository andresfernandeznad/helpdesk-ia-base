package dev.miacademia.compensations;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The only class that talks to the database. */
@Repository
public class Credits {

  private static final String SELECT = """
      select c.id, cu.name, c.month, c.amount_cents, c.approved_at
      from credits c join customers cu on cu.id = c.customer_id
      """;

  private final JdbcClient db;

  public Credits(JdbcClient db) {
    this.db = db;
  }

  public long addCustomer(String name, int feeCents) {
    return db.sql("insert into customers (name, fee_cents) values (:name, :fee) returning id")
        .param("name", name).param("fee", feeCents).query(Long.class).single();
  }

  /** {@code end} is null if it is not fixed yet. */
  public void addOutage(long customerId, Instant start, Instant end) {
    db.sql("insert into outages (customer_id, started_at, ended_at) values (:customer, :start, :end)")
        .param("customer", customerId).param("start", at(start)).param("end", end == null ? null : at(end)).update();
  }

  /** Who had some time without service between both moments. */
  public List<Customer> affected(Instant from, Instant to) {
    return db.sql("""
        select cu.id, cu.name, cu.fee_cents from customers cu
        where exists (select 1 from outages o where o.customer_id = cu.id
                      and o.started_at < :to and (o.ended_at is null or o.ended_at > :from))
        order by cu.id""")
        .param("from", at(from)).param("to", at(to))
        .query((row, n) -> new Customer(row.getLong("id"), row.getString("name"), row.getInt("fee_cents"))).list();
  }

  /** The outages of a customer between both moments. */
  public List<Outage> outages(long customerId, Instant from, Instant to) {
    return db.sql("""
        select started_at, ended_at from outages
        where customer_id = :customer and started_at >= :from and started_at < :to
        order by started_at""")
        .param("customer", customerId).param("from", at(from)).param("to", at(to))
        .query((row, n) -> new Outage(instant(row, "started_at"), instant(row, "ended_at"))).list();
  }

  /** Saves a credit, unless that customer already has one for that month. Says whether it has saved it. */
  public boolean save(long customerId, YearMonth month, int amountCents) {
    return db.sql("""
        insert into credits (customer_id, month, amount_cents) values (:customer, :month, :amount)
        on conflict (customer_id, month) do nothing""")
        .param("customer", customerId).param("month", month.atDay(1)).param("amount", amountCents).update() == 1;
  }

  /** Those of a month, by name of the customer. */
  public List<Credit> of(YearMonth month) {
    return db.sql(SELECT + "where c.month = :month order by cu.name, c.id")
        .param("month", month.atDay(1)).query(Credits::credit).list();
  }

  public Optional<Credit> byId(long id) {
    return db.sql(SELECT + "where c.id = :id").param("id", id).query(Credits::credit).optional();
  }

  /** Approves it. If it already was, it keeps its first date. */
  public void approve(long id, Instant when) {
    db.sql("update credits set approved_at = :when where id = :id and approved_at is null")
        .param("id", id).param("when", at(when)).update();
  }

  private static Credit credit(ResultSet row, int n) throws SQLException {
    return new Credit(row.getLong("id"), row.getString("name"), YearMonth.from(row.getObject("month", LocalDate.class)),
        row.getInt("amount_cents"), instant(row, "approved_at"));
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    Timestamp value = row.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
