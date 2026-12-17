// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import java.util.function.IntUnaryOperator;

/**
 * 0.1.11.19: a strip-chart recorder for the generator screens: {@link #SAMPLES} samples, one every {@link #EVERY}
 * ticks (12 seconds in all). A sample is a value times 4 plus a two-bit mark (0 none; the machines say what 1 and 2
 * mean). Not saved: a reloaded machine starts a new chart.
 */
public final class Recorder {
    public static final int SAMPLES = 48, EVERY = 5;
    private final int[] samples = new int[SAMPLES];
    private int head, mark;
    private double sum;
    private int count;

    /** Adds a value for this tick; every {@link #EVERY} ticks the mean of them is written with the strongest mark. */
    public void tick(long gameTime, double value) {
        sum += value;
        count++;
        if (gameTime % EVERY != 0) return;
        int v = (int) Math.max(0, Math.min(Integer.MAX_VALUE / 4 - 1, Math.round(sum / Math.max(1, count))));
        samples[head] = v * 4 + mark;
        head = (head + 1) % SAMPLES;
        sum = 0;
        count = 0;
        mark = 0;
    }

    public void mark(int m) { mark = Math.max(mark, m & 3); }

    /** Sample {@code i} counted from the oldest. */
    public int get(int i) { return samples[(head + i) % SAMPLES]; }

    /** All samples, the oldest first. */
    public int[] samples() {
        int[] all = new int[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) all[i] = get(i);
        return all;
    }

    /** Two records of one byte a sample for a menu, two samples of both an int. */
    public static int[] pack(byte[] a, byte[] b) {
        int[] packed = new int[a.length / 2];
        for (int i = 0; i < packed.length; i++)
            packed[i] = a[2 * i] & 0xFF | (b[2 * i] & 0xFF) << 8 | (a[2 * i + 1] & 0xFF) << 16 | (b[2 * i + 1] & 0xFF) << 24;
        return packed;
    }

    /** One of the records (0 or 1) back from {@link #pack}, 0..255 a sample. */
    public static int[] unpack(IntUnaryOperator packed, int samples, int record) {
        int[] one = new int[samples];
        for (int i = 0; i < samples; i++) one[i] = packed.applyAsInt(i / 2) >>> i % 2 * 16 + record * 8 & 0xFF;
        return one;
    }

    public static int value(int sample) { return sample >>> 2; }
    public static int markOf(int sample) { return sample & 3; }
}
