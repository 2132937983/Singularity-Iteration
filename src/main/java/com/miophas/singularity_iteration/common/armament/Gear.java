// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import java.util.Locale;

/**
 * 0.1.12 prototype (FORGE): the numbers that move components. The first ones are those of a thing in the hand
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
}
