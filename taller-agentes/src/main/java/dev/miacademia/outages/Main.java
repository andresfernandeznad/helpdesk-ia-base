package dev.miacademia.outages;

import dev.miacademia.outages.io.CustomerReader;
import dev.miacademia.outages.io.OptOutReader;
import dev.miacademia.outages.io.OutageReader;
import dev.miacademia.outages.model.Outage;
import java.nio.file.Path;
import java.time.YearMonth;

public final class Main {

    private static final String USAGE = """
            Uso:
              Main avisos <corte> <carpeta de datos>
              Main compensaciones <aaaa-mm> <carpeta de datos>""";

    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 3) {
            System.err.println(USAGE);
            System.exit(2);
        }
        Path data = Path.of(args[2]);
        var customers = new CustomerReader().read(data.resolve("clientes.csv"));
        var outages = new OutageReader().read(data.resolve("cortes.csv"));
        switch (args[0]) {
            case "avisos" -> {
                Outage outage = outages.stream().filter(o -> o.id().equals(args[1])).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("No existe el corte " + args[1]));
                var optOut = new OptOutReader().read(data.resolve("no-molestar.csv"));
                new NoticeService(customers, optOut).noticesFor(outage)
                        .forEach(notice -> System.out.println(notice.phone() + ";" + notice.text()));
            }
            case "compensaciones" ->
                    new CompensationReport().lines(customers, outages, YearMonth.parse(args[1])).forEach(System.out::println);
            default -> {
                System.err.println(USAGE);
                System.exit(2);
            }
        }
    }
}
