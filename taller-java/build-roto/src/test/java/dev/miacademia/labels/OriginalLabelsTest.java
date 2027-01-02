package dev.miacademia.labels;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class OriginalLabelsTest {

    @Test
    void escapesAndPads() {
        assertEquals("Vega &amp; Hijos....Centro", Labels.label("Vega & Hijos", "centro"));
    }
}
