package dev.miacademia.visits;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Asks the program of travel times how long it takes to go from one postcode to another. */
@Component
public class Travel {
  private static final Logger log = LoggerFactory.getLogger(Travel.class);

  private final RestClient client;

  public Travel(@Value("${travel.url}") String url) {
    this.client = RestClient.create(url);
  }

  public int minutes(String from, String to) {
    try {
      return client.get().uri("/travel?from={from}&to={to}", from, to).retrieve().body(Answer.class).minutes();
    } catch (RuntimeException e) {
      log.error("Error: " + e.getMessage());
      throw e;
    }
  }

  record Answer(int minutes) {}
}
