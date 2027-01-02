package dev.miacademia.billing.grading;

import dev.miacademia.billing.Main;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Runs the program from outside, so any refactor is valid as long as it does the same. */
class Closing {

    final List<String> clients = new ArrayList<>(List.of("id;sede;nombre;contrato"));
    final List<String> workLogs = new ArrayList<>(List.of("id;cliente;sede;inicio;minutos;tipo"));
    final List<String> rates = new ArrayList<>(List.of("tipo;contrato;precio", "NORMAL;BASICO;40,00", "NOCTURNO;BASICO;40,00"));
    final List<String> discounts = new ArrayList<>(List.of("cliente;porcentaje"));
    Charset workLogsCharset = StandardCharsets.UTF_8;
    private final Path dir;

    Closing(Path dir) {
        this.dir = dir;
    }

    /** Lines printed for that month, without the day on which the invoices are issued. */
    List<String> of(String month) throws IOException {
        var original = System.out;
        var output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            Main.main(new String[] {
                write("clientes.csv", clients, StandardCharsets.UTF_8), write("partes.csv", workLogs, workLogsCharset),
                write("tarifas.csv", rates, StandardCharsets.UTF_8), write("descuentos.csv", discounts, StandardCharsets.UTF_8), month});
        } finally {
            System.setOut(original);
        }
        return output.toString(StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("Emitidas el")).toList();
    }

    private String write(String name, List<String> lines, Charset charset) throws IOException {
        return Files.write(dir.resolve(name), lines, charset).toString();
    }
}
