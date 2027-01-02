package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("El informe del año")
class YearReportTest {

    private static List<Map<String, Object>> rows;

    @BeforeAll
    static void aYearWithFewRentals() {
        var db = TestDatabase.inherited().migrateTo("latest");
        // M001 has a date; M007 does not have the key; M011 has the key with a null
        db.update("""
                insert into alq (id_cli, cod_maq, f_ini, est, imp) values
                (1, 'M001', '2026-12-31 23:30+01', 'C', 1000),
                (1, 'M001', '2026-12-31 23:30Z', 'C', 5000),
                (1, 'M001', '2025-12-31 23:30Z', 'C', 10),
                (1, 'M007', '2026-01-31 22:59Z', 'A', 20.50),
                (1, 'M011', '2026-01-31 23:00Z', 'C', 30),
                (1, 'M001', '2026-02-10 10:00Z', 'X', 700),
                (1, 'M011', '2026-07-31 21:59Z', 'C', 40),
                (1, 'M007', '2026-07-31 22:00Z', 'C', 50)
                """);
        rows = db.query("informe-anual", 2026);
    }

    @Test
    void oneRowPerMonthInOrder() {
        assertThat(rows.getFirst()).as("Columnas de informe-anual.sql").containsOnlyKeys("mes", "alquileres", "importe", "acumulado", "sin_revision");
        assertThat(column("mes")).containsExactly("2026-01", "2026-02", "2026-03", "2026-04", "2026-05", "2026-06",
                "2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12");
    }

    @Test
    void monthsOfMadridWithoutCancelledRentals() {
        assertThat(column("alquileres")).as("Alquileres de cada mes").containsExactly("2", "1", "0", "0", "0", "0", "1", "1", "0", "0", "0", "1");
    }

    @Test
    void amounts() {
        assertThat(numbers("importe")).as("Importe de cada mes").containsExactly(30.5, 30.0, 0.0, 0.0, 0.0, 0.0, 40.0, 50.0, 0.0, 0.0, 0.0, 1000.0);
        assertThat(numbers("acumulado")).as("Importe desde enero").containsExactly(30.5, 60.5, 60.5, 60.5, 60.5, 60.5, 100.5, 150.5, 150.5, 150.5, 150.5, 1150.5);
    }

    @Test
    void machinesWithoutARevisionDate() {
        assertThat(column("sin_revision")).as("Alquileres de máquinas sin fecha de revisión").containsExactly("1", "1", "0", "0", "0", "0", "1", "1", "0", "0", "0", "0");
    }

    private static List<String> column(String name) {
        return rows.stream().map(row -> String.valueOf(row.get(name)).strip()).toList();
    }

    private static List<Double> numbers(String name) {
        return rows.stream().map(row -> row.get(name) instanceof Number number ? number.doubleValue() : null).toList();
    }
}
