package dev.miacademia.pickups.grading;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** A carrier that answers what each test needs and remembers every call. */
final class CarrierStub {

    interface Answer {
        void to(HttpExchange exchange) throws IOException;
    }

    record Call(String method, String path, String authorization, String key, String body) {
    }

    final List<Call> calls = new CopyOnWriteArrayList<>();
    private final ConcurrentLinkedDeque<Answer> next = new ConcurrentLinkedDeque<>();
    private volatile Answer otherwise;
    private final HttpServer server;

    CarrierStub() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::handle);
        server.start();
        reset();
    }

    String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    void reset() {
        calls.clear();
        next.clear();
        otherwise = label("CREATED");
    }

    void then(Answer answer) {
        next.add(answer);
    }

    void always(Answer answer) {
        otherwise = answer;
    }

    static Answer label(String state) {
        return json(201, "{\"label_id\":\"L-1\",\"tracking\":{\"code\":\"TR1ES\",\"state\":\"" + state + "\"},\"price_cents\":495}");
    }

    static Answer json(int status, String body, String... headers) {
        return answer(status, "application/json", body, headers);
    }

    static Answer answer(int status, String type, String body, String... headers) {
        return exchange -> {
            exchange.getResponseHeaders().set("Content-Type", type);
            for (int i = 0; i < headers.length; i += 2) {
                exchange.getResponseHeaders().set(headers[i], headers[i + 1]);
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        };
    }

    static Answer slow(int seconds) {
        return exchange -> {
            try {
                Thread.sleep(seconds * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };
    }

    /** The label exists, but the connection is lost before the answer. */
    static Answer cut() {
        return exchange -> {
        };
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var headers = exchange.getRequestHeaders();
            calls.add(new Call(exchange.getRequestMethod(), exchange.getRequestURI().getPath(), headers.getFirst("Authorization"),
                    headers.getFirst("Idempotency-Key"), new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            Answer answer = next.poll();
            (answer == null ? otherwise : answer).to(exchange);
        }
    }
}
