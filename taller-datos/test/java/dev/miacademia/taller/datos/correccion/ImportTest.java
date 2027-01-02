package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("Importa el catálogo dos veces")
class ImportTest {

    private static final String FILE = """
            codigo,descripcion,familia,precio_dia,unidades
            M010,Taladro renovado,Taladros,19.50,4
            N001,Compresor,Energía,22,3
            ,Sin código,Obra,10,1
            N002,,Obra,10,1
            N003,Soplador,,10,1
            N004,Coma en el precio,Obra,"12,50",1
            N005,Negativo,Obra,-8,1
            N006,Cero,Obra,0,1
            N007,Texto,Obra,gratis,1
            N008,No es un número,Obra,NaN,1
            N009,Unidades en letra,Obra,10,dos
            N010,Unidades negativas,Obra,10,-1
            N011,Sin unidades,Obra,10,
            N012,Primera versión,Obra,35.50,2
            N013,Agotada,Obra,10,0
            N012,Segunda versión,Obra,39,5
            N014,Buena,Obra,50,1
            N014,Mala,Obra,caro,1
            N015,Con decimales,Obra,8.05,1
            N016,Tres decimales,Obra,10.999,1
            N017,Media unidad,Obra,10,2.5
            """;
    private static final List<Integer> REJECTED = List.of(3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 18, 20, 21);

    private static TestDatabase db;
    private static List<Map<String, Object>> machines;
    private static List<Map<String, Object>> stock;

    @BeforeAll
    static void importTwice() {
        db = TestDatabase.inherited().migrateTo("latest");
        load();
        machines = machines();
        stock = stock();
        load();
    }

    private static void load() {
        db.update("truncate carga_maq restart identity");
        try (var connection = db.connect()) {
            connection.unwrap(org.postgresql.PGConnection.class).getCopyAPI().copyIn(
                    "copy carga_maq (codigo, descripcion, familia, precio_dia, unidades) from stdin (format csv, header)",
                    new java.io.StringReader(FILE));
        } catch (Exception e) {
            throw new AssertionError("El fichero no entra en carga_maq: " + e.getMessage(), e);
        }
        db.run(java.nio.file.Path.of("consultas/importar.sql"));
    }

    private static List<Map<String, Object>> machines() {
        return db.update("select cod, descr, fam, precio_dia::text as precio, ubi, extra ->> 'marca' as marca from maq where cod like 'N%' or cod = 'M010' order by cod");
    }

    private static List<Map<String, Object>> stock() {
        return db.update("select id_sede, cod_maq, uds from stock where cod_maq like 'N%' or cod_maq = 'M010' order by 2, 1");
    }

    @Test
    void goodRowsGetIn() {
        assertThat(machines).extracting(row -> row.get("cod")).as("Máquinas del catálogo").containsExactly("M010", "N001", "N012", "N013", "N014", "N015");
        assertThat(machines).filteredOn(row -> "N015".equals(row.get("cod"))).extracting(row -> row.get("precio")).containsExactly("8.05");
        assertThat(machines).filteredOn(row -> "N001".equals(row.get("cod"))).extracting(row -> row.get("ubi")).as("Las nuevas son de Polígono").containsExactly(3);
    }

    @Test
    void theLastGoodRowOfACodeWins() {
        assertThat(machines).filteredOn(row -> "N012".equals(row.get("cod"))).extracting(row -> row.get("descr")).containsExactly("Segunda versión");
        assertThat(machines).filteredOn(row -> "N014".equals(row.get("cod"))).extracting(row -> row.get("descr")).as("La última es mala").containsExactly("Buena");
    }

    @Test
    void aMachineThatAlreadyExistedIsUpdated() {
        assertThat(machines.getFirst()).as("M010: cambian la descripción, la familia y el precio; su sede y su marca, no")
                .containsEntry("descr", "Taladro renovado").containsEntry("fam", "Taladros").containsEntry("precio", "19.50").containsEntry("ubi", 1).containsEntry("marca", "Kestrel");
    }

    @Test
    void theUnitsAreThoseOfTheFile() {
        assertThat(stock).filteredOn(row -> row.get("id_sede").equals(3)).extracting(row -> row.get("cod_maq") + "=" + row.get("uds"))
                .as("Existencias en Polígono").containsExactly("M010=4", "N001=3", "N012=5", "N013=0", "N014=1", "N015=1");
        assertThat(stock).filteredOn(row -> !row.get("id_sede").equals(3)).as("M010 sigue teniendo unidades en Centro y Norte").hasSize(2);
    }

    @Test
    void badRowsAreKeptWithTheirReason() {
        var rejected = db.update("select linea, motivo from carga_rechazos order by linea");
        assertThat(rejected).extracting(row -> ((Number) row.get("linea")).intValue()).as("Líneas rechazadas, una vez cada una").containsExactlyElementsOf(REJECTED);
        assertThat(rejected).extracting(row -> row.get("motivo").toString().strip()).as("Motivos").doesNotContain("");
        assertThat(rejected.stream().map(row -> row.get("motivo")).distinct().count()).as("Motivos distintos").isGreaterThanOrEqualTo(5);
    }

    @Test
    void theSecondTimeChangesNothing() {
        assertThat(machines()).as("El catálogo, después de cargar el mismo fichero por segunda vez").isEqualTo(machines);
        assertThat(stock()).as("Las existencias, después de cargar el mismo fichero por segunda vez").isEqualTo(stock);
    }
}
