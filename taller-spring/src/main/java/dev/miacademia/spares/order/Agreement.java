package dev.miacademia.spares.order;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The discount of a customer, in percent. */
@Entity
@Table(name = "agreements")
public class Agreement {

    @Id
    private String customer;

    private int discount;

    protected Agreement() {}

    public int getDiscount() {
        return discount;
    }
}
