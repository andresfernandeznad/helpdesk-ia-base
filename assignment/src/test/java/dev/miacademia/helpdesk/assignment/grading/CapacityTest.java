package dev.miacademia.helpdesk.assignment.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.helpdesk.assignment.Assignment;
import dev.miacademia.helpdesk.assignment.Technician;
import dev.miacademia.helpdesk.assignment.Ticket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@DisplayName("Nadie por encima de su capacidad")
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class CapacityTest extends Scenario {

    private static final Map<String, Integer> DISTANCES = Map.of("t1", 40, "t2", 10, "t3", 25);

    @Test
    void theNearestWithRoomGetsIt() throws Exception {
        try (var dispatcher = dispatcher(team(5, 1, 5), new FakeRoutes(NO_DELAY, DISTANCES))) {
            assertThat(dispatcher.assign(new Ticket("a", "Villar"))).contains(new Assignment("a", "t2"));
            assertThat(dispatcher.assign(new Ticket("b", "Villar"))).as("t2 ya está al completo").contains(new Assignment("b", "t3"));
        }
    }

    @Test
    void aTieGoesToTheFirstId() throws Exception {
        var team = List.of(new Technician("t2", 1), new Technician("t1", 1));
        try (var dispatcher = dispatcher(team, new FakeRoutes(NO_DELAY, Map.of()))) {
            assertThat(dispatcher.assign(new Ticket("a", "Villar"))).as("Empatan, y t2 va antes en la lista").contains(new Assignment("a", "t1"));
        }
    }

    @Test
    void withoutRoomNobodyGetsItAndLaterItCanBeTriedAgain() throws Exception {
        try (var dispatcher = dispatcher(team(1), new FakeRoutes(NO_DELAY, Map.of()))) {
            dispatcher.assign(new Ticket("a", "Villar"));
            assertThat(dispatcher.assign(new Ticket("b", "Villar"))).isEmpty();

            dispatcher.release("a");
            assertThat(dispatcher.assign(new Ticket("b", "Villar"))).contains(new Assignment("b", "t1"));
        }
    }

    @Test
    void releasingTwiceMakesRoomOnce() throws Exception {
        try (var dispatcher = dispatcher(team(2), new FakeRoutes(NO_DELAY, Map.of()))) {
            dispatcher.assign(new Ticket("a", "Villar"));
            dispatcher.assign(new Ticket("b", "Villar"));
            dispatcher.release("a");
            dispatcher.release("a");
            dispatcher.release("unknown");

            assertThat(dispatcher.load()).isEqualTo(Map.of("t1", 1));
        }
    }

    @Test
    void manyAtOnceFillTheTeamExactly() throws Exception {
        // A wrong check-then-act only fails now and then: many rounds make it show up.
        for (int round = 0; round < 100; round++) {
            var team = team(5, 5, 5, 5);
            try (var dispatcher = dispatcher(team, new FakeRoutes(NO_DELAY, DISTANCES))) {
                var results = atOnce(tickets(60).stream().<Callable<Optional<Assignment>>>map(ticket -> () -> dispatcher.assign(ticket)).toList());
                var assigned = results.stream().flatMap(Optional::stream).toList();

                assertThat(assigned).as("60 avisos a la vez para 20 huecos").hasSize(20);
                assertLoadMatches(dispatcher, team, assigned);
            }
        }
    }

    @Test
    void theSameTicketAtOnceTakesOnePlace() throws Exception {
        for (int round = 0; round < 100; round++) {
            var team = team(50, 50);
            try (var dispatcher = dispatcher(team, new FakeRoutes(NO_DELAY, Map.of()))) {
                Callable<Optional<Assignment>> attempt = () -> dispatcher.assign(new Ticket("same", "Villar"));
                var results = atOnce(Collections.nCopies(40, attempt));

                assertThat(results.stream().distinct()).as("Las 40 respuestas para el mismo aviso").hasSize(1);
                assertThat(dispatcher.load().values().stream().mapToInt(Integer::intValue).sum()).as("Huecos ocupados").isEqualTo(1);
            }
        }
    }

    /** Taking a place first and giving it back later lies to whoever asks in between. */
    @Test
    void aRepeatedTicketNeverTakesThePlaceOfAnother() throws Exception {
        for (int round = 0; round < 300; round++) {
            try (var dispatcher = dispatcher(team(10), new FakeRoutes(NO_DELAY, Map.of()))) {
                var attempts = new ArrayList<Callable<Optional<Assignment>>>();
                for (int copy = 0; copy < 10; copy++) for (var ticket : tickets(10)) attempts.add(() -> dispatcher.assign(ticket));

                assertThat(atOnce(attempts)).as("Diez huecos para diez avisos, cada uno repetido diez veces").allMatch(Optional::isPresent);
            }
        }
    }

    @Test
    void assigningAndReleasingAtOnceLosesNoPlace() throws Exception {
        var team = team(3, 3);
        try (var dispatcher = dispatcher(team, new FakeRoutes(NO_DELAY, Map.of()))) {
            atOnce(tickets(400).stream().<Callable<Void>>map(ticket -> () -> {
                var assignment = dispatcher.assign(ticket);
                if (assignment.isPresent()) dispatcher.release(ticket.id());
                return null;
            }).toList());

            assertThat(dispatcher.load()).as("Todo terminado").isEqualTo(Map.of("t1", 0, "t2", 0));
            assertThat(dispatcher.assignAll(tickets(10))).as("Siguen cabiendo seis").hasSize(6);
        }
    }

    @Test
    void theLoadIsAPhotographNotAWindow() throws Exception {
        try (var dispatcher = dispatcher(team(2), new FakeRoutes(NO_DELAY, Map.of()))) {
            Map<String, Integer> before = dispatcher.load();
            dispatcher.assign(new Ticket("a", "Villar"));

            assertThat(before).as("Lo que load() devolvió antes no cambia después").isEqualTo(Map.of("t1", 0));
        }
    }
}
