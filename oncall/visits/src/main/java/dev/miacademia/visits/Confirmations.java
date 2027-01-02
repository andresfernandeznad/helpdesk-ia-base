package dev.miacademia.visits;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Tells the customer, without making them wait. It stands in for the SMS provider, which takes a second. */
@Component
public class Confirmations {
  private static final Logger log = LoggerFactory.getLogger(Confirmations.class);

  @Async
  public void send(long visitId, String customer, String phone) {
    try {
      Thread.sleep(1000);
    } catch (InterruptedException e) {
      log.info("SMS cancelado");
      return;
    }
    log.info("SMS enviado a " + customer + " (" + phone + ") por la visita " + visitId);
  }
}
