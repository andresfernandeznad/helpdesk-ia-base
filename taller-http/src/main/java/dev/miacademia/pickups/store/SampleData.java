package dev.miacademia.pickups.store;

import dev.miacademia.pickups.model.Pickup;
import dev.miacademia.pickups.model.Status;
import java.time.Instant;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class SampleData implements ApplicationRunner {

    private final PickupStore store;

    SampleData(PickupStore store) {
        this.store = store;
    }

    @Override
    public void run(ApplicationArguments args) {
        add("FLOR-101", "floristeria", "Calle Sol 3, 28001 Madrid", 800, "2026-05-04T08:30:00Z", "Entregar en mano", Status.PENDIENTE);
        add("FLOR-102", "floristeria", "Calle Luna 9, 28004 Madrid", 1200, "2026-05-04T10:00:00Z", "Flores frescas", Status.RECOGIDA);
        add("FLOR-103", "floristeria", "Plaza Mayor 1, 28012 Madrid", 500, "2026-05-05T09:00:00Z", null, Status.PENDIENTE);
        add("LIBRO-7", "libreria", "Calle Norte 22, 28015 Madrid", 2100, "2026-05-04T16:00:00Z", "Segundo piso", Status.ASIGNADA);
        add("LIBRO-8#B", "libreria", "Calle Norte 22, 28015 Madrid", 900, "2026-05-04T16:00:00Z", "Segunda caja", Status.PENDIENTE);
    }

    private void add(String reference, String shop, String address, int grams, String collectAt, String notes, Status status) {
        Pickup pickup = new Pickup(reference, shop, address, grams, Instant.parse(collectAt), notes);
        pickup.setStatus(status);
        store.add(pickup);
    }
}
