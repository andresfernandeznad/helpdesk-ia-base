package dev.miacademia.spares.order;

import dev.miacademia.spares.part.Part;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customer;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private BigDecimal total;
    private Instant createdAt;
    private Instant confirmedAt;

    @Column(name = "delivery_date")
    private LocalDate deliveredOn;

    private Instant warehouseNotifiedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<OrderLine> lines = new ArrayList<>();

    protected Order() {}

    public Order(String customer, Instant createdAt) {
        this.customer = customer;
        this.createdAt = createdAt;
        this.status = OrderStatus.PENDING;
        this.total = BigDecimal.ZERO;
    }

    public void add(Part part, int quantity) {
        lines.add(new OrderLine(this, part, quantity));
        recalculate();
    }

    public void remove(Long lineId) {
        requirePending();
        lines.removeIf(line -> line.getId().equals(lineId));
        recalculate();
    }

    public void confirm(Instant now) {
        requirePending();
        status = OrderStatus.CONFIRMED;
        confirmedAt = now;
    }

    public void warehouseNotified(Instant now) {
        warehouseNotifiedAt = now;
    }

    public void applyDiscount(int percent) {
        total = total.multiply(BigDecimal.valueOf(100 - percent)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private void requirePending() {
        if (status != OrderStatus.PENDING) throw new OrderNotPendingException(id);
    }

    private void recalculate() {
        total = lines.stream().map(OrderLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long getId() {
        return id;
    }

    public String getCustomer() {
        return customer;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public LocalDate getDeliveredOn() {
        return deliveredOn;
    }

    public Instant getWarehouseNotifiedAt() {
        return warehouseNotifiedAt;
    }

    public List<OrderLine> getLines() {
        return lines;
    }
}
