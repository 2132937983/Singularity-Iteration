// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

import java.util.Locale;

/**
 * 0.1.11.456 (PROJECT GENESIS): how a part of a machine goes to and fro in one stroke. Every curve has a period of 1 and is 0 at its
 * beginning: that is where the part stands in the chunk mesh, and where it comes to rest again.
 */
public enum Curve {
    /** As it is told: for what turns. */
    LINE,
    /** A soft to and fro, 0 .. 1 .. 0. */
    SINE,
    /** To both sides, 0 .. 1 .. -1 .. 0. */
    WAVE,
    /** A hydraulic press: quick approach, contact, slow squeeze, hold, release, return, pause. */
    PRESS,
    /** A piston on a crank with a rod of three times its radius: it lingers at the far end. */
    CRANK,
    /** The tool of a shaper: a slow cut and a quick return. */
    CUT,
    /** A conveyor: goes on and starts over, 0 .. 1. */
    SAW,
    /** A turntable that goes on by one place and waits. */
    INDEX,
    /** The same for a row of equal things: goes on by one place in the first half, waits, and starts over where the next one stood. */
    STEP,
    /** Down and up again in the second half, while a {@link #STEP} waits. */
    DIP,
    /** A hammer: lifted slowly, falls, rings out. */
    HAMMER,
    /** A push that dies away. */
    PULSE;

    public static Curve of(String name) { return valueOf(name.toUpperCase(Locale.ROOT)); }

    /** The contact of a press, as a share of its stroke. */
    public static final double CONTACT = 0.32;

    /** Where the part is after {@code t} strokes. Those that go on ({@link #LINE}, {@link #INDEX}) count the strokes too. */
    public double at(double t) {
        double whole = Math.floor(t), x = t - whole;
        return switch (this) {
            case LINE -> t;
            case SINE -> 0.5 - 0.5 * Math.cos(Math.TAU * x);
            case WAVE -> Math.sin(Math.TAU * x);
            case PRESS -> x < CONTACT ? 0.86 * Math.pow(x / CONTACT, 1.8) : x < 0.46 ? 0.86 + 0.14 * smooth((x - CONTACT) / 0.14)
                : x < 0.58 ? 1 : x < 0.88 ? 1 - smooth((x - 0.58) / 0.30) : 0;
            case CRANK -> {
                double a = Math.TAU * x, rod = 3;
                yield (1 + rod - Math.cos(a) - Math.sqrt(rod * rod - Math.sin(a) * Math.sin(a))) / 2;
            }
            case CUT -> x < 0.7 ? smooth(x / 0.7) : 1 - smooth((x - 0.7) / 0.3);
            case SAW -> x;
            case INDEX -> whole + smooth(Math.min(1, x / 0.45));
            case STEP -> smooth(Math.min(1, x / 0.5));
            case DIP -> x < 0.5 ? 0 : sq(Math.sin(Math.PI * (x - 0.5) / 0.5));
            case HAMMER -> x < 0.6 ? smooth(x / 0.6) : x < 0.7 ? 1 - sq((x - 0.6) / 0.1) : 0.1 * Math.exp(-(x - 0.7) * 14) * Math.abs(Math.sin((x - 0.7) * Math.TAU * 5)) * (1 - x) / 0.3;
            case PULSE -> x < 0.06 ? smooth(x / 0.06) : Math.exp(-(x - 0.06) * 5.5) * (1 - x) / 0.94;
        };
    }

    static double smooth(double x) { x = Math.clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    private static double sq(double x) { return x * x; }
}
