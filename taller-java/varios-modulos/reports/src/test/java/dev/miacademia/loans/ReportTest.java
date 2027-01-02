package dev.miacademia.loans;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReportTest {

    @Test
    void showsTheDueDate() {
        assertEquals("Nada;2026-03-02;2026-03-17", Report.line("Nada", LocalDate.of(2026, 3, 2)));
    }
}
