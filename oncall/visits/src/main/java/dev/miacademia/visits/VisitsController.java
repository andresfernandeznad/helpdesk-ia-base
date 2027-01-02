package dev.miacademia.visits;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class VisitsController {
  private final Visits visits;
  private final Slots slots;

  public VisitsController(Visits visits, Slots slots) {
    this.visits = visits;
    this.slots = slots;
  }

  @GetMapping("/visits")
  public List<Visit> on(@RequestParam LocalDate day) {
    return visits.on(day);
  }

  @GetMapping("/visits/{id}")
  public ResponseEntity<Visit> one(@PathVariable long id) {
    return ResponseEntity.of(visits.byId(id));
  }

  @PostMapping("/visits")
  public ResponseEntity<Visit> book(@RequestBody NewVisit visit) {
    if (visit.startsAt() == null || visit.minutes() <= 0) return ResponseEntity.badRequest().build();
    Visit booked = visits.book(visit);
    return ResponseEntity.created(URI.create("/api/visits/" + booked.id())).body(booked);
  }

  @GetMapping("/slots")
  public List<Slot> free(@RequestParam String postcode, @RequestParam LocalDate day, HttpServletRequest request) {
    return slots.free(request.getQueryString(), postcode, day);
  }

  @ExceptionHandler
  ProblemDetail busy(Visits.BusyException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "El técnico no llega a esa hora");
  }

  @ExceptionHandler
  ProblemDetail unknown(Visits.UnknownException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
  }
}
