package com.miophas.singularity_iteration.core.runtime.energy;

/**
 * 0.1.11.277: what one sink wanted and got in its last {@link #TICKS} ticks, for the "why no power" readout. The network
 * keeps a probe only while someone reads it (a machine screen, the EU meter, Jade or an energy terminal): a probe that nobody
 * read for {@link #EXPIRY} ticks is dropped. Server thread only.
 *
 * <p>A tick's "wanted" is what the sink could take when it first came into a distribution window that tick: its room,
 * capped by its rated input when it has one. A tick in which no window reached the sink (no source offered anything) has no
 * wanted value; the readout then uses the block's own room.
 */
public final class SupplyProbe {
    /** Ticks averaged (one second). */
    public static final int TICKS = 20;
    /** Ticks without a read before the probe is dropped. */
    public static final int EXPIRY = 100;

    private final double[] got = new double[TICKS], wanted = new double[TICKS], gave = new double[TICKS];
    private final boolean[] windowed = new boolean[TICKS], outranked = new boolean[TICKS], lossCut = new boolean[TICKS], cut = new boolean[TICKS];
    private int next, filled;
    long readAt;
    // the tick being collected
    long tick = Long.MIN_VALUE;
    double want;
    boolean outrankedNow, lossCutNow;

    SupplyProbe(long now) { readAt = now; }

    /** The sink came into a window in {@code tick}: the first window's want counts. */
    void window(long tick, double want, boolean outranked) {
        if (this.tick != tick) { this.tick = tick; this.want = want; outrankedNow = false; lossCutNow = false; }
        outrankedNow |= outranked;
    }

    void lossCut(long tick) { if (this.tick == tick) lossCutNow = true; }

    /**
     * Closes tick {@code closing}: the sink received {@code received} in it. 0.1.11.284: {@code cutShort}: the settlement of the
     * tick stopped before every source had its turn; a tick without a window then counts as one the network did not reach.
     */
    void close(long closing, double received, double given, boolean cutShort) {
        boolean inWindow = tick == closing;
        got[next] = received;
        gave[next] = given;
        wanted[next] = inWindow ? want : -1;
        windowed[next] = inWindow;
        outranked[next] = inWindow && outrankedNow;
        lossCut[next] = inWindow && lossCutNow;
        cut[next] = !inWindow && cutShort;
        next = (next + 1) % TICKS;
        if (filled < TICKS) filled++;
    }

    /** The probe's last ticks. */
    public Reading reading() {
        double g = 0, w = 0;
        int windows = 0, out = 0, cut = 0, missed = 0;
        for (int i = 0; i < filled; i++) {
            if (this.cut[i]) missed++;
            g += got[i];
            if (windowed[i]) { windows++; w += wanted[i]; }
            if (outranked[i]) out++;
            if (lossCut[i]) cut++;
        }
        return new Reading(filled, windows, filled == 0 ? 0 : g / filled, windows == 0 ? -1 : w / windows, out, cut, missed);
    }

    /** 0.1.11.446: what the block took and gave, whatever its role: the readout of generators and batteries. */
    public Flow flow() {
        double in = 0, out = 0;
        for (int i = 0; i < filled; i++) {
            in += got[i];
            out += gave[i];
        }
        return filled == 0 ? Flow.NONE : new Flow(filled, in / filled, out / filled);
    }

    /**
     * What went through a block, averaged over the last second.
     *
     * @param ticks the ticks recorded (0 for a new probe)
     * @param in average EU a tick taken from the network
     * @param out average EU a tick given to the network
     */
    public record Flow(int ticks, double in, double out) {
        public static final Flow NONE = new Flow(0, 0, 0);
    }

    /**
     * What a probe saw.
     *
     * @param ticks the ticks recorded (0 for a new probe)
     * @param windowTicks the ticks in which a window reached the sink
     * @param got average EU a tick received, over all recorded ticks
     * @param wanted average EU a tick wanted, over the ticks with a window (-1 without one)
     * @param outrankedTicks ticks in which a load of a higher priority shared a window with it
     * @param lossCutTicks ticks in which a route to it was dropped because its loss took the whole packet
     * @param notReachedTicks 0.1.11.284: ticks in which no window reached it because the settlement stopped early
     */
    public record Reading(int ticks, int windowTicks, double got, double wanted, int outrankedTicks, int lossCutTicks, int notReachedTicks) {
        public static final Reading NONE = new Reading(0, 0, 0, -1, 0, 0, 0);
    }
}
