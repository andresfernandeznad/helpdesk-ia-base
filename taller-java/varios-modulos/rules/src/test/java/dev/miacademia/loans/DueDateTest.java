package dev.miacademia.loans;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DueDateTest {

    @Test
    void movesSundaysToMonday() {
        assertEquals(LocalDate.of(2026, 3, 16), DueDate.of(LocalDate.of(2026, 2, 28)));
    }
}
