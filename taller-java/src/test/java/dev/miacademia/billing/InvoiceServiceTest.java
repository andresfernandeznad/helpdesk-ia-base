package dev.miacademia.billing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.billing.model.Client;
import dev.miacademia.billing.model.ClientKey;
import dev.miacademia.billing.model.Invoice;
import dev.miacademia.billing.model.WorkLog;
import dev.miacademia.billing.util.DateUtils;
import dev.miacademia.billing.util.MoneyFormat;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The tests that came with the program. They pass, and even so there are complaints. */
class InvoiceServiceTest {

    private final InvoiceService service = new InvoiceService();

    @BeforeEach
    void setUp() {
        var clients = new ArrayList<Client>();
        clients.add(client(1, "Zeta", "BASICO"));
        clients.add(client(2, "Alfa", "URGENTE"));
        service.setClients(clients);
        var rates = new RateTable();
        rates.put("NORMAL", "BASICO", 40.0);
        rates.put("NOCTURNO", "BASICO", 40.0);
        rates.put("NOCTURNO", "URGENTE", 65.0);
        service.setRates(rates);
        service.setDiscounts(List.of());
    }

    @Test
    void billsAnHour() {
        assertThat(totals(log("P-1", 1, 60, "NORMAL"))).containsExactly(40.0);
    }

    @Test
    void nightWorkCostsMoreUnlessTheContractIncludesIt() {
        assertThat(totals(log("P-1", 1, 60, "NOCTURNO"), log("P-2", 2, 60, "NOCTURNO"))).containsExactly(65.0, 60.0);
    }

    @Test
    void sortsInvoicesByClientName() {
        var invoices = service.createInvoices(List.of(log("P-1", 1, 60, "NORMAL"), log("P-2", 2, 60, "NOCTURNO")), "2026-02");
        assertThat(((Invoice) invoices.get(0)).getClient().getName()).isEqualTo("Alfa");
    }

    @Test
    void reportsWorkOfUnknownClients() {
        totals(log("P-9", 77, 60, "NORMAL"));
        assertThat(service.getNotBilled()).hasSize(1);
    }

    @Test
    void writesMoneyForTheAccountingProgram() {
        assertThat(MoneyFormat.format(1234.5)).isEqualTo("1234,50");
    }

    private List<Double> totals(WorkLog... logs) {
        var totals = new ArrayList<Double>();
        for (Object invoice : service.createInvoices(List.of(logs), "2026-02")) {
            totals.add(((Invoice) invoice).getTotal());
        }
        return totals;
    }

    private static Client client(int id, String name, String contract) {
        var client = new Client();
        client.setKey(new ClientKey(id, "Centro"));
        client.setName(name);
        client.setContract(contract);
        return client;
    }

    private static WorkLog log(String id, int clientId, int minutes, String type) {
        var log = new WorkLog();
        log.setId(id);
        log.setClientKey(new ClientKey(clientId, "Centro"));
        log.setStart(DateUtils.parse("2026-02-10T10:00:00Z"));
        log.setMinutes(minutes);
        log.setType(type);
        return log;
    }
}
