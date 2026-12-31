// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/** A second-order filter (transposed direct form II, coefficients of the RBJ cookbook). */
final class Biquad {
    private float b0 = 1, b1, b2, a1, a2, z1, z2;

    private Biquad set(double b0, double b1, double b2, double a0, double a1, double a2) {
        this.b0 = (float) (b0 / a0); this.b1 = (float) (b1 / a0); this.b2 = (float) (b2 / a0);
        this.a1 = (float) (a1 / a0); this.a2 = (float) (a2 / a0);
        return this;
    }

    Biquad peak(double hz, double q, double db, double rate) {
        double a = Math.pow(10, db / 40), w = 2 * Math.PI * hz / rate, s = Math.sin(w) / (2 * q), c = -2 * Math.cos(w);
        return set(1 + s * a, c, 1 - s * a, 1 + s / a, c, 1 - s / a);
    }

    Biquad highShelf(double hz, double q, double db, double rate) {
        double a = Math.pow(10, db / 40), w = 2 * Math.PI * hz / rate, c = Math.cos(w), r = 2 * Math.sqrt(a) * Math.sin(w) / (2 * q);
        return set(a * (a + 1 + (a - 1) * c + r), -2 * a * (a - 1 + (a + 1) * c), a * (a + 1 + (a - 1) * c - r),
            a + 1 - (a - 1) * c + r, 2 * (a - 1 - (a + 1) * c), a + 1 - (a - 1) * c - r);
    }

    Biquad highPass(double hz, double q, double rate) {
        double w = 2 * Math.PI * hz / rate, c = Math.cos(w), s = Math.sin(w) / (2 * q);
        return set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + s, -2 * c, 1 - s);
    }

    Biquad lowPass(double hz, double q, double rate) {
        double w = 2 * Math.PI * hz / rate, c = Math.cos(w), s = Math.sin(w) / (2 * q);
        return set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + s, -2 * c, 1 - s);
    }

    Biquad bandPass(double hz, double q, double rate) {
        double w = 2 * Math.PI * hz / rate, s = Math.sin(w) / (2 * q);
        return set(s, 0, -s, 1 + s, -2 * Math.cos(w), 1 - s);
    }

    void clear() { z1 = z2 = 0; }

    float next(float x) {
        float y = b0 * x + z1;
        z1 = b1 * x - a1 * y + z2;
        z2 = b2 * x - a2 * y;
        return y;
    }

    void run(float[] x, int n) {
        float z1 = this.z1, z2 = this.z2;
        for (int i = 0; i < n; i++) {
            float in = x[i] + 1e-20f, y = b0 * in + z1;
            z1 = b1 * in - a1 * y + z2;
            z2 = b2 * in - a2 * y;
            x[i] = y;
        }
        this.z1 = z1; this.z2 = z2;
    }
}
