package dev.miacademia.billing;

public class BillingException extends RuntimeException {

    public BillingException(String message, Throwable cause) {
        super(message, cause);
    }

    public BillingException(String message) {
        super(message);
    }
}
