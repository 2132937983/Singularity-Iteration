// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/** One recording being played or one score being performed: speed, colour of the machine, three bands, a gain per loudspeaker and band. */
final class Voice {
    long id;
    /** What makes its performance its own: the same each time it begins again. */
    private long seed;
    boolean busy, wanted;
    int bus;
    /** Only its answer from the rooms is played here. */
    boolean wet;
    private final Playhead head = new Playhead();
    private final Biquad body = new Biquad(), shine = new Biquad();
    private boolean coloured;
    private Sample sample;
    /** Lent by the mixer while this voice performs a score; {@code share}: how much of it is heard, the rest is the loop. */
    Synth synth;
    boolean live;
    private float share, turn, turnGoal, work, workGoal, bend, bendGoal;
    private float rate, rateGoal, low1, low2, top1, top2, in, out;
    private final float[] gain = new float[Frame.POWERS], goal = new float[Frame.POWERS];
    /** Quiet blocks after the voice was let go. */
    private float loudest;

    void start(Frame.Slot slot) {
        id = slot.id;
        seed = slot.id ^ slot.identity;
        busy = true;
        sample = slot.sample;
        bus = slot.bus;
        wet = false;
        head.start(sample, slot.phase, seed);
        rate = slot.rate;
        turn = slot.turn;
        work = slot.work;
        bend = slot.bend;
        share = synth != null ? 1 : 0;
        if (synth != null) synth.start(sample.score, slot.phase, seed);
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
        turnGoal = slot.turn;
        workGoal = slot.work;
        bendGoal = slot.bend;
        for (int i = 0; i < goal.length; i++) goal[i] = slot.power[i] > 0 && slot.power[i] < 1e6f ? (float) Math.sqrt(slot.power[i]) : 0;
    }

    /** From the loop to the performance, while it plays. */
    void perform(Synth synth) {
        this.synth = synth;
        synth.start(sample.score, head.phase(), seed);
    }

    void release() {
        wanted = false;
        java.util.Arrays.fill(goal, 0);
    }

    boolean plays(Frame.Slot slot) { return busy && id == slot.id && sample == slot.sample; }
    boolean finished() { return head.ended; }
    /** The performance has faded into the loop. */
    boolean idle() { return share == 0; }

    /** Adds one block to the loudspeakers and to the two rooms. */
    void render(float[] x, float[] y, float[][] speakers, float[] here, float[] there, boolean cut) {
        if (head.ended) {   // a single sound that is over waits until the game forgets it
            if (!wanted) busy = false;
            return;
        }
        float glide = Dsp.glide(0.12), next = rate + (rateGoal - rate) * glide;
        turn += (turnGoal - turn) * glide;
        work += (workGoal - work) * glide;
        bend += (bendGoal - bend) * Dsp.glide(0.05);
        float before = share;
        share = Math.clamp(share + (live && synth != null ? 0.25f : -0.25f), 0, 1);
        if (synth != null && before + share > 0) {
            synth.read(x, turn, work, bend);
            if (!(Math.abs(x[Dsp.BLOCK - 1]) < 1000)) {   // never seen, but one broken number would silence the rooms for good
                java.util.Arrays.fill(x, 0, Dsp.BLOCK, 0);
                synth.start(sample.score, 0, seed);
            }
            float full = sample.model;
            if (before == 1 && share == 1) for (int i = 0; i < Dsp.BLOCK; i++) x[i] *= full;
            else {
                head.read(y, Dsp.BLOCK, rate, next);
                for (int i = 0; i < Dsp.BLOCK; i++) {
                    float s = before + (share - before) * i / Dsp.BLOCK;
                    x[i] = x[i] * full * (float) Math.sqrt(s) + y[i] * (float) Math.sqrt(1 - s);
                }
            }
        } else head.read(x, Dsp.BLOCK, rate, next);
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
