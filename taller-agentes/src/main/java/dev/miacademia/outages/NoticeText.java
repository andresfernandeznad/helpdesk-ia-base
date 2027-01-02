package dev.miacademia.outages;

import dev.miacademia.outages.model.Outage;
import java.time.format.DateTimeFormatter;

/** What the message says. A message longer than 160 characters is charged twice. */
final class NoticeText {

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");

    private NoticeText() {
    }

    static String of(Outage outage) {
        String hours = HOUR.format(outage.start()) + " a " + HOUR.format(outage.end());
        return switch (outage.kind()) {
            case PROGRAMADO -> "Corte programado en " + outage.zone() + " el " + DAY.format(outage.start())
                    + ", de " + hours + ". Disculpa las molestias.";
            case AVERIA -> "Hay una averia en " + outage.zone() + ". Prevemos resolverla a las "
                    + HOUR.format(outage.end()) + ". Disculpa las molestias.";
        };
    }
}
