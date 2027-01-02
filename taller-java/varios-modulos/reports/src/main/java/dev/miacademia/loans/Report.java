package dev.miacademia.loans;

import java.time.LocalDate;

/** One line of the daily report. */
public final class Report {

    private Report() {
    }

    public static String line(String book, LocalDate loanedOn) {
        return book + ";" + loanedOn + ";" + DueDate.of(loanedOn);
    }
}
