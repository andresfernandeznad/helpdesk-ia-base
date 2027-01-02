package dev.miacademia.billing.io;

import dev.miacademia.billing.BillingException;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Rows of a file separated by semicolons, without its header. */
public class CsvFile {

    public static List readRows(String path) {
        List rows = new ArrayList();
        try {
            BufferedReader reader = Files.newBufferedReader(Paths.get(path), StandardCharsets.UTF_8);
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                if (line.trim().length() > 0) {
                    rows.add(line.split(";", -1));
                }
            }
            reader.close();
        } catch (Exception e) {
            throw new BillingException("No se pudo procesar");
        }
        return rows;
    }
}
