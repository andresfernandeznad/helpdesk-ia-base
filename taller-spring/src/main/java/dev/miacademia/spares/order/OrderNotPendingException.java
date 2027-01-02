package dev.miacademia.spares.order;

public class OrderNotPendingException extends RuntimeException {

    public OrderNotPendingException(Long id) {
        super("El pedido " + id + " ya no está pendiente");
    }
}
