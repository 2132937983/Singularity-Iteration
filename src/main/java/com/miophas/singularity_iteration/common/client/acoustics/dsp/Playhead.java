// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * Reads a recording at any speed. In a loop it wanders: now and then it goes on at another place that sounds the same
 * ({@link SampleAnalysis.Jump}), so a loop of ten seconds never comes back in the same order. Where the recording gives no such
 * place, it simply repeats.
 */
final class Playhead {
    /** Length of the cross fade of a jump. Short enough to keep a stroke sharp, long enough for a hum. */
    private static final int FADE = 1440;
    private static final float FULL = 1f / 32768;

    private Sample sample;
    private double at, old;
    private int fading;
    private float match;
    private long luck;
    private double travelled, wait;
    boolean ended;

    /** {@code phase} 0..1 is the starting place in the recording. */
    void start(Sample sample, double phase, long seed) {
        this.sample = sample;
        luck = Dsp.mix(seed) | 1;
        at = sample.loop ? (phase - Math.floor(phase)) * sample.length : 0;
        fading = 0;
        ended = false;
        rest();
    }

    /** The next jump comes after 0.6 to 1.6 lengths of the recording. */
    private void rest() {
        luck = Dsp.mix(luck + 0x9e3779b97f4a7c15L);
        travelled = 0;
        wait = sample.length * (0.6 + ((luck >>> 20) & 1023) / 1023.);
    }

    double phase() { return sample == null ? 0 : at / sample.length; }

    /** Reads {@code n} samples; {@code rate} goes in a straight line from {@code from} to {@code to} (1 = as recorded). */
    void read(float[] out, int n, double from, double to) {
        double base = sample.rate / (double) Dsp.RATE, step = from * base, grow = (to - from) * base / n;
        int length = sample.length;
        short[] data = sample.data;
        if (sample.loop && fading == 0 && travelled > wait) jump(step * n);
        float level = sample.level;
        for (int i = 0; i < n; i++) {
            if (at >= length) {
                if (!sample.loop) {
                    ended = true;
                    java.util.Arrays.fill(out, i, n, 0);
                    return;
                }
                at -= length;
            }
            float y = value(data, at);
            if (fading > 0) {
                float x = (FADE - fading + 0.5f) / FADE;
                // Equal in amplitude for equal waves, equal in power for unrelated ones.
                float in = x + (1 - match) * ((float) Math.sin(x * Math.PI / 2) - x), away = 1 - x + (1 - match) * ((float) Math.cos(x * Math.PI / 2) - 1 + x);
                if (old >= length) old -= length;
                y = y * in + value(data, old) * away;
                old += step;
                fading--;
            }
            out[i] = y * level;
            at += step;
            travelled += step;
            step += grow;
        }
    }

    private void jump(double reach) {
        for (SampleAnalysis.Jump jump : sample.info.jumps()) {
            double ahead = jump.from() - at;
            if (ahead < 0 || ahead >= reach) continue;
            luck = Dsp.mix(luck + 0x9e3779b97f4a7c15L);
            if ((luck & 3) == 0) continue;
            old = at;
            // Land so that both heads pass their marks at the same moment.
            at = jump.to() - ahead;
            if (at < 0) at += sample.length;
            match = Math.max(0, jump.match());
            fading = FADE;
            rest();
            return;
        }
    }

    /** Four-point Hermite interpolation. */
    private static float value(short[] data, double at) {
        int i = (int) at;
        float t = (float) (at - i);
        float a = data[i], b = data[i + 1], c = data[i + 2], d = data[i + 3];
        float k1 = 0.5f * (c - a), k2 = a - 2.5f * b + 2 * c - 0.5f * d, k3 = 0.5f * (d - a) + 1.5f * (b - c);
        return (((k3 * t + k2) * t + k1) * t + b) * FULL;
    }
}
