package dev.miacademia.helpdesk.assignment.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.helpdesk.assignment.Assignment;
import dev.miacademia.helpdesk.assignment.Dispatcher;
import dev.miacademia.helpdesk.assignment.Ticket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@DisplayName("Muchas llamadas lentas a la vez")
@Timeout(value = 120, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class SlowRoutesTest extends Scenario {

    private static final Duration SLOW = Duration.ofMillis(100);

    @Test
    void theStormIsAssignedInSecondsAndInOrder() throws Exception {
        var routes = new FakeRoutes(SLOW, Map.of());
        var team = team(300, 300, 300, 300);
        try (var dispatcher = new Dispatcher(team, routes, 1_000, SECOND.multipliedBy(5))) {
            long start = System.nanoTime();
            List<Assignment> assigned = dispatcher.assignAll(tickets(1_000));
            long seconds = Duration.ofNanos(System.nanoTime() - start).toSeconds();

            assertThat(assigned.stream().map(Assignment::ticketId)).as("En el orden en que llegaron")
                    .containsExactlyElementsOf(tickets(1_000).stream().map(Ticket::id).toList());
            assertLoadMatches(dispatcher, team, assigned);
            // One after another, they would be 400 seconds
            assertThat(seconds).as("Segundos para 4.000 llamadas de 100 ms, con 1.000 a la vez").isLessThan(6);
        }
    }

    @Test
    void theServiceIsNeverAskedTooManyTimesAtOnce() throws Exception {
        var routes = new FakeRoutes(Duration.ofMillis(20), Map.of());
        try (var dispatcher = new Dispatcher(team(100, 100, 100), routes, 25, SECOND.multipliedBy(5))) {
            // Two storms from different threads: the limit belongs to the dispatcher, not to each call
            List<Callable<List<Assignment>>> storms = List.of(
                    () -> dispatcher.assignAll(tickets(100)),
                    () -> dispatcher.assignAll(IntStream.range(0, 100).mapToObj(i -> new Ticket("other-" + i, "Villar")).toList()));
            atOnce(storms);

            assertThat(routes.mostAtOnce.get()).as("Llamadas simultáneas, con un máximo de 25").isBetween(15, 25);
        }
    }

    @Test
    void waitingForATurnIsNotAnAnswerThatDoesNotArrive() throws Exception {
        // 200 tickets, 2 at a time, 10 ms each: the last ones wait much longer than the 300 ms of each call
        var routes = new FakeRoutes(Duration.ofMillis(10), Map.of("t1", 90, "t2", 5));
        try (var dispatcher = new Dispatcher(team(200, 200), routes, 2, Duration.ofMillis(300))) {
            var assigned = dispatcher.assignAll(tickets(100));

            assertThat(assigned.stream().map(Assignment::technicianId).distinct()).as("Todos al más cercano, t2").containsExactly("t2");
        }
    }

    @Test
    void theLoadCanBeSeenWhileTheServiceIsSlow() throws Exception {
        var routes = new FakeRoutes(SECOND, Map.of());
        try (var dispatcher = new Dispatcher(team(5), routes, 10, SECOND.multipliedBy(5))) {
            var pending = Thread.ofVirtual().start(() -> {
                try {
                    dispatcher.assign(new Ticket("slow", "Villar"));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            while (routes.running.get() == 0) Thread.sleep(1);

            long start = System.nanoTime();
            dispatcher.load();
            dispatcher.release("another");
            assertThat(Duration.ofNanos(System.nanoTime() - start).toMillis())
                    .as("Milisegundos de load() y release() mientras se calcula una ruta de un segundo").isLessThan(300);
            pending.join();
        }
    }
}
