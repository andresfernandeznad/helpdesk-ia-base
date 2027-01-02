package dev.miacademia.spares.part;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Adds to the stock what the truck has brought. */
@Service
public class StockImport {

    private final PartRepository parts;

    StockImport(PartRepository parts) {
        this.parts = parts;
    }

    public int importAll(List<String> lines) throws ImportException {
        int number = 0;
        for (var text : lines) {
            importLine(StockLine.parse(++number, text));
        }
        return number;
    }

    @Transactional
    public void importLine(StockLine line) throws ImportException {
        var part = parts.findByCode(line.code())
                .orElseThrow(() -> new ImportException(line.number(), "No existe la pieza " + line.code()));
        part.receive(line.units());
        parts.save(part);
    }
}
