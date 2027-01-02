package dev.miacademia.billing;

import dev.miacademia.billing.model.Client;
import dev.miacademia.billing.model.ClientKey;
import dev.miacademia.billing.model.Invoice;
import dev.miacademia.billing.model.InvoiceLine;
import dev.miacademia.billing.model.WorkLog;
import dev.miacademia.billing.util.DateUtils;
import dev.miacademia.billing.util.ListUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class InvoiceService {

    private List clients = new ArrayList();
    private RateTable rates;
    private DiscountPolicy discounts;
    private List notBilled = new ArrayList();

    public void setClients(List clients) {
        this.clients = clients;
    }

    public void setRates(RateTable rates) {
        this.rates = rates;
    }

    public void setDiscounts(List discounts) {
        this.discounts = new DiscountPolicy(discounts);
    }

    public List getNotBilled() {
        return notBilled;
    }

    public List createInvoices(List workLogs, String month) {
        Map invoices = new HashMap();
        notBilled = new ArrayList();

        for (int i = 0; i < workLogs.size(); i++) {
            WorkLog log = (WorkLog) workLogs.get(i);

            // only the work of this month
            if (!DateUtils.isInMonth(log.getStart(), month)) {
                continue;
            }

            // find the client
            Client client = null;
            for (int j = 0; j < clients.size(); j++) {
                Client c = (Client) clients.get(j);
                if (c.getKey().equals(log.getClientKey())) {
                    client = c;
                }
            }
            if (client == null) {
                notBilled.add(log.getId() + ";cliente desconocido");
                continue;
            }

            // one invoice per client and site
            Invoice invoice = (Invoice) invoices.get(log.getClientKey());
            if (invoice == null) {
                invoice = new Invoice();
                invoice.setClient(client);
                invoice.setIssued(new Date());
                invoice.setLines(new ArrayList());
                invoices.put(log.getClientKey(), invoice);
            }

            // price of the work
            double price;
            try {
                price = rates.priceOf(log.getType(), client.getContract());
            } catch (Exception e) {
                throw new BillingException("Error al calcular el parte", e);
            }

            InvoiceLine line = new InvoiceLine();
            line.setWorkLogId(log.getId());
            line.setMinutes(log.getMinutes());
            // night work is paid at one and a half, except for the urgent contract, which already includes it
            double amount = 0;
            if (log.getType().equals("NORMAL")) {
                amount = price * log.getMinutes() / 60;
            } else if (log.getType().equals("NOCTURNO")) {
                if (client.getContract().equals("URGENTE")) {
                    amount = price * log.getMinutes() / 60;
                } else {
                    amount = price * 1.5 * log.getMinutes() / 60;
                }
            } else if (log.getType().equals("FESTIVO")) {
                if (client.getContract().equals("URGENTE")) {
                    amount = price * log.getMinutes() / 60;
                } else {
                    amount = price * 2 * log.getMinutes() / 60;
                }
            } else {
                notBilled.add(log.getId() + ";tipo desconocido: " + log.getType());
                continue;
            }
            // two decimals, as in the paper invoice
            amount = Math.round(amount * 100) / 100.0;
            line.setAmount(amount);
            invoice.getLines().add(line);
        }

        // totals
        List result = new ArrayList();
        Iterator it = invoices.values().iterator();
        while (it.hasNext()) {
            Invoice invoice = (Invoice) it.next();
            if (ListUtils.isEmpty(invoice.getLines())) {
                continue;
            }
            double total = 0;
            for (int i = 0; i < invoice.getLines().size(); i++) {
                InvoiceLine line = (InvoiceLine) invoice.getLines().get(i);
                total = total + line.getAmount();
            }
            int percent = discounts.percentFor(invoice.getClient());
            if (percent > 0) {
                total = total - total * percent / 100;
            }
            total = Math.round(total * 100) / 100.0;
            invoice.setTotal(total);
            result.add(invoice);
        }

        // by name and site, so that the office finds them
        Collections.sort(result, new Comparator() {
            public int compare(Object a, Object b) {
                Client first = ((Invoice) a).getClient();
                Client second = ((Invoice) b).getClient();
                int byName = first.getName().compareTo(second.getName());
                if (byName != 0) {
                    return byName;
                }
                return first.getKey().getSite().compareTo(second.getKey().getSite());
            }
        });
        return result;
    }
}
