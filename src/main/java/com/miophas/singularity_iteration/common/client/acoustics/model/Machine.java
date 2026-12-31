// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;

/**
 * One machine as something that moves, warms up and becomes familiar. What it is told (runs or not, load, speed, heat, flow)
 * comes from the server and is true; this class only adds the time a body of metal needs to follow.
 */
public final class Machine extends Emitter {
    /** Why it does not run. */
    public enum Cause { NONE, NO_POWER, BLOCKED }

    public final long key;
    public final Kind kind;
    /** Place in the row of its own kind: it decides the moment of its stroke. */
    int slot;
    final long identity;

    // What the server says.
    public boolean running;
    /** 1 is the nominal load, more is overclocked. Negative: not known. The same for the three shares below, 0..1. */
    public float load = -1, speed = -1, heat = -1, flow = -1;
    public int variant;
    public Cause cause = Cause.NONE;

    // What the body makes of it.
    double motion, shownLoad = 1, shownHeat, shownFlow, warmth, tension;
    private boolean ran, known;
    private float lastLoad = 1;
    private int lastVariant;
    /** How often it changed its mind lately; seconds since the last time; whether the last change went unsaid. */
    private double restless, since = 60;
    private boolean unsaid;
    /** Seconds without news. */
    double steady;
    /** 0 far from the thoughts of the player, 1 looked at. */
    double attention;
    double unseen;
    /** Whether it could be seen the last time. */
    boolean inSight;

    /** Power that arrived in the last picture. */
    double weight;
    boolean solo;
    /** Its voice was performed, not played from the loop. */
    boolean live;
    /** Whether the subtitles know of it. */
    boolean told;

    Machine(long key, Kind kind) {
        this.key = key;
        this.kind = kind;
        identity = Dsp.mix(key * 0x9e3779b97f4a7c15L + 0x5151) | 1;
    }

    /** The player saw it stand still before: its start is news. */
    public void rested() { known = true; }

    /** True while anything of it can be heard. */
    boolean sounds() { return running || motion > 0.004; }
    public double motion() { return motion; }
    public double steady() { return steady; }
    public boolean solo() { return solo; }
    public double weight() { return weight; }

    private void tell(Events events) { events.on(this, running ? "start" : cause == Cause.NO_POWER ? "no_power" : cause == Cause.BLOCKED ? "blocked" : "stop"); }

    /** From this many changes within some seconds on, each further one goes unsaid: a net without enough power would clatter for hours. */
    private static final double RESTLESS = 3.2;

