package dev.miacademia.outages.io;

import dev.miacademia.outages.OptOutList;
import java.nio.file.Path;

public final class OptOutReader {

    public OptOutList read(Path file) {
        return new OptOutList(Csv.rows(file).stream().map(row -> row[0]).toList());
    }
}
