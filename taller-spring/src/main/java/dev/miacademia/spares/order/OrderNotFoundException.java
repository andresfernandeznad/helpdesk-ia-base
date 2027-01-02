package dev.miacademia.spares.order;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(Long id) {
        super("No existe el pedido " + id);
    }
}
