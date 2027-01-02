import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

/**
 * A pretend warehouse program. Start it with "java lab/Warehouse.java" from taller-spring.
 * It takes as long as you say, in milliseconds: "java lab/Warehouse.java 5000". With "down", it always fails.
 */
public class Warehouse {

    public static void main(String[] args) throws Exception {
        boolean down = args.length > 0 && args[0].equals("down");
        long delay = args.length > 0 && !down ? Long.parseLong(args[0]) : 200;
        var server = HttpServer.create(new InetSocketAddress("localhost", 9191), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/boxes", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            System.out.println("Preparo la caja de " + body);
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(down ? 500 : 202, -1);
            exchange.close();
        });
        server.start();
        System.out.println("La nave escucha en http://localhost:9191/boxes " + (down ? "y siempre falla" : "y tarda " + delay + " ms"));
    }
}
