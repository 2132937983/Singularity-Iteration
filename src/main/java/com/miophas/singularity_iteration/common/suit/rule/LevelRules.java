// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/** The level at which a unit works (0.1.11.447): its tier, and one more while the suit resonates with its discipline. */
public final class LevelRules {
    private LevelRules() {}

    public static final int MAX = 3;

    /** 0 for a unit that does not work, else Mk.I 1, Mk.II 2, one more in resonance. */
    public static int level(int tier, boolean resonant) {
        return tier <= 0 ? 0 : Math.min(MAX, tier + (resonant ? 1 : 0));
    }

    /**
     * True when the suit resonates with {@code unit}.
     * @param focus  the focus of the running scheme
     * @param second the second focus, null without a working compute core
     * @param core   the discipline the frame core brings, null without one
     * @param all    everything resonates (totality)
     */
    public static boolean resonant(Discipline unit, Discipline focus, Discipline second, Discipline core, boolean all) {
        return unit != null && (all || unit == focus || unit == second || unit == core);
    }
}
