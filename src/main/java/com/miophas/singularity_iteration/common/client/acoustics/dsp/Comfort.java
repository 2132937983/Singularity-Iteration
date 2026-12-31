// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * Keeps a day beside the machines bearable. Three slow hands and a fast one: a ceiling for the loudness of the whole plant (a
 * second hall does not make it twice as loud), a cut around 3 kHz when that range stands out for seconds, and a limiter that
 * sees one block ahead. None of them works in the rhythm of the machines, so nothing pumps.
 */
final class Comfort {
    /** Loudness in LUFS from which the plant grows more slowly. A single machine at arm's length is at -23. */
    static final double KNEE = -23, SLOPE = 0.7;
    private static final double SHARP = 0.14, MOST_CUT = 7;

    private final Biquad[] shelf = new Biquad[Speakers.COUNT], high = new Biquad[Speakers.COUNT], harsh = new Biquad[Speakers.COUNT], cut = new Biquad[Speakers.COUNT];
    private final float[][] late = new float[Speakers.COUNT][Dsp.BLOCK];
    private double slow = 1e-9, slowHarsh = 1e-10, cutDb, shownCut;
    private float gain = 1, volumeBefore = 1, limit = 1, nextLimit = 1;
    double loudness = -70;

    Comfort() {
        for (int s = 0; s < Speakers.COUNT; s++) {
            shelf[s] = new Biquad().highShelf(1682, 0.7072, 4, Dsp.RATE);
            high[s] = new Biquad().highPass(38.1, 0.5003, Dsp.RATE);
            harsh[s] = new Biquad().bandPass(3200, 1.05, Dsp.RATE);
            cut[s] = new Biquad();
        }
    }

    double reduction() { return -Dsp.db(gain); }
    double cut() { return cutDb; }

    /** Changes the block in place; it comes out one block later. */
    void run(float[][] speakers, float volume) {
        double power = 0, sharp = 0;
        for (int s = 0; s < Speakers.COUNT; s++) {
            Biquad a = shelf[s], b = high[s], c = harsh[s];
            for (float x : speakers[s]) {
                float y = b.next(a.next(x + 1e-20f)), h = c.next(y);
                power += y * y;
                sharp += h * h;
            }
        }
        power /= Dsp.BLOCK;
        sharp /= Dsp.BLOCK;
        slow += (power - slow) * Dsp.glide(power > slow ? 1.5 : 6);
        slowHarsh += (sharp - slowHarsh) * Dsp.glide(3);
        loudness = -0.691 + Dsp.powerDb(slow);

        double over = Math.max(0, loudness - KNEE) * SLOPE;
        float goal = Dsp.gain(-over), next = gain + (goal - gain) * Dsp.glide(0.8);
        // Quiet scenes may be bright: the ear only tires at a level.
        double share = slowHarsh / Math.max(1e-12, slow), wish = loudness < -34 ? 0 : Math.clamp(12 * Math.log10(share / SHARP), 0, MOST_CUT);
        cutDb += (wish - cutDb) * Dsp.glide(1.5);
        if (Math.abs(cutDb - shownCut) > 0.1) {
            shownCut = cutDb;
            for (Biquad filter : cut) filter.peak(3200, 0.8, -shownCut, Dsp.RATE);
        }
        float peak = 0;
        for (int i = 0; i < Dsp.BLOCK; i++) {
            float sum = 0;
            for (int s = 0; s < Speakers.COUNT; s++) sum += speakers[s][i];
            peak = Math.max(peak, Math.abs(sum));
        }
        float from = gain * volumeBefore, to = next * volume;
        peak *= Math.max(from, to);
        float need = peak > 0.89f ? 0.89f / peak : 1;
        // The block that leaves now must already be on its way down when the next one is loud.
        float leave = Math.min(nextLimit, need), last = limit;
        limit = leave < last ? leave : last + (leave - last) * Dsp.glide(0.3);
        nextLimit = need;
        for (int s = 0; s < Speakers.COUNT; s++) {
            float[] now = speakers[s], held = late[s];
            if (shownCut > 0.1) cut[s].run(now, Dsp.BLOCK);
            for (int i = 0; i < Dsp.BLOCK; i++) {
                float t = i / (float) Dsp.BLOCK, x = now[i] * (from + (to - from) * t);
                now[i] = Math.clamp(held[i] * (last + (limit - last) * t), -1f, 1f);
                held[i] = x;
            }
        }
        gain = next;
        volumeBefore = volume;
    }
}
