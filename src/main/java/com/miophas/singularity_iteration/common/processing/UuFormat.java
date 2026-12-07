// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import java.util.Locale;

/** 0.1.11.260: UU-matter and EU as the Scanner, the pattern storage and the crystals write them. */
public final class UuFormat {
    private UuFormat() {}

    /** The number of mB of an amount in buckets, without the unit. */
    public static String mb(double buckets) {
        double mb = buckets * 1000;
        if (mb > 0 && mb < 0.005) return "<0.01";
        if (mb >= 10_000) return String.format(Locale.ROOT, "%,.0f", mb);
        if (mb >= 100) {
            String text = String.format(Locale.ROOT, "%.1f", mb);
            return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
        }
        return String.format(Locale.ROOT, mb >= 10 ? "%.1f" : "%.2f", mb);
    }

    /** At most four digits with k, M or B. */
    public static String eu(long eu) {
        if (eu < 10_000) return String.valueOf(eu);
        double value = eu;
        String unit = "";
        for (String next : new String[]{"k", "M", "B", "T"}) {
            if (value < 999.5) break;
            value /= 1000;
            unit = next;
        }
        String text = String.format(Locale.ROOT, value >= 10 ? "%.1f" : "%.2f", value);
        return text.replaceFirst("\\.?0+$", "") + unit;
    }
}
