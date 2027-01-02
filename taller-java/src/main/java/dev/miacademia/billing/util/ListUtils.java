package dev.miacademia.billing.util;

import java.util.List;

public class ListUtils {

    public static boolean isEmpty(List list) {
        return list == null || list.size() == 0;
    }

    public static Object last(List list) {
        return isEmpty(list) ? null : list.get(list.size() - 1);
    }
}
