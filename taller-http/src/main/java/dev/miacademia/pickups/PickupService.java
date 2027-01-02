package dev.miacademia.pickups;

import dev.miacademia.pickups.model.Pickup;
import dev.miacademia.pickups.model.Status;
import dev.miacademia.pickups.store.PickupStore;
import dev.miacademia.pickups.web.NewPickup;
import dev.miacademia.pickups.web.PickupChange;
import dev.miacademia.pickups.web.PickupView;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PickupService {

    private static final Logger log = LoggerFactory.getLogger(PickupService.class);

    private final PickupStore store;

    public PickupService(PickupStore store) {
        this.store = store;
    }

    public PickupView register(NewPickup data) {
        Pickup pickup = new Pickup(data.reference(), data.shop(), data.address(), data.grams(),
                data.collectAt().toInstant(), data.notes());
        if (!store.add(pickup)) {
            throw new Duplicated(data.reference());
        }
        log.info("Pickup registered: {}", data.reference());
        return view(pickup);
    }

    public PickupView find(String reference) {
        return view(get(reference));
    }

    public List<PickupView> list(String shop, LocalDate day) {
        List<PickupView> result = new ArrayList<>();
        for (Pickup pickup : store.all()) {
            if (!pickup.getShop().equals(shop)) {
                continue;
            }
            PickupView view = view(pickup);
            if (day == null || day.equals(view.day())) {
                // the panel has a narrow column
                String notes = pickup.getNotes().length() > 40 ? pickup.getNotes().substring(0, 40) : pickup.getNotes();
                result.add(new PickupView(view.reference(), view.shop(), view.address(), view.grams(), view.collectAt(),
                        view.day(), notes, view.status()));
            }
        }
        result.sort(Comparator.comparing(PickupView::collectAt).thenComparing(PickupView::reference));
        return result;
    }

    public Object change(String reference, PickupChange change) {
        Pickup pickup = get(reference);
        if (pickup.getStatus() == Status.RECOGIDA || pickup.getStatus() == Status.ANULADA) {
            return Map.of("error", "La recogida ya no se puede cambiar");
        }
        if (change.address() != null) {
            pickup.setAddress(change.address());
        }
        if (change.collectAt() != null) {
            pickup.setCollectAt(change.collectAt().toInstant());
        }
        if (change.notes() != null) {
            pickup.setNotes(change.notes());
        }
        return view(pickup);
    }

    public Object cancel(String reference) {
        Pickup pickup = get(reference);
        if (pickup.getStatus() == Status.RECOGIDA) {
            return Map.of("error", "El mensajero ya la ha recogido");
        }
        pickup.setStatus(Status.ANULADA);
        return view(pickup);
    }

    private Pickup get(String reference) {
        return store.find(reference).orElseThrow(() -> new NotFound(reference));
    }

    private static PickupView view(Pickup pickup) {
        LocalDate day = pickup.getCollectAt().atZone(ZoneOffset.UTC).toLocalDate();
        return new PickupView(pickup.getReference(), pickup.getShop(), pickup.getAddress(), pickup.getGrams(),
                pickup.getCollectAt(), day, pickup.getNotes(), pickup.getStatus().name());
    }

    public static class NotFound extends RuntimeException {
        NotFound(String reference) {
            super("No hay ninguna recogida con la referencia " + reference);
        }
    }

    public static class Duplicated extends RuntimeException {
        Duplicated(String reference) {
            super("Ya hay una recogida con la referencia " + reference);
        }
    }
}
