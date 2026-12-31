// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/** Radix-2 Fourier transform for the analysis of recordings. Never used while mixing. */
public final class Fft {
    private final int size;
    private final float[] cos, sin;
    private final int[] order;

    public Fft(int size) {
        if (Integer.bitCount(size) != 1) throw new IllegalArgumentException("size " + size);
        this.size = size;
        cos = new float[size / 2];
        sin = new float[size / 2];
        for (int i = 0; i < size / 2; i++) {
            cos[i] = (float) Math.cos(2 * Math.PI * i / size);
            sin[i] = (float) -Math.sin(2 * Math.PI * i / size);
        }
        order = new int[size];
        int bits = Integer.numberOfTrailingZeros(size);
        for (int i = 0; i < size; i++) order[i] = Integer.reverse(i) >>> (32 - bits);
    }

    public void transform(float[] re, float[] im) {
        for (int i = 0; i < size; i++) {
            int j = order[i];
            if (j <= i) continue;
            float t = re[i]; re[i] = re[j]; re[j] = t;
            t = im[i]; im[i] = im[j]; im[j] = t;
        }
        for (int half = 1; half < size; half *= 2) {
            int step = size / (2 * half);
            for (int from = 0; from < size; from += 2 * half) {
                for (int i = 0; i < half; i++) {
                    int a = from + i, b = a + half;
                    float c = cos[i * step], s = sin[i * step];
                    float xr = re[b] * c - im[b] * s, xi = re[b] * s + im[b] * c;
                    re[b] = re[a] - xr; im[b] = im[a] - xi;
                    re[a] += xr; im[a] += xi;
                }
            }
        }
    }

    /** Power spectrum (size / 2 bins) of {@code size} samples from {@code from}, with a Hann window; the signal wraps around. */
    public void power(float[] signal, int from, float[] re, float[] im, float[] out) {
        for (int i = 0; i < size; i++) {
            re[i] = signal[Math.floorMod(from + i, signal.length)] * (0.5f - 0.5f * cos(i));
            im[i] = 0;
        }
        transform(re, im);
        for (int i = 0; i < size / 2; i++) out[i] = re[i] * re[i] + im[i] * im[i];
    }

    private float cos(int i) { return i < size / 2 ? cos[i] : -cos[i - size / 2]; }
}
