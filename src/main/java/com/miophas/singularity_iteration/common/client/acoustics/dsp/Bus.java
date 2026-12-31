// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * 0.1.11.451: one group of voices with its own answer of the rooms and its own hand on the volume. The plant and the rest are kept
 * apart, so a shot does not make the machines pump and a loud hall does not turn a voice on the radio down.
 */
final class Bus {
    /** Seconds after which the longest hall is silent again. */
    private static final double TAIL = 5;
    private static final float[] FULL = {1, 1, 1, 1, 1, 1, 1, 1};

    final float[][] speakers = new float[Speakers.COUNT][Dsp.BLOCK];
    final float[] here = new float[Dsp.BLOCK], there = new float[Dsp.BLOCK];
    final Comfort comfort;
    private final Reverb small = new Reverb(1), large = new Reverb(2.7), beyond = new Reverb(1.6);
    private final float[] far = new float[Dsp.BLOCK];
    private final float[][] one = new float[8][];
    private float gain;
    private double quiet = TAIL;

    Bus(Comfort comfort) {
        this.comfort = comfort;
        java.util.Arrays.fill(one, far);
    }

    void begin() {
        for (float[] speaker : speakers) java.util.Arrays.fill(speaker, 0);
        java.util.Arrays.fill(here, 0);
        java.util.Arrays.fill(there, 0);
    }

    /** The answer of the rooms, comfort and volume; then the bus goes into {@code out}. */
    void finish(Mixer.Rooms rooms, float gainGoal, boolean busy, float[][] out) {
        quiet = busy ? 0 : quiet + Dsp.BLOCK / (double) Dsp.RATE;
        boolean muted = gainGoal <= 0 && gain < 1e-4f && !busy;
        if (rooms.cut || muted && quiet < TAIL) { small.clear(); large.clear(); beyond.clear(); }
        if (muted) quiet = TAIL;     // no room rings on for nobody
        small.set(rooms.here.decay, rooms.glide);
        large.set(rooms.here.decay, rooms.glide);
        beyond.set(rooms.there.decay, rooms.glide);
        if (quiet < TAIL) {
            small.render(here, 1, speakers, rooms.smallFrom, rooms.smallTo);
            large.render(here, 1, speakers, rooms.largeFrom, rooms.largeTo);
            java.util.Arrays.fill(far, 0);
            beyond.render(there, 1, one, FULL, FULL);
            for (int s = 0; s < Speakers.WORLD; s++) {
                float a = rooms.doorFrom[s], b = rooms.door[s];
                if (Math.max(a, b) < 1e-5f) continue;
                for (int i = 0; i < Dsp.BLOCK; i++) speakers[s][i] += far[i] * (a + (b - a) * i / Dsp.BLOCK);
            }
        }
        float before = gain;
        gain += (gainGoal - gain) * Dsp.glide(0.15);
        comfort.run(speakers, before, gain);
        for (int s = 0; s < Speakers.COUNT; s++)
            for (int i = 0; i < Dsp.BLOCK; i++) out[s][i] += speakers[s][i];
    }
}
