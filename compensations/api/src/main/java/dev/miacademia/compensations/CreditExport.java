package dev.miacademia.compensations;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** The file that the accountants open with their spreadsheet. */
public final class CreditExport {

  private static final String LINE = "\r\n";

  private CreditExport() {}

  /** One line for each approved credit, by name of the customer. */
  public static String csv(List<Credit> credits) {
    return credits.stream()
        .filter(Credit::approved)
        .sorted(Comparator.comparing(Credit::customer).thenComparing(Credit::id))
        .map(credit -> String.join(";", cell(credit.customer()), credit.month().toString(), euros(credit.amountCents())) + LINE)
        .collect(Collectors.joining("", "cliente;mes;importe" + LINE, ""));
  }

  private static String euros(int cents) {
    return "%d,%02d".formatted(cents / 100, cents % 100);
  }

  /** A spreadsheet runs what starts like a formula, and the name was written by somebody else. */
  private static String cell(String text) {
    String safe = !text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
    return safe.matches("(?s).*[;\"\r\n].*") ? '"' + safe.replace("\"", "\"\"") + '"' : safe;
  }
}