    /** Moves the body by {@code dt} seconds; what happens on the way goes to {@code events}. */
    void live(double dt, Events events) {
        Body body = kind.body();
        if (!known) {   // It was here before the player came: no start to be heard.
            known = true;
            ran = running;
            motion = running ? speed >= 0 ? speed : 1 : 0;
            warmth = running ? 1 : 0;
            shownLoad = running && load >= 0 ? load : 1;
            shownHeat = Math.max(0, heat);
            shownFlow = Math.max(0, flow);
            lastLoad = (float) shownLoad;
            lastVariant = variant;
            // Nor is it news.
            steady = 25;
        }
        if (running != ran) {
            ran = running;
            steady = since = 0;
            restless++;
            unsaid = restless >= RESTLESS;
            if (!unsaid) tell(events);
        }
        since += dt;
        restless *= Math.exp(-dt / 12);
        // What stutters says so with its body. When it stands still for good after that, the fault is news again.
        if (unsaid && since > 3 && !running && cause != Cause.NONE) {
            unsaid = false;
            tell(events);
        }
        double goal = running ? speed >= 0 ? Math.clamp(speed, 0.05, 1.1) : 1 : 0;
        double seconds = goal > motion ? body.up : cause == Cause.NO_POWER ? body.down : cause == Cause.BLOCKED ? body.brake : body.down * 0.75;
        // A speed the server measures already has its own inertia.
        if (speed >= 0 && running) seconds = Math.min(seconds, 1.2);
        // Friction: the end of a run down comes, it does not fade for ever.
        motion += (goal - motion) * -Math.expm1(-dt * 3 / seconds);
        if (goal == 0) motion = Math.max(0, motion - dt * 0.12 / seconds);
        double wish = running ? load >= 0 ? Math.clamp(load, 0.05, 3) : 1 : 0.15;
        shownLoad += (wish - shownLoad) * -Math.expm1(-dt / 0.5);
        shownHeat += (Math.clamp(heat, 0, 1) - shownHeat) * -Math.expm1(-dt / 1.5);
        shownFlow += (Math.clamp(flow, 0, 1) - shownFlow) * -Math.expm1(-dt / 0.6);
        if (running && (Math.abs(wish - lastLoad) > 0.22 * lastLoad || variant != lastVariant)) {
            lastLoad = (float) wish;
            lastVariant = variant;
            steady *= 0.35;
        }
        steady += dt;
        if (body.heat > 0) {
            // The casing follows the fire slowly; the metal ticks while its temperature moves.
            double hot = heat >= 0 ? Math.clamp(heat, 0, 1) : running ? 1 : 0, before = warmth;
            warmth += (hot - warmth) * -Math.expm1(-dt * body.heat);
            tension += Math.abs(warmth - before) * 26;
            if (tension > 1) {
                tension = -0.9 * (events.chance(this) - 0.5);
                events.on(this, hot > warmth ? "warm" : "cool");
            }
        }
    }

    /** Amplitude of one part, 0 when it cannot be heard. */
    double amplitude(Kind.Layer layer) {
        // 0.1.11.452: below the nominal load each step is heard, above it the ear is spared.
        double load = Math.clamp(shownLoad, 0, 2.2), run = Math.pow(motion, 1.4), work = load < 1 ? Math.pow(load, 0.8) : Math.sqrt(load);
        return switch (layer.by()) {
            case RUN -> run * (0.75 + 0.25 * work);
            case SPEED -> run;
            case LOAD -> running || motion > 0.3 ? run * work : 0;
            case HEAT -> heat >= 0 ? Math.sqrt(shownHeat) : Math.sqrt(warmth);
            case FLOW -> flow >= 0 ? Math.sqrt(shownFlow) : run;
        };
    }

    double rate(Kind.Layer layer) {
        double full = layer.pitch();
        return switch (layer.by()) {
            case HEAT, FLOW -> full;
            // Only what turns gives way under load. Two hums a hair apart would beat against each other.
            default -> full * (kind.body().rest + (1 - kind.body().rest) * Math.min(1.1, motion)) * (kind.body().rest < 0.8 ? 1 + 0.02 * Math.clamp(shownLoad - 1, -1, 1.5) : 1);
        };
    }

    /** For a part that is worked out: the speed of the shaft, 1 is full. */
    double turn(Kind.Layer layer) {
        if (layer.by() == Kind.By.HEAT || layer.by() == Kind.By.FLOW) return 1;
        double crawl = kind.body().crawl;
        return (crawl + (1 - crawl) * Math.min(1.1, motion)) * (crawl < 0.5 ? 1 - 0.015 * Math.clamp(shownLoad - 1, -1, 1.5) : 1);
    }

    /** For a part that is worked out: how hard it works, 1 is nominal. */
    double work(Kind.Layer layer) {
        return switch (layer.by()) {
            case HEAT -> heat >= 0 ? 0.3 + 0.7 * shownHeat : 1;
            case FLOW -> flow >= 0 ? 0.25 + 0.75 * shownFlow : 1;
            default -> shownLoad;
        };
    }

    /** 0 new, 1 long familiar and not looked at. */
    double familiar() { return (1 - Math.exp(-steady / 38)) * (1 - attention); }

    interface Events {
        void on(Machine machine, String event);
        /** A number 0..1. */
        double chance(Machine machine);
    }
}
