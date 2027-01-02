// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

/**
 * 0.1.11.474: what one endpoint took and gave since it joined its grid. A screen keeps the last totals and shows the change
 * of a second, so it asks once a second and not every tick. After the block was broken and placed again the totals start at
 * zero: a change below zero means "start again", see {@link #since}.
 *
 * @param in EU taken from the grid
 * @param out EU that arrived at others
 * @param lost EU that it gave and the cables took; what left the block is {@code out + lost}
 * @param packet the highest packet of the last one to three seconds (EU)
 */
public record PortTotals(double in, double out, double lost, double packet) {
    public static final PortTotals NONE = new PortTotals(0, 0, 0, 0);

    /** What came since {@code before}; everything when the count started again in between. */
    public PortTotals since(PortTotals before) {
        if (in < before.in || out < before.out || lost < before.lost) return this;
        return new PortTotals(in - before.in, out - before.out, lost - before.lost, packet);
    }

    /** What left the block. */
    public double spent() { return out + lost; }

    /** The mean of {@code ticks} ticks. */
    public PortTotals per(double ticks) { return new PortTotals(in / ticks, out / ticks, lost / ticks, packet); }
}
