package dev.miacademia.labels;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

/** Prints the label of a client for the web page of the couriers. */
public class Labels {

    public static String label(String client, String site) {
        return StringUtils.rightPad(StringEscapeUtils.escapeHtml4(client), 20, '.') + StringUtils.capitalize(site);
    }

    public static void main(String[] args) {
        System.out.println(label("Talleres Vega & Hijos", "centro"));
    }
}
