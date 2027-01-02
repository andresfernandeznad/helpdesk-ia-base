package dev.miacademia.helpdesk.assignment.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.helpdesk.assignment.Assignment;
import dev.miacademia.helpdesk.assignment.Dispatcher;
import dev.miacademia.helpdesk.assignment.Ticket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@DisplayName("Cuando la ruta no llega")
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class BrokenRoutesTest extends Scenario {

    private static final Duration SHORT = Duration.ofMillis(300);

    @Test
    void whoHasNoKnownRouteGoesLast() throws Exception {
        var routes = new FakeRoutes(NO_DELAY, Map.of("t2", 90));
        routes.down.add("t1");
        try (var dispatcher = new Dispatcher(team(1, 1), routes, 10, SHORT)) {
            assertThat(dispatcher.assign(new Ticket("a", "Villar"))).contains(new Assignment("a", "t2"));
            assertThat(dispatcher.assign(new Ticket("b", "Villar"))).as("Solo queda t1: el aviso no se pierde").contains(new Assignment("b", "t1"));
        }
    }

    @Test
    void aCallThatNeverEndsIsAbandonedAndStopped() throws Exception {
        var routes = new FakeRoutes(NO_DELAY, Map.of());
        routes.stuck.add("t1");
        try (var dispatcher = new Dispatcher(team(1, 1), routes, 10, SHORT)) {
            long start = System.nanoTime();
            var assignment = dispatcher.assign(new Ticket("a", "Villar"));

            assertThat(assignment).contains(new Assignment("a", "t2"));
            assertThat(Duration.ofNanos(System.nanoTime() - start).toMillis()).as("Milisegundos, con un límite de 300").isLessThan(1_200);
            waitUntilNothingRuns(routes);
        }
    }

    @Test
    void callsThatNeverEndDoNotUseUpTheTurns() throws Exception {
        var routes = new FakeRoutes(NO_DELAY, Map.of());
        routes.stuck.add("t1");
        routes.down.add("t2");
        try (var dispatcher = new Dispatcher(team(50, 50, 50), routes, 3, Duration.ofMillis(50))) {
            assertThat(dispatcher.assignAll(tickets(20))).as("Con 3 turnos y muchas llamadas fallidas").hasSize(20);
            assertThat(dispatcher.load()).isEqualTo(Map.of("t1", 0, "t2", 0, "t3", 20));
        }
    }

    @Test
    void whoStopsWaitingLeavesNothingHalfDone() throws Exception {
        var routes = new FakeRoutes(NO_DELAY, Map.of());
        routes.stuck.add("t1");
        try (var dispatcher = new Dispatcher(team(1), routes, 10, Duration.ofMinutes(5))) {
            var end = new AtomicReference<Object>();
            var caller = Thread.ofPlatform().start(() -> {
                try {
                    end.set(dispatcher.assign(new Ticket("a", "Villar")));
                } catch (Throwable e) {
                    end.set(e);
                }
            });
            while (routes.running.get() == 0) Thread.sleep(1);
            caller.interrupt();
            caller.join(Duration.ofSeconds(5));

            assertThat(caller.isAlive()).as("Sigue esperando cinco segundos después de interrumpirla").isFalse();
            assertThat(end.get()).isInstanceOf(InterruptedException.class);
            waitUntilNothingRuns(routes);
            assertThat(dispatcher.load()).as("No se ha asignado nada").isEqualTo(Map.of("t1", 0));
        }
    }

    @Test
    void whoStopsWaitingForATurnDoesNotRaiseTheLimit() throws Exception {
        var routes = new FakeRoutes(Duration.ofMillis(200), Map.of());
        try (var dispatcher = new Dispatcher(team(500), routes, 2, Duration.ofSeconds(5))) {
            var callers = new ArrayList<Thread>();
            for (int i = 0; i < 30; i++) {
                var ticket = new Ticket("waiting-" + i, "Villar");
                callers.add(Thread.ofVirtual().start(() -> {
                    try {
                        dispatcher.assign(ticket);
                    } catch (InterruptedException e) {
                        // What the test asks for
                    }
                }));
            }
            while (routes.running.get() < 2) Thread.sleep(1);
            Thread.sleep(50);
            for (var caller : callers) caller.interrupt();
            for (var caller : callers) caller.join();
            waitUntilNothingRuns(routes);

            routes.mostAtOnce.set(0);
            dispatcher.assignAll(tickets(20));
            assertThat(routes.mostAtOnce.get()).as("Llamadas a la vez, con un límite de 2, después de interrumpir a quien esperaba turno").isEqualTo(2);
        }
    }

    @Test
    void whoStopsWaitingForManyStopsThemAll() throws Exception {
        var routes = new FakeRoutes(NO_DELAY, Map.of());
        routes.stuck.add("t1");
        try (var dispatcher = new Dispatcher(team(5), routes, 10, Duration.ofMinutes(5))) {
            var end = new AtomicReference<Object>();
            var caller = Thread.ofPlatform().daemon().start(() -> {
                try {
                    end.set(dispatcher.assignAll(tickets(3)));
                } catch (Throwable e) {
                    end.set(e);
                }
            });
            while (routes.running.get() < 3) Thread.sleep(1);
            caller.interrupt();

            assertThat(caller.join(Duration.ofSeconds(5))).as("assignAll deja de esperar").isTrue();
            assertThat(end.get()).isInstanceOf(InterruptedException.class);
            waitUntilNothingRuns(routes);
        }
    }

    @Test
    void closingStopsTheCallsThatAreRunning() throws Exception {
        var routes = new FakeRoutes(NO_DELAY, Map.of());
        routes.stuck.addAll(Set.of("t1", "t2", "t3"));
        // One turn for three calls: one is running and two are in line
        var dispatcher = new Dispatcher(team(1, 1, 1), routes, 1, Duration.ofMinutes(5));
        var caller = Thread.ofPlatform().daemon().start(() -> {
            try {
                dispatcher.assign(new Ticket("a", "Villar"));
            } catch (Exception e) {
                // Any end is fine: the application is shutting down
            }
        });
        while (routes.running.get() == 0) Thread.sleep(1);
        Thread.sleep(50);

        var closer = Thread.ofPlatform().daemon().start(dispatcher::close);
        assertThat(closer.join(Duration.ofSeconds(5))).as("close() termina").isTrue();
        waitUntilNothingRuns(routes);
        assertThat(caller.join(Duration.ofSeconds(5))).as("Quien esperaba la asignación deja de esperar").isTrue();
    }

    private static void waitUntilNothingRuns(FakeRoutes routes) throws InterruptedException {
        long limit = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        while (routes.running.get() > 0 && System.nanoTime() < limit) Thread.sleep(5);
        assertThat(routes.running.get()).as("Llamadas que siguen en marcha y que nadie espera ya").isZero();
    }
}
