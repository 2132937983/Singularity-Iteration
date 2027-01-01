// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import static com.miophas.singularity_iteration.common.advent.hand.Channel.*;

/**
 * 0.1.11.464: what one thing in one hand is doing, from one picture to the next. Every filter here is exact in the time that passed, so
 * that it looks the same at 30 and at 240 pictures a second, and a pause of any length ends where it would have ended.
 */
public final class Motion {
    /** What is known of it in this moment. */
    public static final class Input {
        public boolean works, bites, uses, open, aims;
        public float draw, energy = 1, mode, wide;
        /** Shots and strokes since ever: each one more sets off one kick, one stroke. */
        public int shots, strokes;
        /** A blade: every second blow comes back the other way. */
        public boolean crosses;
        /** How the one who holds it turns, degrees a second; 0 for others. */
        public float yawRate, pitchRate;
    }

    /** Where in a blow of a blade the edge goes through its target (a part of its time), and how the target holds it up: for how long (seconds), and how slow it is meanwhile. */
    private static final float CUT = 0.2F, STOP = 0.055F, STOPPED = 0.12F;
    private static final float KICK_RISE = 0.03F, KICK_FALL = 0.11F, COMES = 0.42F;
    public final float[] ch = rest();
    /** How far it hangs behind the view, degrees: a heavy thing more. */
    public float lagYaw, lagPitch;
    private double turns;
    private float kickAge = 9, snapAge = 9, yawSpeed, pitchSpeed;
    private int shots, strokes;
    private boolean first = true, back, nextSnap, nextBlow;
    /** Blows since ever. */
    private int blows;
    /** The edge is in something: how long that still holds it up, seconds. */
    private float stop;
    private boolean due;
    /** Since the blow from its own side and the one back began, seconds. */
    private float fore = 9, cross = 9;

    /** A thing that lies there. */
    public static float[] rest() {
        float[] out = new float[COUNT];
        out[ENERGY.ordinal()] = out[READY.ordinal()] = 1;
        return out;
    }

    /** It comes into the hand now. */
    public void draw() { ch[READY.ordinal()] = 0; }

    public void step(float dt, Rig.Motor m, Input in) {
        dt = Math.max(0, Math.min(dt, 5));
        if (first) {                     // what is seen first has been like that
            shots = in.shots; strokes = in.strokes; first = false;
            set(OPEN, in.open ? 1 : 0); set(WIDE, in.wide); set(MODE, in.mode); set(ENERGY, in.energy);
        }
        // the motor: it runs up by its own inertia, slower under load, and out slower still
        boolean runs = in.works;
        float speed = ch[SPEED.ordinal()], goal = runs ? in.bites ? 0.82F : 1 : 0, tau = Math.max(0.01F, (runs ? m.up() : m.down()) / 3);
        float e = (float) Math.exp(-dt / tau), next = goal + (speed - goal) * e;
        turns = (turns + m.turns() * (goal * dt + (speed - goal) * tau * (1 - e))) % 720;      // the integral of the same curve
        set(SPIN, (float) turns);
        set(SPEED, next < 0.002F && !runs ? 0 : next);
        follow(WORK, in.works ? 1 : 0, in.works ? 0.07F : 0.14F, dt);
        follow(LOAD, in.works && in.bites ? 1 : 0, 0.06F, dt);
        follow(USE, in.uses ? 1 : 0, in.uses ? 0.07F : 0.11F, dt);
        follow(DRAW, in.draw, in.draw > ch[DRAW.ordinal()] ? 0.03F : 0.05F, dt);
        follow(AIM, in.aims ? 1 : 0, in.aims ? 0.05F : 0.14F, dt);
        follow(ENERGY, in.energy, 0.2F, dt);
        follow(MODE, in.mode, 0.06F, dt);
        heat(dt, in);
        ramp(OPEN, in.open ? 1 : 0, m.open(), dt);
        ramp(WIDE, in.wide, 0.35F, dt);
        ramp(READY, 1, COMES, dt);
        kickAge = in.shots != shots ? 0 : kickAge + dt;
        // one that is under way ends first: who works on without a pause gets an even beat, and no jerk
        snapAge += dt;
        nextSnap |= in.strokes != strokes;
        if (nextSnap && snapAge >= m.snap()) { snapAge = snapAge - dt < m.snap() ? snapAge - m.snap() : 0; nextSnap = false; }
        blow(through(dt, m.blow()), in, m.blow());
        shots = in.shots;
        strokes = in.strokes;
        set(KICK, kick(kickAge, m.mass()));
        set(SNAP, snapAge >= m.snap() ? 0 : snapAge / m.snap());
        set(TIME, (ch[TIME.ordinal()] + dt) % 3600);
        sway(dt, m.mass(), in);
    }

