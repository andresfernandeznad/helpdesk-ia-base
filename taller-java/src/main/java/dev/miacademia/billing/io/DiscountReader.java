package dev.miacademia.billing.io;

import dev.miacademia.billing.model.Discount;
import java.util.ArrayList;
import java.util.List;

/** id de cliente;porcentaje */
public class DiscountReader {

    public List read(String path) {
        List discounts = new ArrayList();
        List rows = CsvFile.readRows(path);
        for (int i = 0; i < rows.size(); i++) {
            String[] row = (String[]) rows.get(i);
            Discount discount = new Discount();
            discount.setClientId(Integer.valueOf(row[0].trim()));
            discount.setPercent(Integer.parseInt(row[1].trim()));
            discounts.add(discount);
        }
        return discounts;
    }
}
