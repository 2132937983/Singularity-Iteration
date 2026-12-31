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
    private final float[] x = new float[Dsp.BLOCK], y = new float[Dsp.BLOCK], gain = new float[BUSES];
    private final boolean[] busy = new boolean[BUSES];
    /** Set before the first block. */
    public Direct direct;

    /** Scores that may be performed at the same time at most. */
    public static final int LIVE_SCORES = 32;
    private static final int FEWEST = 0;
    private final Synth[] free = new Synth[LIVE_SCORES];
    private int left = LIVE_SCORES;
    private volatile int allowed = LIVE_SCORES;
    /** Share of real time one block takes, and seconds since the last change of {@link #allowed}. */
    private volatile double cost;
    private double since;
    /** Whether a slow computer gets fewer performances. Off, the result does not depend on the computer. */
    public boolean adaptive = true;

    private final AtomicReference<Frame> pending = new AtomicReference<>(), spare = new AtomicReference<>();
    private volatile int playing;

    public Mixer() {
        for (int i = 0; i < voices.length; i++) voices[i] = new Voice();
        for (int i = 0; i < free.length; i++) free[i] = new Synth();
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
    /** Scores performed now, and how many may be. */
    public int performing() { return LIVE_SCORES - left; }
    public int allowed() { return allowed; }
    /** Share of one processor this mixer uses, 0..1. */
    public double cost() { return cost; }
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
            boolean live = slot.live && slot.sample.score != null && (mine != null && mine.live || performing() < allowed);
            if (mine != null) {
                mine.live = live;
                if (live && mine.synth == null && left > 0) mine.perform(this.free[--left]);
                mine.aim(slot);
            } else if (free != null) {
                mine = free;
                mine.live = live;
                if (live && left > 0) mine.synth = this.free[--left];
                mine.start(slot);
            }
            if (mine != null) mine.wet = away;
        }
        if (direct != null) direct.done();
        for (Voice voice : voices) if (voice.busy && !voice.wanted) voice.release();
        System.arraycopy(frame.gain, 0, gain, 0, BUSES);
        rooms.set(frame);
    }

    /** Fills one block for every loudspeaker. */
    public void render(float[][] speakers) {
        long from = adaptive ? System.nanoTime() : 0;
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
                voice.render(x, y, bus.speakers, bus.here, bus.there, rooms.cut);
                if (voice.synth != null && (!voice.busy || !voice.live && voice.idle())) {
                    free[left++] = voice.synth;
                    voice.synth = null;
                }
                if (voice.finished()) continue;
                count++;
                busy[voice.bus] = true;
            }
        playing = count;
        rooms.step();
        for (int b = 0; b < BUSES; b++) buses[b].finish(rooms, gain[b], busy[b], speakers);
        limiter.run(speakers);
        rooms.cut = false;
        if (adaptive) measure((System.nanoTime() - from) * 1e-9 * Dsp.RATE / Dsp.BLOCK);
    }

    /**
     * Keeps the whole mixer below a quarter of one processor: whoever loses his performance goes on as a loop. It takes four away
     * and gives them back one by one while there is room, so a moment of trouble leaves nothing behind.
     */
    void measure(double now) {
        cost += (Math.min(now, 2) - cost) * 0.01;
        if ((since += Dsp.BLOCK / (double) Dsp.RATE) < 1) return;
        if (cost > 0.25 && allowed > FEWEST) {
            if (since < 3) return;      // the last step has to show first
            allowed = Math.max(FEWEST, Math.min(allowed, performing()) - 4);
        } else if (cost < 0.2 && allowed < LIVE_SCORES) allowed++;
        else return;
        since = 0;
        if (performing() <= allowed) return;
        int over = performing() - allowed;
        for (int i = voices.length - 1; i >= 0 && over > 0; i--) if (voices[i].busy && voices[i].live) { voices[i].live = false; over--; }
    }
}