    /** Blows since ever: a number for each. */
    public int blows() { return blows; }

    /** The edge goes across now: not the short way back before it, nor the way home. */
    public boolean cuts(Rig.Motor m) {
        float u = Math.min(fore, cross) / m.blow();
        return u > 0.09F && u < 0.46F;
    }

    /** The last blow came back from the other side. */
    public boolean backhand() { return cross < fore; }

    /**
     * 0.1.11.465: the blow hit something. Returns in how many seconds the edge is there; 0: it has been. {@code ahead}: the word of the hit
     * may come before the word of the blow (who strikes is someone else): it is kept for the blow that begins now.
     */
    public float struck(Rig.Motor m, boolean ahead) {
        float age = Math.min(fore, cross);
        if (age < 0.6F * m.blow()) {
            stop = STOP;
            return Math.max(0, CUT * m.blow() - age);
        }
        due = ahead;
        return ahead ? CUT * m.blow() : 0;
    }

    /** How far a blow goes on in {@code dt}: in what it hits it nearly stands still for a moment. */
    private float through(float dt, float time) {
        if (stop <= 0) return dt;
        float free = Math.min(dt, Math.max(0, CUT * time - Math.min(fore, cross))), held = Math.min(dt - free, stop);
        stop -= held;
        return dt - held * (1 - STOPPED);
    }

    /** A shot: back in a blink, home by the weight of the thing. */
    public static float kick(float age, float mass) {
        if (age < 0) return 0;
        if (age < KICK_RISE) return age / KICK_RISE;
        float k = (float) Math.exp(-(age - KICK_RISE) / (KICK_FALL * mass));
        return k < 0.004F ? 0 : k;
    }

    /**
     * A tool: one blow after the other. A blade answers each click at once: the next blow sets out from the other side while the last one
     * still comes home, and after a pause the first comes the usual way again.
     */
    private void blow(float dt, Input in, float time) {
        float last = Math.min(fore, cross);
        fore += dt;
        cross += dt;
        nextBlow |= in.strokes != strokes;
        if (nextBlow && in.crosses) {
            boolean other = last < 2.5F * time && !back;
            if ((other ? cross : fore) >= 0.6F * time) {
                back = other;
                blows++;
                stop = due ? STOP : 0;
                due = false;
                if (back) cross = 0; else fore = 0;
                nextBlow = false;
            }
        } else if (nextBlow && fore >= time) {
            fore = fore - dt < time ? fore - time : 0;
            nextBlow = false;
        }
        set(SWING, fore >= time ? 0 : Math.max(0.001F, fore / time));
        set(CROSS, cross >= time ? 0 : Math.max(0.001F, cross / time));
    }

    private void heat(float dt, Input in) {
        boolean warms = in.works && in.bites || in.shots != shots;
        float h = ch[HEAT.ordinal()];
        h = in.shots != shots ? h + (1 - h) * 0.35F : h;
        float tau = in.works && in.bites ? 6 : 2.5F;
        set(HEAT, warms && in.works ? 1 + (h - 1) * (float) Math.exp(-dt / tau) : h * (float) Math.exp(-dt / tau));
    }

    /** A weight on a damped spring behind the view; solved exactly for a constant turn, so that no step is too long. */
    private void sway(float dt, float mass, Input in) {
        float w = 16 / (float) Math.sqrt(mass), e = (float) Math.exp(-w * dt);
        float goal = Math.max(-7, Math.min(7, in.yawRate * 0.012F * mass)), d = lagYaw - goal, c = yawSpeed + w * d;
        lagYaw = goal + (d + c * dt) * e;
        yawSpeed = (yawSpeed - w * c * dt) * e;
        goal = Math.max(-5, Math.min(5, in.pitchRate * 0.010F * mass));
        d = lagPitch - goal;
        c = pitchSpeed + w * d;
        lagPitch = goal + (d + c * dt) * e;
        pitchSpeed = (pitchSpeed - w * c * dt) * e;
    }

    private void set(Channel c, float v) { ch[c.ordinal()] = v; }

    private void follow(Channel c, float goal, float tau, float dt) {
        float v = goal + (ch[c.ordinal()] - goal) * (float) Math.exp(-dt / tau);
        ch[c.ordinal()] = Math.abs(v - goal) < 0.001F ? goal : v;
    }

    private void ramp(Channel c, float goal, float time, float dt) {
        float v = ch[c.ordinal()], step = dt / Math.max(0.01F, time);
        ch[c.ordinal()] = v < goal ? Math.min(goal, v + step) : Math.max(goal, v - step);
    }
}
