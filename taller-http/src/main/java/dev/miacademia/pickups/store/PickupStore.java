package dev.miacademia.pickups.store;

import dev.miacademia.pickups.model.Pickup;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Keeps the pickups in memory: they are lost when the application stops. */
@Component
public class PickupStore {

    private final Map<String, Pickup> pickups = new ConcurrentHashMap<>();

    public Optional<Pickup> find(String reference) {
        return Optional.ofNullable(pickups.get(reference));
    }

    /** False when the reference was already taken. */
    public boolean add(Pickup pickup) {
        return pickups.putIfAbsent(pickup.getReference(), pickup) == null;
    }

    public Collection<Pickup> all() {
        return List.copyOf(pickups.values());
    }
}
