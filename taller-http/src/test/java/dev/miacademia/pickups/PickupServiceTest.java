package dev.miacademia.pickups;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.miacademia.pickups.store.PickupStore;
import dev.miacademia.pickups.web.NewPickup;
import dev.miacademia.pickups.web.PickupChange;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class PickupServiceTest {

    private final PickupService service = new PickupService(new PickupStore());

    private static NewPickup pickup(String reference) {
        return new NewPickup(reference, "floristeria", "Calle Sol 3, 28001 Madrid", 800,
                OffsetDateTime.parse("2026-05-04T10:30:00+02:00"), "Entregar en mano");
    }

    @Test
    void registersAndFinds() {
        service.register(pickup("A-1"));

        assertThat(service.find("A-1").status()).isEqualTo("PENDIENTE");
        assertThat(service.list("floristeria", null)).hasSize(1);
    }

    @Test
    void rejectsTheSameReferenceTwice() {
        service.register(pickup("A-1"));

        assertThatThrownBy(() -> service.register(pickup("A-1"))).isInstanceOf(PickupService.Duplicated.class);
    }

    @Test
    void changesOnlyWhatArrives() {
        service.register(pickup("A-1"));

        service.change("A-1", new PickupChange("Calle Luna 9, 28004 Madrid", null, null));

        assertThat(service.find("A-1").address()).isEqualTo("Calle Luna 9, 28004 Madrid");
        assertThat(service.find("A-1").notes()).isEqualTo("Entregar en mano");
    }

    @Test
    void cancels() {
        service.register(pickup("A-1"));

        service.cancel("A-1");

        assertThat(service.find("A-1").status()).isEqualTo("ANULADA");
    }
}
