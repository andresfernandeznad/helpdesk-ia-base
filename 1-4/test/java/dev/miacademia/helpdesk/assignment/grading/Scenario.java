package dev.miacademia.helpdesk.assignment.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.helpdesk.assignment.Assignment;
import dev.miacademia.helpdesk.assignment.Dispatcher;
import dev.miacademia.helpdesk.assignment.Technician;
import dev.miacademia.helpdesk.assignment.Ticket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

/** What the tests share. */
abstract class Scenario {

    static final Duration NO_DELAY = Duration.ZERO;
    static final Duration SECOND = Duration.ofSeconds(1);

    static List<Technician> team(int... capacities) {
        return IntStream.range(0, capacities.length).mapToObj(i -> new Technician("t" + (i + 1), capacities[i])).toList();
    }

    static Dispatcher dispatcher(List<Technician> team, FakeRoutes routes) {
        return new Dispatcher(team, routes, 1_000, Duration.ofSeconds(5));
    }

    static List<Ticket> tickets(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Ticket("ticket-" + i, "Villanueva")).toList();
    }

    /** Runs all the tasks, released at the same instant, and waits for them. */
    static <T> List<T> atOnce(List<Callable<T>> tasks) throws Exception {
        var start = new CyclicBarrier(tasks.size());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = new ArrayList<>();
            for (var task : tasks) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            List<T> results = new ArrayList<>();
            for (var future : futures) results.add(future.get());
            return results;
        }
    }

    /** The load that the dispatcher reports is the one that results from its own answers. */
    static void assertLoadMatches(Dispatcher dispatcher, List<Technician> team, List<Assignment> assignments) {
        Map<String, Integer> load = dispatcher.load();
        assertThat(load).as("Carga de cada técnico, también de quien no tiene nada").containsOnlyKeys(team.stream().map(Technician::id).toList());
        for (var technician : team) {
            long given = assignments.stream().filter(assignment -> assignment.technicianId().equals(technician.id())).count();
            assertThat(given).as("Avisos de %s, que admite %d", technician.id(), technician.capacity()).isLessThanOrEqualTo(technician.capacity());
            assertThat((long) load.get(technician.id())).as("load() de %s", technician.id()).isEqualTo(given);
        }
    }
}
