package dev.miacademia.outages.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.outages.NoticeService;
import dev.miacademia.outages.OptOutList;
import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Notice;
import dev.miacademia.outages.model.Plan;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OneMessagePerPersonTest {

    private static List<String> told(List<String> optOut, String... phones) {
        List<Customer> customers = Stream.of(phones).map(p -> Scenario.customer("C-1", p, Plan.FIBRA, "2020-01-01")).toList();
        return new NoticeService(customers, new OptOutList(optOut))
                .noticesFor(Scenario.fault("2026-04-03T10:00", "2026-04-03T14:30")).stream().map(Notice::phone).toList();
    }

    @ParameterizedTest
    @CsvSource({ "600 100 202, +34 600 100 202", "+34600100202, 600100202", "0034 600 100 202, 600-100-202", "+34 600 100 202, 0034600100202" })
    void sendsOnlyOneMessage(String first, String second) {
        assertThat(told(List.of(), first, second)).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({ "600 100 207, 0034 600 100 207", "+34 600 100 207, 600100207" })
    void respectsWhoAskedNotToBeTold(String optOut, String phone) {
        assertThat(told(List.of(optOut), phone)).isEmpty();
    }

    @Test
    void keepsForeignPhonesApart() {
        assertThat(told(List.of(), "+33 600 100 202", "600 100 202")).hasSize(2);
        assertThat(told(List.of("600 100 202"), "+33 600 100 202")).hasSize(1);
    }
}
