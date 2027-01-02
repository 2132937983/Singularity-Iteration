// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: the way the parts come to the body. The {@link Director} chooses one from what goes on around the wearer.
 */
public enum Formation {
    /** Groups part in front of the wearer, go round to their sides, and close in. */
    FLIGHT,
    /** The parts slow down on a ring round the wearer and leave it one after another. */
    ORBIT,
    /** The wearer falls: the back with its drive comes from above first, the legs come up from below. */
    INTERCEPT,
    /** The wearer flies: the parts catch up from behind, keep station at both sides, and close in against the wind. */
    ESCORT,
    /** The suit stands within reach: short ways, straight off the rack. */
    RACK,
    /** No room: everything stays within an arm's length and slides along the body. */
    CLOSE,
    /** Under fire: chest and head first, the straight way, everything at once. */
    EMERGENCY,
    /** Nano: the frames land and the rest grows out of them. */
    GROW,
    /** Quantum: each part is there in several phases at once; they close on one place. */
    PHASE,
    /** Eclipse: everything unfolds from one point. */
    UNFOLD,
    /** 0.1.11.470: out of a bay ({@link Berth}), by a field: an exploded drawing that closes. */
    DRAWING,
    /** Out of a bay, nano: the suit opens on its hinges and shuts round its wearer. */
    HATCH,
    /** Out of a bay, eclipse: its ring goes up round its wearer. */
    RING;

    static final Formation[] VALUES = values();

    public static Formation of(int i) { return VALUES[Math.floorMod(i, VALUES.length)]; }

    /** Whether a suit of this route can come this way. */
    public boolean suits(Route route) {
        return switch (this) {
            case GROW -> route == Route.NANO;
            case PHASE -> route == Route.QUANTUM;
            case UNFOLD, RING -> route == Route.ECLIPSE;
            case HATCH -> route == Route.NANO;
            case DRAWING -> route == Route.QUANTUM || route == Route.CARRIER;
            default -> true;
        };
    }

    /** 0.1.11.470: the suit hangs within reach, and its wearer stands before it: {@link Berth} has the time and the places. */
    public boolean docked() { return this == DRAWING || this == HATCH || this == RING; }

    /** The order of the six pieces (the numbers of {@code ArmoryPiece}: {@link #FEET} ... {@link #MAIN}). The helmet closes the suit. */
    public int[] order() {
        return switch (this) {
            case INTERCEPT, ESCORT -> AIRBORNE;
            case EMERGENCY -> SHIELD;
            default -> GROUND;
        };
    }

    /** The numbers of the six pieces, as {@code ArmoryPiece} has them. */
    public static final int FEET = 0, LEGS = 1, CHEST = 2, HEAD = 3, OFF = 4, MAIN = 5;
    private static final int[] GROUND = {FEET, LEGS, CHEST, OFF, MAIN, HEAD}, AIRBORNE = {CHEST, LEGS, FEET, HEAD, OFF, MAIN}, SHIELD = {CHEST, HEAD, MAIN, LEGS, FEET, OFF};
}
