package dev.miacademia.spares.order;

public class UnknownPartException extends RuntimeException {

    public UnknownPartException(String code) {
        super("No existe la pieza " + code);
    }
}
