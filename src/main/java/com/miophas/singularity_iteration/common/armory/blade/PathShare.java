// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import java.util.Arrays;

/**
 * 0.1.11.241 (SlashBlade collab R3): how the quantum blade's nine cuts are shared: evenly, the nearest targets first, so one
 * target takes all nine, three take three each, and of six three take two. Plain numbers, the same on both sides.
 */
public final class PathShare {
    private PathShare() {}

    /** The wielder's own cut and eight echoes. */
    public static final int CUTS = 9;

    /** The target (its index, nearest first) of each cut; all 0 when there is none. */
    public static int[] assign(int targets) {
        int[] out = new int[CUTS];
        if (targets > 1) for (int i = 0; i < CUTS; i++) out[i] = i % targets;
        return out;
    }

    /** How many cuts a target takes. */
    public static int share(int targets, int target) {
        return (int) Arrays.stream(assign(targets)).filter(t -> t == target).count();
    }

    /**
     * The target of the next cut: of those still alive, the one that has taken the fewest (the nearest of these); -1 when
     * none is left. So the cuts of a target that has died go to the others.
     */
    public static int next(boolean[] alive, int[] taken) {
        int best = -1;
        for (int i = 0; i < alive.length; i++)
            if (alive[i] && (best < 0 || taken[i] < taken[best])) best = i;
        return best;
    }

    /** Angle (radians) about its target at which the {@code n}-th of {@code count} cuts stands. */
    public static double angle(int target, int n, int count) {
        return Math.PI * 2 * n / Math.max(1, count) + 0.5 + target * 1.3;
    }

    /** How far from its target's middle an echo stands: further out when there are more of them. */
    public static double distance(int count, double width) {
        return (count >= 6 ? 2.3 : count >= 3 ? 1.7 : 1.4) + width * 0.5;
    }
}
