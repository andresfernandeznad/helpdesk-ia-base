package dev.miacademia.outages.util;

/** Cents to text, as the accounting program reads them. */
public final class Money {

    private Money() {
    }

    public static String format(long cents) {
        return "%d,%02d".formatted(cents / 100, cents % 100);
    }
}
