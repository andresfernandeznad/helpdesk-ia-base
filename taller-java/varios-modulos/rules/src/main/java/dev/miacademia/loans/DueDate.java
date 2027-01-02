package dev.miacademia.loans;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** When a borrowed book is due back. */
public final class DueDate {

    public static final int DAYS = 15;

    private DueDate() {
    }

    /** Fifteen days later. The library is closed on Sundays, so those move to Monday. */
    public static LocalDate of(LocalDate loanedOn) {
        LocalDate day = loanedOn.plusDays(DAYS);
        return day.getDayOfWeek() == DayOfWeek.SUNDAY ? day.plusDays(1) : day;
    }
}
