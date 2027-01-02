package dev.miacademia.pickups.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ReceiptTest extends Api {

    private static final String PDF = "%PDF-1.7\nalbaran de prueba";

    private HttpResponse<String> upload(String reference, String name, String type, String content) {
        String body = "--limite\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + name + "\"\r\nContent-Type: " + type
                + "\r\n\r\n" + content + "\r\n--limite--\r\n";
        return send(request(path(reference) + "/receipt").header("Content-Type", "multipart/form-data; boundary=limite")
                .PUT(BodyPublishers.ofString(body, StandardCharsets.ISO_8859_1)).build());
    }

    private HttpResponse<String> download(String reference) {
        return get(path(reference) + "/receipt");
    }

    @Test
    void isDownloadedAsItWasUploaded() {
        String reference = registered();

        assertThat(upload(reference, "foto.pdf", "application/pdf", PDF).statusCode()).isEqualTo(204);

        var response = download(reference);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo(PDF);
        assertThat(type(response)).startsWith("application/pdf");
        assertThat(response.headers().firstValue("Content-Disposition").orElse("")).startsWith("attachment").contains("albaran-" + reference + ".pdf");
    }

    @Test
    void theSecondReplacesTheFirst() {
        String reference = registered();
        upload(reference, "a.pdf", "application/pdf", PDF);
        upload(reference, "b.pdf", "application/pdf", PDF + " nuevo");

        assertThat(download(reference).body()).endsWith("nuevo");
    }

    @Test
    void theNameOfTheClientIsNotUsed() {
        String reference = registered();
        upload(reference, "../../etc/passwd.pdf", "application/pdf", PDF);

        assertThat(download(reference).headers().firstValue("Content-Disposition").orElse("")).doesNotContain("passwd");
    }

    @Test
    void looksAtTheContentAndNotAtTheLabel() {
        String reference = registered();

        var response = upload(reference, "albaran.pdf", "application/pdf", "<script>alert(1)</script>");

        assertThat(response.statusCode()).isEqualTo(415);
        assertThat(download(reference).statusCode()).isEqualTo(404);
    }

    @Test
    void tooBigIs413() {
        var response = upload(registered(), "a.pdf", "application/pdf", PDF + "x".repeat(1_200_000));

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(type(response)).startsWith("application/problem+json");
        assertThat(upload(registered(), "a.pdf", "application/pdf", PDF + "x".repeat(900_000)).statusCode()).isEqualTo(204);
    }

    @Test
    void needsAPickup() {
        assertThat(upload("NO-EXISTE", "a.pdf", "application/pdf", PDF).statusCode()).isEqualTo(404);
        assertThat(download(registered()).statusCode()).isEqualTo(404);
    }
}
