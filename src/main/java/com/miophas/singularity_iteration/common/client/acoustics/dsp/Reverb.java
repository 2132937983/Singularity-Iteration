// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * A feedback delay network of eight lines with a reverberation time per band. Its output has the same power as its input,
 * whatever the times are: how loud a room answers is decided by the room model, not here.
 */
final class Reverb {
    private static final int LINES = 8;
    private static final float LOW = Dsp.pole(Dsp.LOW_HZ, Dsp.RATE), HIGH = Dsp.pole(Dsp.HIGH_HZ, Dsp.RATE);
    private final float[][] lines = new float[LINES][];
    private final int[] at = new int[LINES];
    private final float[] low = new float[LINES], top = new float[LINES];
    private final float[][] pass = new float[LINES][Dsp.BANDS];
    private final float[] enter = new float[Dsp.BANDS], decay = new float[Dsp.BANDS];
    private final double mean;
    private float inLow, inTop;

    Reverb(double scale) {
        int[] primes = {601, 787, 929, 1093, 1259, 1433, 1609, 1801};
        double sum = 0;
        for (int i = 0; i < LINES; i++) {
            lines[i] = new float[(int) (primes[i] * scale) | 1];
            sum += lines[i].length;
        }
        mean = sum / LINES;
        set(new float[] {0.6f, 0.6f, 0.5f}, 1);
    }

    /** Moves the reverberation times towards {@code seconds}. */
    void set(float[] seconds, float glide) {
        for (int b = 0; b < Dsp.BANDS; b++) {
            decay[b] += (Math.clamp(seconds[b], 0.08f, 8f) - decay[b]) * glide;
            for (int i = 0; i < LINES; i++) pass[i][b] = (float) Math.pow(10, -3. * lines[i].length / (decay[b] * Dsp.RATE));
            double kept = Math.pow(10, -6 * mean / (decay[b] * Dsp.RATE));
            enter[b] = (float) Math.sqrt((1 - kept) / LINES);
        }
    }

    void clear() {
        for (float[] line : lines) java.util.Arrays.fill(line, 0);
        java.util.Arrays.fill(low, 0);
        java.util.Arrays.fill(top, 0);
        inLow = inTop = 0;
    }

    private final float[] x = new float[LINES];

    /** Adds the answer of the room to {@code out}, line {@code i} with the gain {@code from[i]} to {@code to[i]}. */
    void render(float[] in, float entry, float[][] out, float[] from, float[] to) {
        float[] x = this.x;
        for (int n = 0; n < Dsp.BLOCK; n++) {
            float v = in[n] * entry + 1e-18f;
            inLow += LOW * (v - inLow);
            inTop += HIGH * (v - inTop);
            float feed = inLow * enter[0] + (inTop - inLow) * enter[1] + (v - inTop) * enter[2];
            float t = n / (float) Dsp.BLOCK;
            for (int i = 0; i < LINES; i++) {
                float y = lines[i][at[i]];
                low[i] += LOW * (y - low[i]);
                top[i] += HIGH * (y - top[i]);
                x[i] = low[i] * pass[i][0] + (top[i] - low[i]) * pass[i][1] + (y - top[i]) * pass[i][2];
                out[i][n] += y * (from[i] + (to[i] - from[i]) * t);
            }
            for (int half = 1; half < LINES; half *= 2)   // Hadamard: every line feeds every other
                for (int i = 0; i < LINES; i++)
                    if ((i & half) == 0) {
                        float a = x[i], b = x[i + half];
                        x[i] = a + b;
                        x[i + half] = a - b;
                    }
            for (int i = 0; i < LINES; i++) {
                float[] line = lines[i];
                line[at[i]] = x[i] * 0.35355339f + ((i & 1) == 0 ? feed : -feed);
                if (++at[i] == line.length) at[i] = 0;
            }
        }
    }
}
