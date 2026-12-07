// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

/**
 * 0.1.11.260: what the Replicator takes for a copy besides the UU-matter. The machine, the Scanner and the pattern storage
 * use the same numbers: a step pays 0.1 mB and takes a tick without overclockers. They change how many steps a tick pays,
 * never what a copy costs.
 */
public final class UuCopyCost {
    /** Buckets of UU-matter a step pays. */
    public static final double STEP_BUCKETS = .0001;
    public static final long STEP_EU = 512;
    /** The most EU of one step (an EV packet), for items with an EU cost in a replication list. */
    public static final long MAX_STEP_EU = 8192;
    /** 0.1.11.261: the most steps overclockers may pay in a tick: 16 x 512 EU is the 8192 EU/t of the EV input. */
    public static final int MAX_STEPS = 16;

    private UuCopyCost() {}

    /** The steps (ticks) of a copy. */
    public static double steps(double buckets) { return buckets > 0 ? Math.ceil(buckets / STEP_BUCKETS) : 0; }

    /** The EU of a step: 512, or the EU per copy of the replication list ({@code listed}, -1 for none) spread over the steps. */
    public static long stepEu(double buckets, long listed) {
        if (listed <= 0 || buckets <= 0) return STEP_EU;
        return Math.max(1, Math.min(MAX_STEP_EU, (long) Math.ceil(listed / steps(buckets))));
    }

    public static long eu(double buckets, long listed) {
        return (long) Math.min(Long.MAX_VALUE, steps(buckets) * stepEu(buckets, listed));
    }

    /** 0.1.11.261: steps a tick for a number of active overclockers: 1 / 0.7^n as in the other machines, at most {@link #MAX_STEPS}. */
    public static double speed(int overclockers) { return Math.min(MAX_STEPS, Math.pow(0.7, -Math.max(0, overclockers))); }

    public static long seconds(double buckets) { return (long) Math.ceil(steps(buckets) / 20); }
}
