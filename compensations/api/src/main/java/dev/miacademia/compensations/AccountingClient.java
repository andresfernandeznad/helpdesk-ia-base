package dev.miacademia.compensations;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Talks to the accounting program, which belongs to another company. */
@Component
public class AccountingClient {

  record Entry(long credit, String customer, String month, int cents) {}

  private final RestClient http;

  public AccountingClient(@Value("${accounting.url}") String url, @Value("${accounting.timeout}") Duration timeout) {
    JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout).build());
    requests.setReadTimeout(timeout);
    this.http = RestClient.builder().baseUrl(url).requestFactory(requests).build();
  }

  /** Writes down an approved credit. Doing it again does not write it twice. */
  public void register(Credit credit) {
    if (!credit.approved()) throw new IllegalArgumentException("El abono %d no está aprobado".formatted(credit.id()));
    try {
      http.post().uri("/entries")
          .header("Idempotency-Key", "\"credit-%d\"".formatted(credit.id()))
          .body(new Entry(credit.id(), credit.customer(), credit.month().toString(), credit.amountCents()))
          .retrieve().toBodilessEntity();
    } catch (HttpClientErrorException e) {
      if (e.getStatusCode() == HttpStatus.CONFLICT) return; // It already had it
      throw new Rejected(credit.id(), e);
    } catch (RestClientException e) {
      throw new Unavailable(e);
    }
  }

  /** It does not want this one: trying again is useless. */
  public static class Rejected extends RuntimeException {
    Rejected(long id, Throwable cause) {
      super("Contabilidad no acepta el abono %d".formatted(id), cause);
    }
  }

  /** It has failed or does not answer: it can be tried later. */
  public static class Unavailable extends RuntimeException {
    Unavailable(Throwable cause) {
      super("Contabilidad no responde", cause);
    }
  }
}
