package dev.miacademia.billing;

import dev.miacademia.billing.model.Client;
import dev.miacademia.billing.model.Discount;
import java.util.List;

/** Discounts agreed with each client, for all their sites. */
public class DiscountPolicy {

    private List discounts;

    public DiscountPolicy(List discounts) {
        this.discounts = discounts;
    }

    public int percentFor(Client client) {
        for (int i = 0; i < discounts.size(); i++) {
            Discount discount = (Discount) discounts.get(i);
            if (discount.getClientId() == client.getKey().getId()) {
                return discount.getPercent();
            }
        }
        return 0;
    }
}
