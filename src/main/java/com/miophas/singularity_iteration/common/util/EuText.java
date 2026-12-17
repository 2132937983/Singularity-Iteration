// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.util;

import java.util.Locale;

/**
 * 0.1.11.367: the one short form of an EU amount. Before, screens and Jade used two prefix sets (k M G T and k M B T), an
 * upper-case K, the locale's decimal comma, and Jade showed trillions as "G". Now every short EU number uses the SI
 * prefixes k, M, G, T, P, E, a decimal point, and at most three significant digits.
 */
public final class EuText {
    private EuText() {}

    private static final String[] UNITS = {"k", "M", "G", "T", "P", "E"};

    /** Grouped digits below 10,000, else the short form (12.3k, 4.56M, 789G). */
    public static String compact(long eu) {
        return compact(eu, 10_000L);
    }

    /**
     * Grouped digits while the size is below {@code groupedBelow} (for a screen with room for them), else the short
     * form. Trailing zeros go: 1.5M, not 1.50M.
     */
    public static String compact(long eu, long groupedBelow) {
        long size = eu == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(eu);
        if (size < Math.max(1000L, groupedBelow)) return String.format(Locale.ROOT, "%,d", eu);
        double d = size;
        int u = -1;
        while (d >= 999.5 && u < UNITS.length - 1) { d /= 1000; u++; }
        String text = String.format(Locale.ROOT, d >= 99.95 ? "%.0f" : d >= 9.995 ? "%.1f" : "%.2f", d);
        if (text.contains(".")) text = text.replaceFirst("\\.?0+$", "");
        return (eu < 0 ? "-" : "") + text + UNITS[u];
    }

    /**
     * Plain digits below 10,000, else one more digit than {@link #compact(long)} (844.8k, 2.06M): for a price the
     * player compares, as the Scanner and the pattern storage show it.
     */
    public static String precise(long eu) {
        long size = eu == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(eu);
        if (size < 10_000) return Long.toString(eu);
        double d = size;
        int u = -1;
        while (d >= 999.5 && u < UNITS.length - 1) { d /= 1000; u++; }
        String text = String.format(Locale.ROOT, d >= 10 ? "%.1f" : "%.2f", d).replaceFirst("\\.?0+$", "");
        return (eu < 0 ? "-" : "") + text + UNITS[u];
    }
}
