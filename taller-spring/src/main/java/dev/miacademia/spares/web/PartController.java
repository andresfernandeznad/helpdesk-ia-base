package dev.miacademia.spares.web;

import dev.miacademia.spares.part.ImportException;
import dev.miacademia.spares.part.Part;
import dev.miacademia.spares.part.PartRepository;
import dev.miacademia.spares.part.StockImport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PartController {

    record NewPart(@NotBlank String code, @NotBlank String name, @NotBlank String supplier,
            @NotNull @PositiveOrZero BigDecimal price, @PositiveOrZero int stock) {}

    record PartResponse(String code, String name, String supplier, BigDecimal price, int stock) {
        static PartResponse of(Part part) {
            return new PartResponse(part.getCode(), part.getName(), part.getSupplierName(), part.getPrice(), part.getStock());
        }
    }

    record ImportResponse(int lines) {}

    private final PartRepository parts;
    private final StockImport stockImport;

    PartController(PartRepository parts, StockImport stockImport) {
        this.parts = parts;
        this.stockImport = stockImport;
    }

    @GetMapping("/parts")
    List<PartResponse> list() {
        return parts.findTop50ByOrderByCode().stream().map(PartResponse::of).toList();
    }

    @PostMapping("/parts")
    @ResponseStatus(HttpStatus.CREATED)
    PartResponse create(@Valid @RequestBody NewPart part) {
        return PartResponse.of(parts.save(new Part(part.code(), part.name(), part.supplier(), part.price(), part.stock())));
    }

    /** The file of the truck: one "code;units" per line. */
    @PostMapping(path = "/stock/import", consumes = MediaType.TEXT_PLAIN_VALUE)
    ImportResponse importStock(@RequestBody String file) throws ImportException {
        return new ImportResponse(stockImport.importAll(file.lines().filter(line -> !line.isBlank()).toList()));
    }
}
