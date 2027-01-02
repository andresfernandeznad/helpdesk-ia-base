package dev.miacademia.compensations;

import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Customers and outages arrive from other systems of the operator. */
@RestController
@RequestMapping("/api")
public class ImportController {

  public record NewCustomer(String name, int feeCents) {}

  public record NewOutage(long customerId, Instant startedAt, Instant endedAt) {}

  public record Created(long id) {}

  private final Credits credits;

  public ImportController(Credits credits) {
    this.credits = credits;
  }

  @PostMapping("/customers")
  @ResponseStatus(HttpStatus.CREATED)
  Created customer(@RequestBody NewCustomer customer) {
    return new Created(credits.addCustomer(customer.name(), customer.feeCents()));
  }

  @PostMapping("/outages")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void outage(@RequestBody NewOutage outage) {
    credits.addOutage(outage.customerId(), outage.startedAt(), outage.endedAt());
  }
}
