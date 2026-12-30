// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The whole sound of the machines, block by block: voices, the room around the listener, the room beyond the opening, comfort.
 * One thread calls {@link #render}, another one hands over frames; they share nothing else.
 */
public final class Mixer {
    private static final float SMALL = 1, LARGE = 2.7f;

    private final Voice[] voices = new Voice[Frame.VOICES + 32];
    private final Reverb small = new Reverb(SMALL), large = new Reverb(LARGE), beyond = new Reverb(1.6);
    private final Comfort comfort = new Comfort();
    private final float[] x = new float[Dsp.BLOCK], here = new float[Dsp.BLOCK], there = new float[Dsp.BLOCK], far = new float[Dsp.BLOCK];
    private final float[][] one = new float[8][];
    private final Frame.Room hereRoom = new Frame.Room(), thereRoom = new Frame.Room();
    private final float[] door = new float[Speakers.COUNT], doorGoal = new float[Speakers.COUNT];
    private static final float[] FULL = {1, 1, 1, 1, 1, 1, 1, 1};
    private final float[] smallFrom = new float[8], smallTo = new float[8], largeFrom = new float[8], largeTo = new float[8];
    private float blend = 0.5f, blendGoal = 0.5f, gain, gainGoal = 1;
    private boolean cut = true;

    private final AtomicReference<Frame> pending = new AtomicReference<>(), spare = new AtomicReference<>();
    private volatile int playing;
    private volatile float loudness = -70, reduction, sharpness;

    public Mixer() {
        for (int i = 0; i < voices.length; i++) voices[i] = new Voice();
        java.util.Arrays.fill(one, far);
    }

    /** An empty frame to fill. */
    public Frame frame() {
        Frame frame = spare.getAndSet(null);
        return (frame == null ? new Frame() : frame).clear();
    }

    public void submit(Frame frame) {
        Frame missed = pending.getAndSet(frame);
        if (missed != null) {
            if (missed.cut) frame.cut = true;
            spare.set(missed);
        }
    }

    public int playing() { return playing; }
    /** Slow loudness in LUFS before the comfort stage. */
    public float loudness() { return loudness; }
    public float reduction() { return reduction; }
    public float sharpness() { return sharpness; }

    private void take(Frame frame) {
        for (Voice voice : voices) if (voice.busy) voice.wanted = false;
        for (int i = 0; i < frame.count; i++) {
            Frame.Slot slot = frame.slots[i];
            Voice free = null, mine = null;
            for (Voice voice : voices) {
                if (voice.plays(slot)) { mine = voice; break; }
                if (!voice.busy && free == null) free = voice;
            }
            if (mine != null) mine.aim(slot);
            else if (free != null) free.start(slot);
        }
        for (Voice voice : voices) if (voice.busy && !voice.wanted) voice.release();
        hereRoom.set(frame.here);
        thereRoom.set(frame.there);
        for (int s = 0; s < doorGoal.length; s++) doorGoal[s] = (float) Math.sqrt(frame.door[s]);
        blendGoal = (float) Dsp.smooth((Math.log(Math.max(1, frame.here.size)) - Math.log(3)) / (Math.log(14) - Math.log(3)));
        gainGoal = frame.gain;
        cut |= frame.cut;
    }

    /** Fills one block for every loudspeaker. */
    public void render(float[][] speakers) {
        Frame frame = pending.getAndSet(null);
        if (frame != null) {
            take(frame);
            spare.set(frame);
        }
        for (float[] speaker : speakers) java.util.Arrays.fill(speaker, 0);
        java.util.Arrays.fill(here, 0);
        java.util.Arrays.fill(there, 0);
        java.util.Arrays.fill(far, 0);
        int count = 0;
        for (Voice voice : voices)
            if (voice.busy) {
                voice.render(x, speakers, here, there, cut);
                if (!voice.finished()) count++;
            }
        playing = count;

        float glide = cut ? 1 : Dsp.glide(0.35);
        if (cut) { small.clear(); large.clear(); beyond.clear(); }
        small.set(hereRoom.decay, glide);
        large.set(hereRoom.decay, glide);
        beyond.set(thereRoom.decay, glide);
        float before = blend;
        blend += (blendGoal - blend) * glide;
        java.util.Arrays.fill(smallFrom, (float) Math.cos(before * Math.PI / 2));
        java.util.Arrays.fill(smallTo, (float) Math.cos(blend * Math.PI / 2));
        java.util.Arrays.fill(largeFrom, (float) Math.sin(before * Math.PI / 2));
        java.util.Arrays.fill(largeTo, (float) Math.sin(blend * Math.PI / 2));
        small.render(here, 1, speakers, smallFrom, smallTo);
        large.render(here, 1, speakers, largeFrom, largeTo);
        beyond.render(there, 1, one, FULL, FULL);
        for (int s = 0; s < Speakers.COUNT; s++) {
            float a = door[s], b = door[s] += (doorGoal[s] - a) * glide;
            if (Math.max(a, b) < 1e-5f) continue;
            for (int i = 0; i < Dsp.BLOCK; i++) speakers[s][i] += far[i] * (a + (b - a) * i / Dsp.BLOCK);
        }
        gain += (gainGoal - gain) * Dsp.glide(0.15);
        comfort.run(speakers, gain);
        loudness = (float) comfort.loudness;
        reduction = (float) comfort.reduction();
        sharpness = (float) comfort.cut();
        cut = false;
    }
}
