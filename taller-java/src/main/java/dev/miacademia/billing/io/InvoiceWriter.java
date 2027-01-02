package dev.miacademia.billing.io;

import dev.miacademia.billing.model.Invoice;
import dev.miacademia.billing.util.DateUtils;
import dev.miacademia.billing.util.MoneyFormat;
import java.util.List;

/** The accounting program imports this text: do not change its format. */
public class InvoiceWriter {

    public void write(String month, List invoices, List notBilled) {
        System.out.println("FACTURAS " + month);
        double total = 0;
        for (int i = 0; i < invoices.size(); i++) {
            Invoice invoice = (Invoice) invoices.get(i);
            System.out.println(invoice.getClient().getKey() + ";" + invoice.getClient().getName() + ";"
                    + invoice.getLines().size() + ";" + MoneyFormat.format(invoice.getTotal()));
            total = total + invoice.getTotal();
        }
        System.out.println("TOTAL;" + MoneyFormat.format(total));
        if (!notBilled.isEmpty()) {
            System.out.println("SIN FACTURAR");
            for (int i = 0; i < notBilled.size(); i++) {
                System.out.println(notBilled.get(i));
            }
        }
        if (!invoices.isEmpty()) {
            System.out.println("Emitidas el " + DateUtils.day(((Invoice) invoices.get(0)).getIssued()));
        }
    }
}
