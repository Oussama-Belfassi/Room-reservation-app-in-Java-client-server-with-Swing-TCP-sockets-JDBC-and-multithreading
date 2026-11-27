package reservation.util;

import java.io.ObjectInputFilter;

/**
 * Filtre de désérialisation : seules les classes du projet et quelques classes
 * standard sont acceptées (protège contre la désérialisation d'objets arbitraires).
 */
public final class SerialFilter {
    private static final ObjectInputFilter FILTER = ObjectInputFilter.Config.createFilter(
            "maxdepth=20;maxrefs=100000;maxbytes=10000000;"
          + "reservation.model.*;reservation.protocol.*;"
          + "java.lang.*;java.util.*;java.time.*;!*");

    private SerialFilter() { }

    public static ObjectInputFilter get() { return FILTER; }
}
