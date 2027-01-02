package dev.miacademia.billing;

import dev.miacademia.billing.io.ClientReader;
import dev.miacademia.billing.io.DiscountReader;
import dev.miacademia.billing.io.InvoiceWriter;
import dev.miacademia.billing.io.RateReader;
import dev.miacademia.billing.io.WorkLogReader;
import java.util.List;

/** Monthly closing: reads the files of the office and prints one invoice per client and site. */
public class Main {

    public static void main(String[] args) {
        if (args.length != 5) {
            System.out.println("Uso: Main clientes.csv partes.csv tarifas.csv descuentos.csv 2026-03");
            return;
        }
        InvoiceService service = new InvoiceService();
        service.setClients(new ClientReader().read(args[0]));
        service.setRates(new RateReader().read(args[2]));
        service.setDiscounts(new DiscountReader().read(args[3]));

        List workLogs = new WorkLogReader().read(args[1]);
        List invoices = service.createInvoices(workLogs, args[4]);

        new InvoiceWriter().write(args[4], invoices, service.getNotBilled());
    }
}
