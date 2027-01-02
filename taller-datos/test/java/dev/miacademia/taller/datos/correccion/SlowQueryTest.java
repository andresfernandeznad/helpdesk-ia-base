package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("Encuentra la consulta culpable")
class SlowQueryTest {

    private static TestDatabase db;

    @BeforeAll
    static void migrate() {
        db = TestDatabase.inherited().migrateTo("9");
        db.update("vacuum analyze alq");
    }

    @Test
    void theCulpritReadsOnlyAFewBlocks() {
        assertThat(blocks("select id, cod_maq, f_ini, f_fin, est, imp from alq where id_cli = 777 order by f_ini desc limit 10"))
                .as("Bloques que lee la consulta que más tiempo total consume").isLessThanOrEqualTo(25);
    }

    @Test
    void theOtherScreensAreStillFast() {
        assertThat(blocks("select count(*), sum(imp) from alq where cod_maq = 'M150' and f_ini >= '2024-03-01' and f_ini < '2024-04-01'"))
                .as("Bloques del alquiler de una máquina en un mes").isLessThanOrEqualTo(40);
        assertThat(blocks("select est, count(*) from alq where f_ini >= '2024-03-01' and f_ini < '2024-03-02' group by est"))
                .as("Bloques del parte de un día").isLessThanOrEqualTo(60);
        assertThat(blocks("select sum(imp) from pag where id_alq = 1234")).as("Bloques de los pagos de un alquiler").isLessThanOrEqualTo(10);
    }

    @Test
    void noIndexRepeatsTheWorkOfAnother() {
        // Same table and the columns of one are the first columns of the other. A unique index is never the one to remove.
        var redundant = db.update("""
                select a.indexrelid::regclass::text as sobra, b.indexrelid::regclass::text as lo_cubre
                from pg_index a join pg_index b on b.indrelid = a.indrelid and b.indexrelid <> a.indexrelid
                join pg_class t on t.oid = a.indrelid and t.relnamespace = 'public'::regnamespace
                where not a.indisunique and a.indpred is null and b.indpred is null and a.indexprs is null and b.indexprs is null
                  and (b.indkey::text || ' ') like (a.indkey::text || ' %')
                  and (a.indkey::text <> b.indkey::text or b.indisunique or a.indexrelid > b.indexrelid)
                """);
        assertThat(redundant.size()).as("Cuántos índices hacen un trabajo que ya hace otro").isZero();
    }

    @Test
    void uniqueRulesAreStillThere() {
        assertThatThrownBy(() -> db.update("insert into maq (cod, descr, fam, precio_dia, ubi) values ('M001', 'x', 'x', 1, 1)"))
                .as("Dos máquinas con el mismo código").hasMessageContaining("duplicate");
    }

    private static int blocks(String sql) {
        var plan = db.update("explain (analyze, buffers, format json) " + sql).getFirst().values().iterator().next().toString();
        int total = 0;
        for (var name : List.of("Shared Hit Blocks", "Shared Read Blocks")) {
            var found = java.util.regex.Pattern.compile("\"" + name + "\": (\\d+)").matcher(plan);
            if (found.find()) total += Integer.parseInt(found.group(1));
        }
        return total;
    }
}
