// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

/**
 * Where a flyer was in the last seconds, one entry a tick: the place, the line between its hands, and how it flew there. The
 * light it left hangs in the world, so the wake is this memory and not a tail tied to the body.
 */
public final class Wake {
    static final int LENGTH = 80;

    final double[] x = new double[LENGTH], y = new double[LENGTH], z = new double[LENGTH], time = new double[LENGTH];
    final float[] rx = new float[LENGTH], ry = new float[LENGTH], rz = new float[LENGTH];
    /** Speed over the phase velocity, slipstream 0..1, light 0..1. */
    final float[] index = new float[LENGTH], slip = new float[LENGTH], light = new float[LENGTH];
    /** Entries with the same number belong to one way without a jump. */
    final int[] leg = new int[LENGTH];
    private int newest = -1, count, legs;
    private double lit = Double.NEGATIVE_INFINITY;

    public void push(double px, double py, double pz, float rightX, float rightY, float rightZ, float phaseIndex, float slipstream, float glow, double now) {
        if (count > 0 && now < time[newest]) clear();
        newest = (newest + 1) % LENGTH;
        count = Math.min(count + 1, LENGTH);
        x[newest] = px;
        y[newest] = py;
        z[newest] = pz;
        rx[newest] = rightX;
        ry[newest] = rightY;
        rz[newest] = rightZ;
        index[newest] = phaseIndex;
        slip[newest] = slipstream;
        light[newest] = glow;
        leg[newest] = legs;
        time[newest] = now;
        if (glow > 0.002F) lit = now;
    }

    /** The flyer is somewhere else at once: what follows is not tied to what was. */
    public void tear() { legs++; }

    public void clear() {
        newest = -1;
        count = 0;
        lit = Double.NEGATIVE_INFINITY;
    }

    int count() { return count; }

    /** Index of the entry {@code back} ticks ago. */
    int at(int back) { return Math.floorMod(newest - back, LENGTH); }

    /** Nothing of it can be seen any more. */
    public boolean isDark(double now, float life) { return count == 0 || now - lit > life; }
}
