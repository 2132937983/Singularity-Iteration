// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.Locale;

/** 0.1.11.260: UU-matter and EU as the Scanner, the pattern storage and the crystals write them. */
public final class UuFormat {
    private UuFormat() {}

    /** The number of mB of an amount in buckets, without the unit. */
    public static String mb(double buckets) {
        double mb = buckets * 1000;
        if (mb > 0 && mb < 0.005) return "<0.01";
        return Quantity.exact(mb, mb >= 10_000 ? 0 : mb >= 10 ? 1 : 2);
    }

    /** The short EU form of a price ({@link Quantity#precise}). */
    public static String eu(long eu) { return Quantity.precise(eu); }
}
