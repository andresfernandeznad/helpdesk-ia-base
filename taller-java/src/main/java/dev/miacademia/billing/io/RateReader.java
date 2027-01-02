package dev.miacademia.billing.io;

import dev.miacademia.billing.RateTable;
import java.util.List;

/** tipo;contrato;precio por hora */
public class RateReader {

    public RateTable read(String path) {
        RateTable rates = new RateTable();
        List rows = CsvFile.readRows(path);
        for (int i = 0; i < rows.size(); i++) {
            String[] row = (String[]) rows.get(i);
            rates.put(row[0].trim(), row[1].trim(), Double.valueOf(row[2].trim().replace(',', '.')));
        }
        return rates;
    }
}
