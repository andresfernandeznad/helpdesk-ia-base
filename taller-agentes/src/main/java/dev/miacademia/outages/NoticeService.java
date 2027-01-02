package dev.miacademia.outages;

import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Notice;
import dev.miacademia.outages.model.Outage;
import dev.miacademia.outages.util.Phones;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Who has to be told about an outage. */
public final class NoticeService {

    private final List<Customer> customers;
    private final OptOutList optOut;

    public NoticeService(List<Customer> customers, OptOutList optOut) {
        this.customers = customers;
        this.optOut = optOut;
    }

    /** One message per phone, although that phone has several lines in the zone. */
    public List<Notice> noticesFor(Outage outage) {
        List<Notice> notices = new ArrayList<>();
        Set<String> told = new HashSet<>();
        for (Customer customer : customers) {
            if (!customer.zone().equals(outage.zone()) || optOut.contains(customer.phone())) {
                continue;
            }
            if (told.add(Phones.normalize(customer.phone()))) {
                notices.add(new Notice(Phones.normalize(customer.phone()), NoticeText.of(outage)));
            }
        }
        return notices;
    }
}
