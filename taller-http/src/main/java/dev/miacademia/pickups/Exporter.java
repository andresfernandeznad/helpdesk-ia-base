package dev.miacademia.pickups;

import dev.miacademia.pickups.model.Pickup;
import dev.miacademia.pickups.store.PickupStore;
import java.time.Duration;
import java.util.Comparator;
import org.springframework.stereotype.Component;

/** All the pickups of a shop as CSV. It is slow on purpose: with real data it takes minutes. */
@Component
public class Exporter {

    private final PickupStore store;

    public Exporter(PickupStore store) {
        this.store = store;
    }

    public String csv(String shop) throws InterruptedException {
        Thread.sleep(Duration.ofSeconds(2));
        StringBuilder csv = new StringBuilder("referencia;direccion;estado\n");
        store.all().stream().filter(pickup -> pickup.getShop().equals(shop))
                .sorted(Comparator.comparing(Pickup::getReference))
                .forEach(pickup -> csv.append("%s;%s;%s%n".formatted(pickup.getReference(), pickup.getAddress(), pickup.getStatus())));
        return csv.toString();
    }
}
