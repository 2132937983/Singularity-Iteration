// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * What a unit needs around it to have work (0.1.11.447). Without it the unit stands by: it stays ready and shows itself as
 * working, but draws nothing. The suit looks once a second ({@code SuitSense}).
 */
public enum Duty {
    /** Always at work. */
    ALWAYS,
    /** The wearer moves. */
    MOVING,
    /** Living beings near the wearer. */
    CREATURES,
    /** Hostile beings, or something about to explode, near the wearer. */
    HOSTILES,
    /** A weapon that shoots in the hand. */
    AIMING,
    /** An energy network in the chunk of the wearer or in view. */
    GRID,
    /** Heat in the suit, fire, lava or frost on the wearer. */
    HEAT,
    /** The wearer moves or has creatures around. */
    SURVEY;

    public int bit() { return 1 << ordinal(); }
    /** True when the unit has work in a scene given as a mask of {@link #bit}s. */
    public boolean met(int scene) { return this == ALWAYS || (scene & bit()) != 0; }
}
