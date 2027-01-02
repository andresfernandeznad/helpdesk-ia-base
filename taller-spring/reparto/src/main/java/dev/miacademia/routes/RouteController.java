package dev.miacademia.routes;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RouteController {

    @Autowired
    private RouteService routes;

    @Autowired
    private Clock clock;

    @GetMapping("/routes/{zone}")
    public ResponseEntity<Route> find(@PathVariable String zone, @RequestParam(required = false) LocalDate from) {
        return ResponseEntity.of(routes.find(zone, from == null ? LocalDate.now(clock) : from));
    }
}
