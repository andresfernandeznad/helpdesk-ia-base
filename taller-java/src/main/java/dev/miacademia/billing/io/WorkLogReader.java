package dev.miacademia.billing.io;

import dev.miacademia.billing.model.ClientKey;
import dev.miacademia.billing.model.WorkLog;
import dev.miacademia.billing.util.DateUtils;
import java.util.ArrayList;
import java.util.List;

/** id;cliente;sede;inicio (UTC);minutos;tipo */
public class WorkLogReader {

    public List read(String path) {
        List workLogs = new ArrayList();
        List seen = new ArrayList();
        List rows = CsvFile.readRows(path);
        for (int i = 0; i < rows.size(); i++) {
            String[] row = (String[]) rows.get(i);
            String id = row[0].trim();
            // the mobile app of the technicians sometimes sends the same work twice
            if (seen.contains(id)) {
                continue;
            }
            seen.add(id);
            WorkLog log = new WorkLog();
            log.setId(id);
            log.setClientKey(new ClientKey(Integer.valueOf(row[1].trim()), row[2].trim()));
            log.setStart(DateUtils.parse(row[3].trim()));
            log.setMinutes(Integer.parseInt(row[4].trim()));
            log.setType(row[5].trim());
            workLogs.add(log);
        }
        return workLogs;
    }
}
