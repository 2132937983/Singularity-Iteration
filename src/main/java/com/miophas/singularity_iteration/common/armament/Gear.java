// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import com.miophas.singularity_iteration.common.advent.hand.Channel;
import java.util.Locale;

/**
 * 0.1.11.469 (FORGE): the numbers that move components. The first ones are those of a thing in the hand
 * ({@code advent.hand.Channel}, same order), the rest belong to a suit. 0 is always the state in which the thing was built and checked.
 */
public enum Gear {
    SPIN, SPEED, WORK, LOAD, USE, DRAW, KICK, SNAP, HEAT, OPEN, WIDE, MODE, ENERGY, AIM, READY, SWING, CROSS, TIME,
    /** A component of a suit: 1 open, as it flies; 0 shut round the body. Each component has its own. */
    SHUT,
    /** Its locks: 1 drawn, 0 home. */
    LOCK,
    /** Fast flight: 0 on the ground, 1 swept back. */
    FLIGHT,
    /** Full power: cooling opens, what floats stands off. */
    POWER,
    /** The face: 1 up, 0 shut. */
    FACE,
    /** Folded small: for the rack and for the way through the air. */
    FOLD;

    public static final int COUNT = values().length;

    public static Gear of(String name) { return valueOf(name.toUpperCase(Locale.ROOT)); }

    private static final Channel[] SAME = {Channel.SNAP, Channel.HEAT, Channel.WIDE, Channel.USE, Channel.DRAW, Channel.AIM};

    /** In a hand that no body leads: what the channels of its motion say, told to the components of the thing {@code file}, which is held in the way {@code hold}. */
    public static float[] of(String file, String hold, float[] ch) {
        float[] g = new float[COUNT];
        float energy = at(ch, Channel.ENERGY), use = at(ch, Channel.USE), work = at(ch, Channel.WORK), d = Math.min(1, at(ch, Channel.DRAW) / .2F);
        g[ENERGY.ordinal()] = energy > 0 || hold.equals("shield") ? 1 : 0;
        g[SPIN.ordinal()] = ch[Channel.SPIN.ordinal()] - (float) Math.floor(ch[Channel.SPIN.ordinal()]);
        g[TIME.ordinal()] = at(ch, Channel.TIME) % 1;
        g[WORK.ordinal()] = work;
        g[KICK.ordinal()] = at(ch, Channel.KICK);
        g[OPEN.ordinal()] = switch (hold) {
            case "saber" -> energy <= 0 ? 0 : file.startsWith("nano") ? at(ch, Channel.OPEN) : 1;
            case "drill", "saw" -> work;
            case "rifle", "cannon", "shoulder" -> at(ch, Channel.AIM);
            case "bow" -> Math.max(use, d * d * (3 - 2 * d));
            case "shield", "scanner" -> use;
            case "wrench" -> 0;
            default -> at(ch, Channel.OPEN);
        };
        for (Channel c : SAME) g[c.ordinal()] = at(ch, c);
        if (file.startsWith("quantum") && energy > 0) g[MODE.ordinal()] = at(ch, Channel.OPEN);
        return g;
    }

    private static float at(float[] ch, Channel c) { return Math.max(0, Math.min(1, ch[c.ordinal()])); }
}
