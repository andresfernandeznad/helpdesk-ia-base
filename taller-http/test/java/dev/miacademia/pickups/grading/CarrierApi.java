package dev.miacademia.pickups.grading;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

abstract class CarrierApi extends Api {

    static final CarrierStub carrier = new CarrierStub();

    @DynamicPropertySource
    static void carrier(DynamicPropertyRegistry registry) {
        registry.add("carrier.url", carrier::url);
        registry.add("carrier.key", () -> "clave-secreta-777");
    }

    @BeforeEach
    void reset() {
        carrier.reset();
    }

    HttpResponse<String> label(String reference) {
        return post(path(reference) + "/label", null);
    }
}
