package dev.miacademia.spares.warehouse;

import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Asks the warehouse program to prepare the box of an order. */
@Component
public class WarehouseClient {

    private final RestClient client;

    WarehouseClient(RestClient.Builder builder, WarehouseSettings settings) {
        this.client = builder.baseUrl(settings.url()).build();
    }

    public void prepare(Long orderId) {
        client.post().uri("/boxes").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("order", orderId))
                .retrieve().toBodilessEntity();
    }
}
