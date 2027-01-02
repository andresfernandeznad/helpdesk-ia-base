package dev.miacademia.spares.part;

public class NotEnoughStockException extends RuntimeException {

    public NotEnoughStockException(String code) {
        super("No quedan unidades suficientes de " + code);
    }
}
