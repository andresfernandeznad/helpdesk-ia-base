package dev.miacademia.visits;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;

/** The only test there was. */
class TravelTest {
  @Test
  void readsTheMinutes() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext("/travel", exchange -> {
      byte[] body = "{\"minutes\": 17}".getBytes();
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    server.start();
    try {
      Travel travel = new Travel("http://localhost:" + server.getAddress().getPort());
      assertThat(travel.minutes("28001", "28013")).isEqualTo(17);
    } finally {
      server.stop(0);
    }
  }
}
