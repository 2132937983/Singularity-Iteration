// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import java.util.Locale;
import com.miophas.singularity_iteration.common.util.EuText;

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

    /** The short EU form ({@link com.miophas.singularity_iteration.common.util.EuText#precise(long)}). */
    public static String eu(long eu) {
        return EuText.precise(eu);   // 0.1.11.367: G and T, was B
    }
}
