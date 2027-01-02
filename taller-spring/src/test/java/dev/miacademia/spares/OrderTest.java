package dev.miacademia.spares;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.miacademia.spares.order.Order;
import dev.miacademia.spares.order.OrderNotPendingException;
import dev.miacademia.spares.order.OrderStatus;
import dev.miacademia.spares.part.NotEnoughStockException;
import dev.miacademia.spares.part.Part;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final Instant NOW = Instant.parse("2026-03-02T09:00:00Z");

    private final Part filter = new Part("P-1", "Filtro", "Kestrel", new BigDecimal("12.50"), 4);
    private final Order order = new Order("Talleres Ruiz", NOW);

    @Test
    void theTotalIsTheSumOfTheLines() {
        order.add(filter, 2);
        order.add(filter, 1);

        assertThat(order.getTotal()).isEqualByComparingTo("37.50");
    }

    @Test
    void aNewOrderIsPending() {
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void confirmsOnlyOnce() {
        order.confirm(NOW);

        assertThat(order.getConfirmedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> order.confirm(NOW)).isInstanceOf(OrderNotPendingException.class);
    }

    @Test
    void appliesADiscount() {
        order.add(filter, 1);
        order.applyDiscount(10);

        assertThat(order.getTotal()).isEqualByComparingTo("11.25");
    }

    @Test
    void takesUnitsFromTheStock() {
        filter.take(3);

        assertThat(filter.getStock()).isEqualTo(1);
        assertThatThrownBy(() -> filter.take(2)).isInstanceOf(NotEnoughStockException.class);
    }

    @Test
    void receivesUnits() {
        filter.receive(6);

        assertThat(filter.getStock()).isEqualTo(10);
    }
}
