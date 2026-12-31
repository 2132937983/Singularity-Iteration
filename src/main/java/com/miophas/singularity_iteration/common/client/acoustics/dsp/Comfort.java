// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * Keeps a day beside the machines bearable. A ceiling for the loudness of the whole bus (a second hall does not make it twice as
 * loud) and a cut around 3 kHz when that range stands out for seconds. For the plant neither works in the rhythm of the
 * machines, so nothing pumps; for a battle the hand is quicker and comes in later.
 */
final class Comfort {
    /** Loudness in LUFS from which the bus grows more slowly. A single machine at arm's length is at -23. */
    final double knee;
    /** Share of the excess that is taken away; seconds up and down of the measured loudness and of the gain. */
    private final double slope, up, down, hand;
    private static final double SHARP = 0.14, MOST_CUT = 7;

    private final Biquad[] shelf = new Biquad[Speakers.COUNT], high = new Biquad[Speakers.COUNT], harsh = new Biquad[Speakers.COUNT], cut = new Biquad[Speakers.COUNT];
    private double slow = 1e-9, slowHarsh = 1e-10, cutDb, shownCut;
    private float gain = 1;
    double loudness = -70;

    Comfort(double knee, double slope, double up, double down, double hand) {
        this.knee = knee;
        this.slope = slope;
        this.up = up;
        this.down = down;
        this.hand = hand;
        for (int s = 0; s < Speakers.COUNT; s++) {
            shelf[s] = new Biquad().highShelf(1682, 0.7072, 4, Dsp.RATE);
            high[s] = new Biquad().highPass(38.1, 0.5003, Dsp.RATE);
            harsh[s] = new Biquad().bandPass(3200, 1.05, Dsp.RATE);
            cut[s] = new Biquad();
        }
    }

    static Comfort plant() { return new Comfort(-23, 0.7, 1.5, 6, 0.8); }
    /** Twenty weapons may be loud for a moment, not for a minute. */
    static Comfort battle() { return new Comfort(-15, 0.6, 0.4, 2.5, 0.25); }

    double reduction() { return -Dsp.db(gain); }
    double cut() { return cutDb; }

    /** Changes the block in place; the volume goes from {@code from} to {@code to}. */
    void run(float[][] speakers, float from, float to) {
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
        slow += (power - slow) * Dsp.glide(power > slow ? up : down);
        slowHarsh += (sharp - slowHarsh) * Dsp.glide(3);
        loudness = -0.691 + Dsp.powerDb(slow);

        float goal = Dsp.gain(-Math.max(0, loudness - knee) * slope), next = gain + (goal - gain) * Dsp.glide(hand);
        // Quiet scenes may be bright: the ear only tires at a level.
        double share = slowHarsh / Math.max(1e-12, slow), wish = loudness < -34 ? 0 : Math.clamp(12 * Math.log10(share / SHARP), 0, MOST_CUT);
        cutDb += (wish - cutDb) * Dsp.glide(1.5);
        if (Math.abs(cutDb - shownCut) > 0.1) {
            shownCut = cutDb;
            for (Biquad filter : cut) filter.peak(3200, 0.8, -shownCut, Dsp.RATE);
        }
        from *= gain;
        to *= next;
        for (int s = 0; s < Speakers.COUNT; s++) {
            float[] now = speakers[s];
            if (shownCut > 0.1) cut[s].run(now, Dsp.BLOCK);
            for (int i = 0; i < Dsp.BLOCK; i++) now[i] *= from + (to - from) * i / Dsp.BLOCK;
        }
        gain = next;
    }
}
