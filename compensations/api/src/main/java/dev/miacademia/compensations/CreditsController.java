package dev.miacademia.compensations;

import java.time.YearMonth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What the screen uses. */
@RestController
@RequestMapping("/api")
public class CreditsController {

  public record CreditView(long id, String customer, String month, int amountCents, String status) {
    static CreditView of(Credit credit) {
      return new CreditView(credit.id(), credit.customer(), credit.month().toString(), credit.amountCents(),
          credit.approved() ? "APPROVED" : "PENDING");
    }
  }

  public record MonthView(String month, List<CreditView> items) {}

  public record SettlementView(String month, int created) {}

  private final Settlements settlements;

  public CreditsController(Settlements settlements) {
    this.settlements = settlements;
  }

  @GetMapping("/credits")
  MonthView ofMonth(@RequestParam YearMonth month) {
    return new MonthView(month.toString(), settlements.of(month).stream().map(CreditView::of).toList());
  }

  @PostMapping("/credits/{id}/approval")
  CreditView approve(@PathVariable long id) {
    return CreditView.of(settlements.approve(id));
  }

  @PostMapping("/settlements/{month}")
  SettlementView settle(@PathVariable YearMonth month) {
    return new SettlementView(month.toString(), settlements.settle(month));
  }

  @ExceptionHandler
  ProblemDetail notFound(Settlements.CreditNotFound e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
  }

  @ExceptionHandler
  ProblemDetail notEnded(Settlements.MonthNotEnded e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
  }
}
