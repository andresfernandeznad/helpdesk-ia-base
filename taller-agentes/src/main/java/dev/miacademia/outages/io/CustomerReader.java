package dev.miacademia.outages.io;

import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Plan;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public final class CustomerReader {

    public List<Customer> read(Path file) {
        return Csv.rows(file).stream()
                .map(row -> new Customer(row[0], row[1], row[2], row[3], Plan.valueOf(row[4]), LocalDate.parse(row[5])))
                .toList();
    }
}
