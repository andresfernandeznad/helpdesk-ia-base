package dev.miacademia.compensations;

import java.time.YearMonth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Sends the approved credits of a month to the accounting program. */
@RestController
public class AccountingController {

  public record Sent(String month, int sent) {}

  private final Settlements settlements;
  private final AccountingClient accounting;

  public AccountingController(Settlements settlements, AccountingClient accounting) {
    this.settlements = settlements;
    this.accounting = accounting;
  }

  @PostMapping("/api/settlements/{month}/accounting")
  Sent send(@PathVariable YearMonth month) {
    List<Credit> approved = settlements.of(month).stream().filter(Credit::approved).toList();
    approved.forEach(accounting::register);
    return new Sent(month.toString(), approved.size());
  }

  @ExceptionHandler
  ProblemDetail unavailable(AccountingClient.Unavailable e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
  }

  @ExceptionHandler
  ProblemDetail rejected(AccountingClient.Rejected e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
  }
}
