package dev.miacademia.spares.order;

import dev.miacademia.spares.part.PartRepository;
import dev.miacademia.spares.warehouse.WarehouseClient;
import java.time.Clock;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository orders;
    private final PartRepository parts;
    private final AgreementRepository agreements;
    private final WarehouseClient warehouse;
    private final Clock clock;

    OrderService(OrderRepository orders, PartRepository parts, AgreementRepository agreements,
            WarehouseClient warehouse, Clock clock) {
        this.orders = orders;
        this.parts = parts;
        this.agreements = agreements;
        this.warehouse = warehouse;
        this.clock = clock;
    }

    public Slice<Order> list(OrderStatus status, int page, int size) {
        return orders.findByStatusOrderByCreatedAtDescIdDesc(status, PageRequest.of(page, size));
    }

    public Order find(Long id) {
        return orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    @Transactional
    public Order create(String customer, Map<String, Integer> units) {
        var order = new Order(customer, clock.instant());
        units.forEach((code, quantity) ->
                order.add(parts.findByCode(code).orElseThrow(() -> new UnknownPartException(code)), quantity));
        return orders.save(order);
    }

    @Transactional
    public Quote quote(Long id) {
        var order = find(id);
        var total = order.getTotal();
        int discount = agreements.findById(order.getCustomer()).map(Agreement::getDiscount).orElse(0);
        order.applyDiscount(discount);
        return new Quote(total, discount, order.getTotal());
    }

    @Transactional
    public void removeLine(Long id, Long lineId) {
        find(id).remove(lineId);
    }

    @Transactional
    public Order confirm(Long id) {
        var order = find(id);
        warehouse.prepare(id);
        order.warehouseNotified(clock.instant());
        order.getLines().forEach(line -> line.getPart().take(line.getQuantity()));
        order.confirm(clock.instant());
        return order;
    }
}
