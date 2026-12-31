// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/** One recording being played: speed, colour of the machine, three bands, a gain per loudspeaker and band. */
final class Voice {
    long id;
    boolean busy, wanted;
    int bus;
    /** Only its answer from the rooms is played here. */
    boolean wet;
    private final Playhead head = new Playhead();
    private final Biquad body = new Biquad(), shine = new Biquad();
    private boolean coloured;
    private Sample sample;
    private float rate, rateGoal, low1, low2, top1, top2, in, out;
    private final float[] gain = new float[Frame.POWERS], goal = new float[Frame.POWERS];
    /** Quiet blocks after the voice was let go. */
    private float loudest;

    void start(Frame.Slot slot) {
        id = slot.id;
        busy = true;
        sample = slot.sample;
        bus = slot.bus;
        wet = false;
        head.start(sample, slot.phase, slot.id ^ slot.identity);
        rate = slot.rate;
        low1 = low2 = top1 = top2 = 0;
        java.util.Arrays.fill(gain, 0);
        long own = slot.identity;
        coloured = own != 0;
        if (coloured) {   // Two machines of one kind differ like two instruments of one maker: about 2 dB here and there.
            body.clear();
            shine.clear();
            body.peak(420 * Math.pow(4.5, Dsp.signed(own, 0)), 0.9, 2.2 * Dsp.signed(own, 8), Dsp.RATE);
            shine.highShelf(3200 * Math.pow(1.5, Dsp.signed(own, 16)), 0.7, 1.8 * Dsp.signed(own, 24), Dsp.RATE);
        }
        aim(slot);
    }

    void aim(Frame.Slot slot) {
        wanted = true;
        in = slot.in;
        out = slot.out;
        rateGoal = slot.rate;
        for (int i = 0; i < goal.length; i++) goal[i] = (float) Math.sqrt(slot.power[i]);
    }

    void release() {
        wanted = false;
        java.util.Arrays.fill(goal, 0);
    }

    boolean plays(Frame.Slot slot) { return busy && id == slot.id && sample == slot.sample; }
    boolean finished() { return head.ended; }

    /** Adds one block to the loudspeakers and to the two rooms. */
    void render(float[] x, float[][] speakers, float[] here, float[] there, boolean cut) {
        if (head.ended) {   // a single sound that is over waits until the game forgets it
            if (!wanted) busy = false;
            return;
        }
        float next = rate + (rateGoal - rate) * Dsp.glide(0.12);
        head.read(x, Dsp.BLOCK, rate, next);
        rate = next;
        if (coloured) {
            body.run(x, Dsp.BLOCK);
            shine.run(x, Dsp.BLOCK);
        }
        split(x);
        float rise = cut ? 1 : Dsp.glide(in), fall = cut ? 1 : Dsp.glide(wanted ? Math.min(out, 0.12) : out);
        loudest = 0;
        for (int target = wet ? Speakers.COUNT : 0; target < Speakers.COUNT + 2; target++) {
            int at = target * 3;
            float a = gain[at], b = gain[at + 1], c = gain[at + 2];
            float a2 = move(at, rise, fall), b2 = move(at + 1, rise, fall), c2 = move(at + 2, rise, fall);
            float most = Math.max(Math.max(Math.max(a, a2), Math.max(b, b2)), Math.max(c, c2));
            if (most < 1e-5f) continue;
            loudest = Math.max(loudest, most);
            add(target < Speakers.COUNT ? speakers[target] : target == Speakers.COUNT ? here : there, a, a2, b, b2, c, c2);
        }
        if (!wanted && loudest < 2e-4f) busy = false;
    }

    private float move(int i, float rise, float fall) {
        float d = goal[i] - gain[i];
        return gain[i] += d * (d > 0 ? rise : fall);
    }

    private final float[] low = new float[Dsp.BLOCK], mid = new float[Dsp.BLOCK], high = new float[Dsp.BLOCK];
    private static final float LOW = Dsp.pole(Dsp.LOW_HZ * 1.55, Dsp.RATE), HIGH = Dsp.pole(Dsp.HIGH_HZ * 1.55, Dsp.RATE);

    /** The three bands always add up to the signal again: with equal gains nothing is coloured. */
    private void split(float[] x) {
        float l1 = low1, l2 = low2, t1 = top1, t2 = top2;
        for (int i = 0; i < Dsp.BLOCK; i++) {
            float v = x[i];
            l1 += LOW * (v - l1);
            l2 += LOW * (l1 - l2);
            t1 += HIGH * (v - t1);
            t2 += HIGH * (t1 - t2);
            low[i] = l2;
            mid[i] = t2 - l2;
            high[i] = v - t2;
        }
        low1 = l1; low2 = l2; top1 = t1; top2 = t2;
    }

    private void add(float[] to, float a, float a2, float b, float b2, float c, float c2) {
        float da = (a2 - a) / Dsp.BLOCK, db = (b2 - b) / Dsp.BLOCK, dc = (c2 - c) / Dsp.BLOCK;
        for (int i = 0; i < Dsp.BLOCK; i++) to[i] += low[i] * (a + da * i) + mid[i] * (b + db * i) + high[i] * (c + dc * i);
    }
}
