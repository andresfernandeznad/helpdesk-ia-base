import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A pretend carrier, to develop without the real one. Run it with: java lab/Carrier.java
 * Change how it behaves with: curl -X PUT localhost:9090/mode/slow
 */
public class Carrier {

    private static final String KEY = "clave-de-prueba";
    private static final Pattern FIELD = Pattern.compile("\"(\\w+)\"\\s*:\\s*(?:\"([^\"]*)\"|(\\d+))");

    private static volatile String mode = "ok";
    private static final Map<String, String> labels = new ConcurrentHashMap<>();
    private static final Map<String, String> byKey = new ConcurrentHashMap<>();
    private static final AtomicInteger next = new AtomicInteger(1);

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 9090), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/mode/", Carrier::changeMode);
        server.createContext("/v1/labels", Carrier::labels);
        server.start();
        System.out.println("Carrier on http://localhost:9090. Modes: ok, slow, down, busy, changed, cut, html");
    }

    private static void changeMode(HttpExchange exchange) throws IOException {
        mode = exchange.getRequestURI().getPath().substring("/mode/".length());
        System.out.println("mode: " + mode);
        send(exchange, 200, "{\"mode\":\"" + mode + "\"}");
    }

    private static void labels(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String key = exchange.getRequestHeaders().getFirst("Idempotency-Key");
        System.out.println(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " mode=" + mode + " key=" + key);
        if (!("Bearer " + KEY).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
            send(exchange, 401, "{\"code\":\"bad_credentials\"}");
            return;
        }
        switch (mode) {
            case "slow" -> sleep(10_000);
            case "down" -> {
                send(exchange, 503, "{\"code\":\"maintenance\"}");
                return;
            }
            case "busy" -> {
                exchange.getResponseHeaders().set("Retry-After", "1");
                send(exchange, 429, "{\"code\":\"too_many_requests\"}");
                return;
            }
            case "html" -> {
                exchange.getResponseHeaders().set("Content-Type", "text/html");
                byte[] page = "<h1>Welcome to the proxy</h1>".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, page.length);
                exchange.getResponseBody().write(page);
                exchange.close();
                return;
            }
            default -> {
            }
        }
        if (exchange.getRequestMethod().equals("GET")) {
            String id = exchange.getRequestURI().getPath().substring("/v1/labels".length()).replace("/", "");
            String label = labels.get(id);
            send(exchange, label == null ? 404 : 200, label == null ? "{\"code\":\"unknown_label\"}" : label);
            return;
        }
        Map<String, String> fields = fields(body);
        for (String name : new String[] { "external_ref", "address", "weight_g" }) {
            if (!fields.containsKey(name)) {
                send(exchange, 400, "{\"code\":\"missing_field\",\"field\":\"" + name + "\"}");
                return;
            }
        }
        String id = key == null ? create() : byKey.computeIfAbsent(key, k -> create());
        if (mode.equals("cut")) {
            mode = "ok";
            System.out.println("the connection is cut before answering");
            exchange.close();
            return;
        }
        send(exchange, 201, labels.get(id));
    }

    private static String create() {
        String id = "L-" + next.getAndIncrement();
        String extra = mode.equals("changed") ? ",\"carbon_g\":120" : "";
        String state = mode.equals("changed") ? "AT_CUSTOMS" : "CREATED";
        labels.put(id, "{\"label_id\":\"" + id + "\",\"tracking\":{\"code\":\"TR" + id.substring(2) + "ES\",\"state\":\"" + state
                + "\"},\"price_cents\":495" + extra + "}");
        System.out.println("label " + id + " created");
        return id;
    }

    private static Map<String, String> fields(String body) {
        Map<String, String> fields = new ConcurrentHashMap<>();
        Matcher matcher = FIELD.matcher(body);
        while (matcher.find()) {
            fields.put(matcher.group(1), matcher.group(2) == null ? matcher.group(3) : matcher.group(2));
        }
        return fields;
    }

    private static void send(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
