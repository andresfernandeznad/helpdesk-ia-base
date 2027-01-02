package dev.miacademia.outages.util;

/** Phone numbers arrive as people type them. */
public final class Phones {

    private Phones() {
    }

    /** Leaves only what matters, so that two ways of writing a number can be compared. */
    public static String normalize(String phone) {
        return phone.replaceAll("[\\s.-]", "");
    }

    /** Last three digits, for the log. */
    public static String masked(String phone) {
        String digits = normalize(phone);
        return "***" + digits.substring(Math.max(0, digits.length() - 3));
    }
}
