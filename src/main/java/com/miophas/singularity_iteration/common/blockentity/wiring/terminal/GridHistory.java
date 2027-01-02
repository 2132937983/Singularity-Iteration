// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.wiring.terminal;

import java.util.Arrays;

/**
 * 0.1.11.474: the last two hours of a network, a point a minute: each is the mean of the seconds that were measured in it.
 * Time in which the terminal was not loaded is no point; it does not show as a line at zero.
 */
public final class GridHistory {
    /** Points (minutes of game time). */
    public static final int POINTS = 120;
    private static final int SECONDS = 60;

    /** The oldest first; only the last {@link #count} are measured. */
    public final float[] generation = new float[POINTS], consumption = new float[POINTS], charge = new float[POINTS];
    public int count;
    private double made, used, full;
    private int seconds;

    /** One measured second. Returns true when it completed a point. */
    public boolean add(double generated, double consumed, double charged) {
        made += generated; used += consumed; full += charged;
        if (++seconds < SECONDS) return false;
        shift(generation, (float) (made / seconds));
        shift(consumption, (float) (used / seconds));
        shift(charge, (float) (full / seconds));
        count = Math.min(POINTS, count + 1);
        made = used = full = 0;
        seconds = 0;
        return true;
    }

    private static void shift(float[] line, float value) {
        System.arraycopy(line, 1, line, 0, line.length - 1);
        line[line.length - 1] = value;
    }

    /**
     * The most EU that the storage had to give in one stretch: the deepest fall of the sum of generation less consumption. That
     * much must be stored for the same hours to pass without a gap, whatever the storage holds now.
     */
    public double deepest() {
        double level = 0, high = 0, fall = 0;
        for (int i = POINTS - count; i < POINTS; i++) {
            level += ((double) generation[i] - consumption[i]) * SECONDS * 20;
            high = Math.max(high, level);
            fall = Math.max(fall, high - level);
        }
        return fall;
    }

    public void clear() {
        Arrays.fill(generation, 0); Arrays.fill(consumption, 0); Arrays.fill(charge, 0);
        count = seconds = 0;
        made = used = full = 0;
    }

    public void copyTo(GridHistory other) {
        System.arraycopy(generation, 0, other.generation, 0, POINTS);
        System.arraycopy(consumption, 0, other.consumption, 0, POINTS);
        System.arraycopy(charge, 0, other.charge, 0, POINTS);
        other.count = count;
    }

    /** The measured points as whole numbers, for a save. */
    public int[] save() {
        int[] out = new int[count * 3];
        for (int i = 0; i < count; i++) {
            int at = POINTS - count + i;
            out[i * 3] = Float.floatToIntBits(generation[at]);
            out[i * 3 + 1] = Float.floatToIntBits(consumption[at]);
            out[i * 3 + 2] = Float.floatToIntBits(charge[at]);
        }
        return out;
    }

    public void load(int[] saved) {
        clear();
        count = Math.min(POINTS, saved.length / 3);
        int skip = saved.length / 3 - count;
        for (int i = 0; i < count; i++) {
            int at = POINTS - count + i, from = (skip + i) * 3;
            generation[at] = finite(saved[from]);
            consumption[at] = finite(saved[from + 1]);
            charge[at] = Math.clamp(finite(saved[from + 2]), 0F, 1F);
        }
    }

    private static float finite(int bits) {
        float value = Float.intBitsToFloat(bits);
        return Float.isFinite(value) && value > 0 ? value : 0;
    }
}
