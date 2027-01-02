// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.488 (BASTION IV): what one sees of a suit in its bay. The block is the same for every suit; what its units do depends on what is known of the suit and on how it is made.
 * Carbon is machined: two heads work on it, point after point, along the axes. Quantum armour is measured: a band of units walks round it and up and down. The best of them is not
 * touched at all.
 *
 * <p>What is shown is always a state of the block that the server knows: nothing here runs on a clock of its own.
 */
public final class Berth {
    public enum State {
        /** Nothing in it. */
        EMPTY,
        /** Somebody comes, or a suit is on its way back. */
        AWAIT,
        /** It is held and nothing is done to it. */
        HOLD,
        /** It is looked through: what does it need? */
        SCAN,
        /** It is repaired, charged, filled. */
        TEND,
        /** It is free to go: the corners stand back. */
        READY;
        public static final State[] ALL = values();
    }

    /** What is held: a suit, blocks, seen from the middle of the top of the block, its front to +z. It stands a little to the front: what it wears on its back needs room. */
    public static final float FORE = .18F, FLOATS = 1.5F / 16;
    public static final Vector3f LO = new Vector3f(-.7F, .06F, -.58F + FORE), HI = new Vector3f(.7F, 2.16F, .36F + FORE);
    /** How long a change takes, ticks. */
    public static final float CHANGES = 14;

    /** On a wall: how far in front of it the middle of who is held is, and how far below its own middle his feet are. */
    public static final float REACH = 1.02F, BELOW = 1.12F;

    private final boolean wall;
    private final Swarm.Flock flock;

    /** wall: it looks to +z out of a wall, 0 0 0 is the middle of its face; otherwise up. Wingmen are held like that: nobody stands in their way when they leave. */
    public Berth(boolean wall) { this.wall = wall; flock = new Swarm.Flock(wells(0), .25F); }

    private float[] wells(float raised) {
        float[] p = Swarm.wells(raised);
        if (wall) for (int i = 0; i < p.length; i += 3) { float y = p[i + 1]; p[i + 1] = p[i + 2]; p[i + 2] = y; }
        return p;
    }
    private State state = State.EMPTY;
    private int kind;

    /** kind: 0 carbon, 1 quantum, 2 the best of them. */
    public void set(State state, int kind, float now) {
        if (is(state, kind)) return;
        this.state = state; this.kind = kind;
        flock.go(figure(state, kind), now, CHANGES, .45F, heart(state));
    }

    /** 0.1.11.491: it is like that already when one comes to see it. */
    public void was(State state, int kind, float now) {
        this.state = state; this.kind = kind;
        flock.is(figure(state, kind), now, heart(state));
    }

    public boolean is(State state, int kind) { return state == this.state && kind == this.kind; }
    private static float heart(State state) { return state == State.EMPTY ? .25F : state == State.TEND ? 1 : .7F; }

    public State state() { return state; }
    public void ink(Ink ink, Matrix4f m, float now) { flock.ink(ink, m, now); }
    public float[] at(float now) { return flock.at(now); }

    private static Vector3f[] box(float wide) { return new Vector3f[]{new Vector3f(LO).sub(wide, 0, wide), new Vector3f(HI).add(wide, wide, wide)}; }

    /** Where the heads work, one after the other: {x y z, which way it comes from} of one and of the other. Both stay out of each other's way: one is high when the other is low. Quarters: 0 from +x, 1 from the front, 2 from -x. */
    private static final float[][] POINTS = {
            {.18F, 1.42F, .42F, 1, -.6F, .5F, 0, 2}, {.66F, 1.5F, 0, 0, -.2F, .8F, .3F, 1}, {.18F, 1.9F, .44F, 1, -.36F, .3F, 0, 2}, {.62F, 1.1F, 0, 0, -.16F, 1.72F, .44F, 1}};
    /** Ticks at each of them; the first part of it is the way. */
    public static final float POINT = 26;

    private Swarm.Figure figure(State s, int kind) {
        if (s == State.EMPTY) { float[] p = wells(0); return t -> p; }
        if (s == State.AWAIT && !wall) { float[] p = wells(4); return t -> p; }
        Swarm.Figure f = held(s, kind);
        if (!wall) return f;
        if (s != State.SCAN && s != State.TEND) { float[] p = front(f.at(0)); return t -> p; }      // it stands still
        return t -> front(f.at(t));
    }

    private static float[] front(float[] of) {
        float[] p = of.clone();
        for (int i = 0; i < p.length; i += 3) { p[i + 1] -= BELOW; p[i + 2] += REACH - FORE; }
        return p;
    }

    private static Swarm.Figure held(State s, int kind) {
        Vector3f[] b = box(s == State.READY || s == State.AWAIT ? .22F : s == State.TEND && kind == 2 ? .16F : 0);
        switch (s) {
            case SCAN: return t -> Swarm.ring(b[0], b[1], 0, .5F + 1.5F * (.5F + .5F * (float) Math.cos(t / 46 * Math.PI)), FORE - .1F, kind == 2 ? 11 : 10, t / 5);
            default: { float[] p = Swarm.frame(b[0], b[1]); return t -> p; }
            case TEND:
                if (kind == 2) return t -> Swarm.rods(0, 1.12F, FORE - .08F, .98F, t / 60);
                if (kind == 1) return t -> Swarm.ring(b[0], b[1], 0, 1.42F + .3F * (float) Math.sin(t / 30), FORE - .1F, 10, t / 9);
                return t -> heads(b, t);
        }
    }

    private static float[] heads(Vector3f[] b, float t) {
        int n = (int) Math.floor(t / POINT);
        float k = t / POINT - n;
        float[] a = POINTS[Math.floorMod(n, 4)], c = POINTS[Math.floorMod(n + 1, 4)];
        // it works at a; then it backs out, goes across in front of it, and comes in at the next
        float back = Curve.glide(k, .55F, .7F) * (1 - Curve.glide(k, .88F, 1)) * .22F, go = Curve.glide(k, .64F, .92F), in = k < .55F ? .012F * (float) Math.sin(k * POINT * 1.3F) : 0;
        Vector3f[] tip = new Vector3f[2];
        float[] turn = new float[2];
        for (int h = 0; h < 2; h++) {
            int o = h * 4;
            float s = turn[h] = Curve.mix(a[o + 3], c[o + 3], go), out = back + in + (float) Math.sin(Math.PI * go) * (a[o + 3] == c[o + 3] ? 0 : .3F);      // round the corner, not through it
            tip[h] = new Vector3f(a[o], a[o + 1], a[o + 2] + FORE).lerp(new Vector3f(c[o], c[o + 1], c[o + 2] + FORE), go).add((float) Math.cos(s * Math.PI / 2) * out, 0, (float) Math.sin(s * Math.PI / 2) * out);
        }
        return Swarm.heads(b[0], b[1], tip, turn);
    }
}
