package dev.miacademia.pickups.web;

import dev.miacademia.pickups.PickupService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pickups")
class PickupController {

    private final PickupService service;

    PickupController(PickupService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PickupView register(@Valid @RequestBody NewPickup pickup) {
        return service.register(pickup);
    }

    @GetMapping
    List<PickupView> list(@RequestParam String shop, @RequestParam(required = false) LocalDate day) {
        return service.list(shop, day);
    }

    @GetMapping("/{reference}")
    PickupView find(@PathVariable String reference) {
        return service.find(reference);
    }

    @PatchMapping("/{reference}")
    Object change(@PathVariable String reference, @RequestBody PickupChange change) {
        return service.change(reference, change);
    }

    @PostMapping("/{reference}/cancel")
    Object cancel(@PathVariable String reference) {
        return service.cancel(reference);
    }
}
