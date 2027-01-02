package dev.miacademia.loans;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class OriginalNoticeTest {

    @Test
    void saysWhenToReturnTheBook() {
        assertEquals("Devuelve «Nada» antes del 2026-03-17", Notice.text("Nada", LocalDate.of(2026, 3, 2)));
        assertEquals("Devuelve «Nada» antes del 2026-03-16", Notice.text("Nada", LocalDate.of(2026, 2, 28)));
    }
}
