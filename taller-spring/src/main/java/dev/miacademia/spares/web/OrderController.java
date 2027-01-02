package dev.miacademia.spares.web;

import dev.miacademia.spares.order.Order;
import dev.miacademia.spares.order.OrderLine;
import dev.miacademia.spares.order.OrderService;
import dev.miacademia.spares.order.OrderStatus;
import dev.miacademia.spares.order.Quote;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
class OrderController {

    record NewLine(@NotBlank String part, @NotNull @Positive Integer quantity) {}

    record NewOrder(@NotBlank String customer, @NotEmpty List<@Valid NewLine> lines) {}

    record LineResponse(Long id, String part, String name, int quantity, BigDecimal price) {
        static LineResponse of(OrderLine line) {
            return new LineResponse(line.getId(), line.getPart().getCode(), line.getPart().getName(),
                    line.getQuantity(), line.getPrice());
        }
    }

    record OrderResponse(Long id, String customer, OrderStatus status, BigDecimal total, Instant createdAt,
            Instant confirmedAt, Instant warehouseNotifiedAt, List<LineResponse> lines) {
        static OrderResponse of(Order order) {
            return new OrderResponse(order.getId(), order.getCustomer(), order.getStatus(), order.getTotal(),
                    order.getCreatedAt(), order.getConfirmedAt(), order.getWarehouseNotifiedAt(),
                    order.getLines().stream().map(LineResponse::of).toList());
        }
    }

    record OrderItem(Long id, String customer, OrderStatus status, BigDecimal total, Instant createdAt,
            List<String> parts) {
        static OrderItem of(Order order) {
            return new OrderItem(order.getId(), order.getCustomer(), order.getStatus(), order.getTotal(),
                    order.getCreatedAt(), order.getLines().stream().map(line -> line.getPart().getName()).toList());
        }
    }

    record OrderPage(List<OrderItem> items, boolean hasNext) {}

    private final OrderService service;

    OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    OrderPage list(@RequestParam(defaultValue = "PENDING") OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var orders = service.list(status, page, size);
        return new OrderPage(orders.map(OrderItem::of).getContent(), orders.hasNext());
    }

    @GetMapping("/{id}")
    OrderResponse get(@PathVariable Long id) {
        return OrderResponse.of(service.find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse create(@Valid @RequestBody NewOrder order) {
        var units = new LinkedHashMap<String, Integer>();
        order.lines().forEach(line -> units.merge(line.part(), line.quantity(), Integer::sum));
        return OrderResponse.of(service.create(order.customer(), units));
    }

    @GetMapping("/{id}/quote")
    Quote quote(@PathVariable Long id) {
        return service.quote(id);
    }

    @DeleteMapping("/{id}/lines/{lineId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeLine(@PathVariable Long id, @PathVariable Long lineId) {
        service.removeLine(id, lineId);
    }

    @PostMapping("/{id}/confirm")
    OrderResponse confirm(@PathVariable Long id) {
        return OrderResponse.of(service.confirm(id));
    }
}
