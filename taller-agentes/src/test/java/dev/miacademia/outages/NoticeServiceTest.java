package dev.miacademia.outages;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Notice;
import dev.miacademia.outages.model.Outage;
import dev.miacademia.outages.model.Plan;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoticeServiceTest {

    private final Outage outage = new Outage("A-1", "Ribera", LocalDateTime.parse("2026-04-03T10:00"),
            LocalDateTime.parse("2026-04-03T14:30"), Outage.Kind.AVERIA);

    @Test
    void tellsOnlyTheZone() {
        var service = new NoticeService(List.of(customer("600100201", "Ribera"), customer("600100202", "Centro")),
                new OptOutList(List.of()));

        assertThat(service.noticesFor(outage)).extracting(Notice::phone).containsExactly("600100201");
    }

    @Test
    void sendsOneMessagePerPhone() {
        var service = new NoticeService(List.of(customer("600 100 201", "Ribera"), customer("600-100-201", "Ribera")),
                new OptOutList(List.of()));

        assertThat(service.noticesFor(outage)).hasSize(1);
    }

    @Test
    void skipsWhoAskedNotToBeTold() {
        var service = new NoticeService(List.of(customer("600 100 201", "Ribera")), new OptOutList(List.of("600100201")));

        assertThat(service.noticesFor(outage)).isEmpty();
    }

    private static Customer customer(String phone, String zone) {
        return new Customer("C-1", "Ana", phone, zone, Plan.FIBRA, LocalDate.of(2020, 1, 1));
    }
}
