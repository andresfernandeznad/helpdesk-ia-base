package dev.miacademia.billing.io;

import dev.miacademia.billing.model.Client;
import dev.miacademia.billing.model.ClientKey;
import java.util.ArrayList;
import java.util.List;

/** id;sede;nombre;contrato */
public class ClientReader {

    public List read(String path) {
        List clients = new ArrayList();
        List rows = CsvFile.readRows(path);
        for (int i = 0; i < rows.size(); i++) {
            String[] row = (String[]) rows.get(i);
            Client client = new Client();
            client.setKey(new ClientKey(Integer.valueOf(row[0].trim()), row[1].trim()));
            client.setName(row[2].trim());
            client.setContract(row[3].trim());
            clients.add(client);
        }
        return clients;
    }
}
