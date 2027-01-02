// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;

/**
 * 0.1.11.470 (BASTION): how a way through a wall or a roof opens. Each of its two leaves is made of plates that stand one behind the other; the leading plate goes first, takes the
 * next one with it when it is before it, and all of them end in the jamb. Before that a pin is drawn. The numbers are those of {@code tools/lattice/parts.py}.
 *
 * @param plates of each leaf
 * @param wide   one plate, blocks
 * @param ticks  from shut to open
 * @param pin    how far the pin is drawn, blocks; 0: there is none
 * @param roof   its leaves go along z, r towards +z; else along x
 */
public record Leaves(int plates, float wide, int ticks, float pin, boolean roof) {
    /** Parts of the time: the pin is out; the way is wide enough to go through. */
    public static final float FREE = .14F, PASS = .5F;

    private static final Leaves DOOR = new Leaves(3, 7.5F / 16, 12, 9 / 16F, false), GATE = new Leaves(3, 15 / 16F, 34, 15 / 16F, false), SKY = new Leaves(2, 2, 56, 0, true), LANDING = new Leaves(3, .75F, 10, 0, false);

    /** Null: this module has none. */
    public static Leaves of(String module) {
        return switch (module) { case "door" -> DOOR; case "gate" -> GATE; case "sky" -> SKY; case "landing" -> LANDING; default -> null; };
    }

    /** How far a plate (0: the leading one) has gone from where it is when the way is shut, blocks. at: 0 shut, 1 open. */
    public float gone(float at, int plate) {
        float x = Curve.glide(at, pin > 0 ? FREE * .8F : 0, 1);
        return Math.max(0, x * plates * wide - plate * wide);
    }

    /** How far the pin is up. */
    public float drawn(float at) { return pin * Curve.glide(at, 0, FREE); }

    /**
     * How open it is at a moment: from: how open it was when it was told to go; since: ticks since then, below 0 while it waits for its turn. It may be told to turn round at any
     * time, and goes on from where it is.
     */
    public float at(boolean opens, float from, float since) {
        float d = Math.max(0, since) / ticks;
        return Curve.clamp(opens ? from + d : from - d);
    }

    /** 0.1.11.484: ticks until it stands still; 0: it does. What waits for its turn has all of it before it. */
    public float left(boolean opens, float from, float since) { return opens && from >= 1 || !opens && from <= 0 ? 0 : Math.max(0, (opens ? 1 - from : from) * ticks - since); }

    /** Ticks by which each strip of a roof follows the one nearer to the middle. */
    public static final int AFTER = 3;

    /** 0.1.11.486: ticks by which the last of so many strips follows the one that speaks for them, number {@code strips / 2}. */
    public static int after(int strips) {
        double middle = (strips - 1) / 2.;
        return (int) (Math.round(middle * AFTER) - Math.round(Math.abs(strips / 2 - middle) * AFTER));
    }

    /** 0.1.11.486: how fast the leading plates go, 0..1 of their best. */
    public float pace(boolean opens, float from, float since) { return since < 0 || left(opens, from, since) <= 0 ? 0 : Curve.pace(Curve.span(at(opens, from, since), pin > 0 ? FREE * .8F : 0, 1)); }

    /** Ticks until it is as open as that, counted like since. */
    public int when(boolean opens, float from, float at) { return Math.max(0, Math.round((opens ? at - from : from - at) * ticks)); }
}
