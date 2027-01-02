package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("Traspasos sin interbloqueos")
class TransferTest {

    private TestDatabase db;

    @BeforeEach
    void migrate() {
        db = TestDatabase.inherited().migrateTo("9");
    }

    @Test
    void twoTransfersInOppositeDirections() throws Exception {
        for (int held : List.of(1, 2)) {
            try (var counter = db.connect(); var statement = counter.createStatement();
                    var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                counter.setAutoCommit(false);
                statement.execute("select from stock where cod_maq = 'M001' and id_sede = " + held + " for update");
                var there = pool.submit(() -> db.update("select traspasar('M001', 1, 2, 1)"));
                Thread.sleep(400);
                var back = pool.submit(() -> db.update("select traspasar('M001', 2, 1, 1)"));
                Thread.sleep(400);
                counter.rollback();
                for (var transfer : List.of(there, back)) {
                    assertThat(catchThrowable(() -> transfer.get(20, java.util.concurrent.TimeUnit.SECONDS)))
                            .as("Un traspaso de Centro a Norte y otro de Norte a Centro, a la vez").isNull();
                }
            }
        }
    }

    @Test
    void movesTheSameUnitsAsBefore() {
        var before = units();
        db.update("select traspasar('M001', 1, 2, 2)");
        assertThat(units()).as("Unidades en Centro y en Norte").isEqualTo(List.of(before.get(0) - 2, before.get(1) + 2));
        db.update("select traspasar('M001', 2, 1, 1)");
        assertThat(units()).as("Unidades en Centro y en Norte").isEqualTo(List.of(before.get(0) - 1, before.get(1) + 1));
    }

    @Test
    void aBranchThatHadNone() {
        db.update("select traspasar('M001', 1, 3, 2)");
        assertThat(db.update("select uds from stock where cod_maq = 'M001' and id_sede = 3")).as("Traspasar a una sede que no tenía esa máquina").containsExactly(Map.of("uds", 2));
    }

    @Test
    void notEnoughUnits() {
        var before = units();
        assertThatThrownBy(() -> db.update("select traspasar('M001', 1, 2, 5000)")).as("Traspasar más unidades de las que hay tiene que fallar con el mismo mensaje").hasMessageContaining("No hay 5000 unidades de M001 en la sede 1");
        assertThatThrownBy(() -> db.update("select traspasar('M001', 3, 1, 1)")).as("Traspasar desde una sede que no tiene esa máquina tiene que fallar con el mismo mensaje").hasMessageContaining("No hay 1 unidades de M001 en la sede 3");
        assertThat(units()).as("Unidades en Centro y en Norte").isEqualTo(before);
    }

    private List<Integer> units() {
        return db.update("select uds from stock where cod_maq = 'M001' and id_sede in (1, 2) order by id_sede").stream()
                .map(row -> (Integer) row.get("uds")).toList();
    }
}
