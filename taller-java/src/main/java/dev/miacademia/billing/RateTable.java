package dev.miacademia.billing;

import java.util.HashMap;
import java.util.Map;

/** Price per hour for each type of work and contract. */
public class RateTable {

    private Map prices = new HashMap();

    public void put(String type, String contract, Double price) {
        prices.put(type + "/" + contract, price);
    }

    public double priceOf(String type, String contract) {
        try {
            return (Double) prices.get(type + "/" + contract);
        } catch (Exception e) {
            throw new BillingException("Error en las tarifas", e);
        }
    }
}
