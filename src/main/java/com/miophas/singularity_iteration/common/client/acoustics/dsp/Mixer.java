// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The whole sound of the mod, block by block: voices, the room around the listener, the room beyond the opening, comfort.
 * One thread calls {@link #render}, another one hands over frames; they share nothing else.
 */
public final class Mixer {
    /** The machines, and everything else: bodies in flight, weapons, tools, the radio. */
    public static final int PLANT = 0, LIVE = 1, BUSES = 2;

    /**
     * A way to the sound device that is shorter than the buffers of this mixer. It plays the dry part of a single sound; the
     * rooms still answer here.
     */
    public interface Direct {
        /** Called for each single sound in every new frame. True when the dry part is taken care of. */
        boolean plays(Frame.Slot slot);
        /** All single sounds of this frame have been named. */
        void done();
    }

    /** The rooms and the opening as all buses hear them in this block. */
    static final class Rooms {
        final Frame.Room here = new Frame.Room(), there = new Frame.Room();
        final float[] door = new float[Speakers.COUNT], doorFrom = new float[Speakers.COUNT], doorGoal = new float[Speakers.COUNT];
        final float[] smallFrom = new float[8], smallTo = new float[8], largeFrom = new float[8], largeTo = new float[8];
        float blend = 0.5f, blendGoal = 0.5f, glide;
        boolean cut = true;

        void set(Frame frame) {
            here.set(frame.here);
            there.set(frame.there);
            for (int s = 0; s < doorGoal.length; s++) doorGoal[s] = (float) Math.sqrt(frame.door[s]);
            blendGoal = (float) Dsp.smooth((Math.log(Math.max(1, frame.here.size)) - Math.log(3)) / (Math.log(14) - Math.log(3)));
            cut |= frame.cut;
        }

        void step() {
            glide = cut ? 1 : Dsp.glide(0.35);
            java.util.Arrays.fill(smallFrom, (float) Math.cos(blend * Math.PI / 2));
            java.util.Arrays.fill(largeFrom, (float) Math.sin(blend * Math.PI / 2));
            blend += (blendGoal - blend) * glide;
            java.util.Arrays.fill(smallTo, (float) Math.cos(blend * Math.PI / 2));
            java.util.Arrays.fill(largeTo, (float) Math.sin(blend * Math.PI / 2));
            for (int s = 0; s < door.length; s++) {
                doorFrom[s] = door[s];
                door[s] += (doorGoal[s] - door[s]) * glide;
            }
        }
    }

    private final Voice[] voices = new Voice[Frame.VOICES + 40];
    private final Bus[] buses = {new Bus(Comfort.plant()), new Bus(Comfort.battle())};
    private final Limiter limiter = new Limiter();
    private final Rooms rooms = new Rooms();
    private final float[] x = new float[Dsp.BLOCK], gain = new float[BUSES];
    private final boolean[] busy = new boolean[BUSES];
    /** Set before the first block. */
    public Direct direct;

    private final AtomicReference<Frame> pending = new AtomicReference<>(), spare = new AtomicReference<>();
    private volatile int playing;

    public Mixer() { for (int i = 0; i < voices.length; i++) voices[i] = new Voice(); }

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
    /** Slow loudness of a bus in LUFS before the comfort stage. */
    public float loudness(int bus) { return (float) buses[bus].comfort.loudness; }
    /** How loud it is around the listener, in LUFS. */
    public float around() { return (float) Dsp.powerDb(Dsp.fromDb(loudness(PLANT) - reduction(PLANT)) + Dsp.fromDb(loudness(LIVE) - reduction(LIVE))); }
    public float reduction(int bus) { return (float) buses[bus].comfort.reduction(); }
    public float sharpness() { return (float) buses[PLANT].comfort.cut(); }

    private void take(Frame frame) {
        for (Voice voice : voices) if (voice.busy) voice.wanted = false;
        for (int i = 0; i < frame.count; i++) {
            Frame.Slot slot = frame.slots[i];
            if (frame.gain[slot.bus] <= 0) continue;     // muted: it costs nothing, and the radio does not speak up against it
            Voice free = null, mine = null;
            for (Voice voice : voices) {
                if (voice.plays(slot)) { mine = voice; break; }
                if (!voice.busy && free == null) free = voice;
            }
            // What the mixer has begun it plays to the end: a source that becomes free would start it again.
            boolean away = slot.shot && direct != null && (mine == null || mine.wet) && direct.plays(slot);
            if (mine != null) mine.aim(slot);
            else if (free != null) (mine = free).start(slot);
            if (mine != null) mine.wet = away;
        }
        if (direct != null) direct.done();
        for (Voice voice : voices) if (voice.busy && !voice.wanted) voice.release();
        System.arraycopy(frame.gain, 0, gain, 0, BUSES);
        rooms.set(frame);
    }

    /** Fills one block for every loudspeaker. */
    public void render(float[][] speakers) {
        Frame frame = pending.getAndSet(null);
        if (frame != null) {
            take(frame);
            spare.set(frame);
        }
        for (float[] speaker : speakers) java.util.Arrays.fill(speaker, 0);
        for (Bus bus : buses) bus.begin();
        java.util.Arrays.fill(busy, false);
        int count = 0;
        for (Voice voice : voices)
            if (voice.busy) {
                Bus bus = buses[voice.bus];
                voice.render(x, bus.speakers, bus.here, bus.there, rooms.cut);
                if (voice.finished()) continue;
                count++;
                busy[voice.bus] = true;
            }
        playing = count;
        rooms.step();
        for (int b = 0; b < BUSES; b++) buses[b].finish(rooms, gain[b], busy[b], speakers);
        limiter.run(speakers);
        rooms.cut = false;
    }
}
