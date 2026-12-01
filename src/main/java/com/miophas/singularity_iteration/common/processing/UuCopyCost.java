// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

/**
 * 0.1.11.260: what the Replicator takes for a copy besides the UU-matter. The machine, the Scanner and the pattern storage
 * use the same numbers: a step takes a tick and pays 0.1 mB.
 */
public final class UuCopyCost {
    /** Buckets of UU-matter a step pays. */
    public static final double STEP_BUCKETS = .0001;
    public static final long STEP_EU = 512;
    /** The most EU of one step (an EV packet), for items with an EU cost in a replication list. */
    public static final long MAX_STEP_EU = 8192;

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

    public static long seconds(double buckets) { return (long) Math.ceil(steps(buckets) / 20); }
}
