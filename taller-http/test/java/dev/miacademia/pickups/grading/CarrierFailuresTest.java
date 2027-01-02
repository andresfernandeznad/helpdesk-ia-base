package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class CarrierFailuresTest extends CarrierApi {

    @Test
    void aShortOutageIsNotNoticed() {
        carrier.then(CarrierStub.json(503, "{}"));
        carrier.then(CarrierStub.json(503, "{}"));

        assertThat(label(registered()).statusCode()).isEqualTo(201);
        assertThat(carrier.calls).hasSize(3);
    }

    @Test
    void aLongOutageIs503() {
        carrier.always(CarrierStub.json(503, "{\"code\":\"maintenance\"}"));

        var response = label(registered());

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(type(response)).startsWith("application/problem+json");
        assertThat(response.headers().firstValue("Retry-After")).isPresent();
        assertThat(response.body()).doesNotContain("maintenance");
        assertThat(carrier.calls).hasSize(3);
    }

    @Test
    void waitsWhatTheyAsk() {
        carrier.then(CarrierStub.json(429, "{}", "Retry-After", "2"));
        Instant start = Instant.now();

        assertThat(label(registered()).statusCode()).isEqualTo(201);
        assertThat(Duration.between(start, Instant.now())).isGreaterThanOrEqualTo(Duration.ofMillis(1900));
        assertThat(carrier.calls).hasSize(2);
    }

    @Test
    void doesNotWaitForever() {
        carrier.always(CarrierStub.json(429, "{}", "Retry-After", "60"));
        Instant start = Instant.now();

        assertThat(label(registered()).statusCode()).isEqualTo(503);
        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(8));
        assertThat(carrier.calls).hasSize(1);
    }

    @Test
    void aSlowCarrierIs504BeforeEightSeconds() {
        carrier.always(CarrierStub.slow(10));
        Instant start = Instant.now();

        assertThat(label(registered()).statusCode()).isEqualTo(504);
        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofMillis(8500));
    }

    @Test
    void aLostAnswerDoesNotMakeTwoLabels() {
        carrier.then(CarrierStub.cut());

        assertThat(label(registered()).statusCode()).isEqualTo(201);
        assertThat(carrier.calls).hasSize(2);
        assertThat(carrier.calls.get(0).key()).isNotBlank().isEqualTo(carrier.calls.get(1).key());
    }

    @Test
    void tryingLaterUsesTheSameKey() {
        String reference = registered();
        carrier.always(CarrierStub.json(503, "{}"));
        label(reference);
        carrier.always(CarrierStub.label("CREATED"));

        assertThat(label(reference).statusCode()).isEqualTo(201);
        assertThat(carrier.calls.stream().map(CarrierStub.Call::key).distinct()).hasSize(1);
    }

    @Test
    void ourMistakesAre502AndAreNotRepeated(CapturedOutput output) {
        for (int status : new int[] { 400, 401 }) {
            carrier.reset();
            carrier.always(CarrierStub.json(status, "{\"code\":\"bad_credentials\"}"));

            var response = label(registered());

            assertThat(response.statusCode()).as("el transportista responde %d", status).isEqualTo(502);
            assertThat(response.body()).doesNotContain("bad_credentials");
            assertThat(carrier.calls).as("no se repite un %d", status).hasSize(1);
        }
        assertThat(output.getAll()).as("la credencial no se registra").doesNotContain("clave-secreta-777");
    }

    @Test
    void anAnswerThatIsNotUnderstoodIs502() {
        for (CarrierStub.Answer answer : List.of(CarrierStub.answer(200, "text/html", "<h1>Welcome to the proxy</h1>"),
                CarrierStub.json(201, "{}"), CarrierStub.json(201, ""), CarrierStub.json(201, "{\"tracking\":{\"state\":\"CREATED\"}}"))) {
            carrier.reset();
            carrier.always(answer);

            assertThat(label(registered()).statusCode()).isEqualTo(502);
            assertThat(carrier.calls).hasSize(1);
        }
    }

    @Test
    void tooManyRequestsWithoutAWaitIsTriedAgain() {
        carrier.then(CarrierStub.json(429, "{}"));

        assertThat(label(registered()).statusCode()).isEqualTo(201);
    }
}
