// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/** Low suit energy (0.1.11.447): what is not needed to move or to survive stops first, and does not flicker at the limit. */
public final class PowerRules {
    private PowerRules() {}

    public static final float SHED_BELOW = 0.10F, RESUME_AT = 0.15F;

    /** The state for the next second. {@code share} is the stored part of the whole suit, 0..1. */
    public static boolean shed(boolean shedding, float share) { return shedding ? share < RESUME_AT : share < SHED_BELOW; }

    /** Moving and protecting never stop for the reserve. */
    public static boolean sheds(Discipline discipline) {
        return discipline == Discipline.INSIGHT || discipline == Discipline.LINK || discipline == Discipline.WORKS;
    }
}
