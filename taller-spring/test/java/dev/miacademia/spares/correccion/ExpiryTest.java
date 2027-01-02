package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("Los pedidos que nadie confirma")
class ExpiryTest {

    private static Api api;

    @BeforeAll
    static void start() {
        api = Api.start();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    @Test
    void onlyOldPendingOrders() {
        long part = Api.part("E-1", 50);
        long old = Api.order("Viejo", 31, part);
        long recent = Api.order("Reciente", 29, part);
        long confirmed = Api.order("Confirmado", 60, part);
        Api.sql("update orders set status = 'CONFIRMED' where id = ?", confirmed);

        assertThat(run(api)).as("Pedidos que dice haber caducado").isEqualTo(1);
        assertThat(run(api)).as("La segunda vez ya no queda ninguno").isZero();

        assertThat(status(old)).as("Un pendiente de hace 31 días").isEqualTo("EXPIRED");
        assertThat(status(recent)).as("Un pendiente de hace 29 días").isEqualTo("PENDING");
        assertThat(status(confirmed)).as("Un confirmado de hace 60 días").isEqualTo("CONFIRMED");
        assertThat(Api.sql("select order_id, kind from messages")).as("Mensajes para los clientes").containsExactly(Map.of("order_id", old, "kind", "EXPIRED"));
    }

    @Test
    void twoCopiesAtTheSameTime() throws Exception {
        long part = Api.part("E-2", 50);
        Api.sql("insert into orders (customer, status, created_at) select 'Muchos', 'PENDING', now() - interval '40 days' from generate_series(1, 3000)");
        try (var second = Api.another(); var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var start = new java.util.concurrent.CyclicBarrier(2);
            var runs = Stream.of(api, second).map(copy -> pool.submit(() -> {
                start.await();
                try {
                    return run(copy);
                } catch (RuntimeException e) {
                    // One of the two may give up; the work has to be done anyway
                    return 0;
                }
            })).toList();
            int total = 0;
            for (var one : runs) total += one.get();

            // If one of them gave up in the middle, the next night finishes
            total += run(api);
            assertThat(Api.value("select count(*) from orders where customer = 'Muchos' and status = 'EXPIRED'")).as("Pedidos caducados").isEqualTo(3000L);
            assertThat(Api.sql("select order_id from messages m join orders o on o.id = m.order_id where customer = 'Muchos' group by order_id having count(*) > 1"))
                    .as("Clientes que reciben dos veces el mensaje, con dos copias a la vez").isEmpty();
            assertThat(Api.value("select count(*) from messages m join orders o on o.id = m.order_id where customer = 'Muchos'")).as("Mensajes").isEqualTo(3000L);
            assertThat(total).as("La suma de lo que dice cada copia").isEqualTo(3000);
        }
    }

    @Test
    void everyNight() {
        var tasks = api.context().getBeansOfType(org.springframework.scheduling.config.ScheduledTaskHolder.class).values().stream()
                .flatMap(holder -> holder.getScheduledTasks().stream()).map(task -> task.getTask()).toList();
        assertThat(tasks).as("Tareas con una hora fija (cron)").hasAtLeastOneElementOfType(org.springframework.scheduling.config.CronTask.class);
        var next = tasks.stream().filter(org.springframework.scheduling.config.CronTask.class::isInstance).findFirst().orElseThrow();
        var trigger = ((org.springframework.scheduling.config.CronTask) next).getTrigger();
        for (var day : List.of("2026-01-15T12:00:00Z", "2026-07-15T12:00:00Z")) {
            var at = trigger.nextExecution(new org.springframework.scheduling.support.SimpleTriggerContext(java.time.Clock.fixed(java.time.Instant.parse(day), java.time.ZoneOffset.UTC)));
            assertThat(at.atZone(java.time.ZoneId.of("Europe/Madrid")).toLocalTime()).as("La hora en Madrid, también en verano").isEqualTo(java.time.LocalTime.of(3, 0));
        }
    }

    private static int run(Api copy) {
        return copy.context().getBean(dev.miacademia.spares.job.ExpireOrders.class).run();
    }

    private static Object status(long id) {
        return Api.value("select status from orders where id = ?", id);
    }
}
