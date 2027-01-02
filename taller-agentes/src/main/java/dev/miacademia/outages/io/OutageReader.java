package dev.miacademia.outages.io;

import dev.miacademia.outages.model.Outage;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

public final class OutageReader {

    public List<Outage> read(Path file) {
        return Csv.rows(file).stream()
                .map(row -> new Outage(row[0], row[1], LocalDateTime.parse(row[2]), LocalDateTime.parse(row[3]),
                        Outage.Kind.valueOf(row[4])))
                .toList();
    }
}
