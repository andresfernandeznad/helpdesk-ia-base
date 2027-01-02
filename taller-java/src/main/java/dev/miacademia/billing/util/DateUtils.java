package dev.miacademia.billing.util;

import dev.miacademia.billing.BillingException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

public class DateUtils {

    /** "2026-03-31T22:30:00Z": the mobile app always sends UTC. */
    public static Date parse(String text) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return format.parse(text);
        } catch (ParseException e) {
            throw new BillingException("Fecha incorrecta: " + text, e);
        }
    }

    public static boolean isInMonth(Date date, String month) {
        return new SimpleDateFormat("yyyy-MM").format(date).equals(month);
    }

    public static String day(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }
}
