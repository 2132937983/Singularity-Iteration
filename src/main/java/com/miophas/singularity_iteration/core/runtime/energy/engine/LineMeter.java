// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

/**
 * 0.1.11.474: what passes one run of cables: the EU that arrived, the EU that the cables took on the way, and the highest
 * packet. It keeps the last {@link #TICKS} ticks, one place each, so a reading is an average of a second and never of an older
 * time: a tick in which nothing passed counts as zero. A settlement adds its sums once; nothing is stored per cable.
 */
public final class LineMeter {
    /** The ticks of a reading. */
    public static final int TICKS = 20;

    private final double[] arrived = new double[TICKS], lost = new double[TICKS], packet = new double[TICKS];
    private final long[] tick = new long[TICKS];
    private long first = Long.MAX_VALUE;

    public LineMeter() { java.util.Arrays.fill(tick, Long.MIN_VALUE); }

    /** Adds what passed in {@code now} (the server tick). */
    public void add(long now, double delivered, double dissipated, double highest) {
        int i = (int) Math.floorMod(now, (long) TICKS);
        if (tick[i] != now) { tick[i] = now; arrived[i] = lost[i] = packet[i] = 0; }
        arrived[i] += delivered;
        lost[i] += dissipated;
        packet[i] = Math.max(packet[i], highest);
        first = Math.min(first, now);
    }

    /**
     * The last second up to {@code now}. The tick {@code now} counts only when something was added in it already, so a reading
     * before the settlement of a tick is as good as one after it. A younger meter is averaged over its own age.
     */
    public Reading read(long now) {
        double in = 0, gone = 0, high = 0;
        for (int i = 0; i < TICKS; i++) {
            if (tick[i] == Long.MIN_VALUE || tick[i] > now || now - tick[i] > TICKS) continue;
            in += arrived[i];
            gone += lost[i];
            high = Math.max(high, packet[i]);
        }
        if (first == Long.MAX_VALUE) return Reading.NONE;
        boolean settled = tick[(int) Math.floorMod(now, (long) TICKS)] == now;
        double ticks = Math.clamp(now - first + (settled ? 1 : 0), 1, TICKS);
        return new Reading(in / ticks, gone / ticks, high);
    }

    /**
     * @param arrived EU a tick that arrived
     * @param lost EU a tick that the cables took
     * @param packet the highest packet of the second
     */
    public record Reading(double arrived, double lost, double packet) {
        public static final Reading NONE = new Reading(0, 0, 0);
    }
}
