// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * 0.1.11.461: how a gun with one barrel takes the targets of a volley: one after another in a single sweep, always the same way round.
 * The volleys keep their interval, and no shot comes too early for its target ({@link #due}), so each target is hit as often as when all
 * were hit at once, only a moment later in the volley.
 * Numbers only; the server fires by it and the client turns the barrel by it.
 */
public final class VolleyPlan {
    private VolleyPlan() {}

    /** Ticks between two shots at most, and ticks a whole sweep takes at most. */
    static final double GAP = 1.25, SWEEP = 5;

    /** A body that was hit takes no second hit of the same strength for so many ticks: a rule of the game. */
    public static final int IMMUNE = 10;

    /** Ticks between two hits on the same target: a shorter interval only serves to turn to other targets. */
    public static int pace(int interval) { return Math.max(IMMUNE, interval); }

    /**
     * 0.1.11.462: the damage of one hit of a turret that should be {@code speed} times as fast as without overclockers. What it cannot give
     * as more hits on the same target, because of {@link #IMMUNE}, it gives as a heavier hit. Whole points, rounded up.
     *
     * @param base the damage without overclockers, {@code calm} the interval without them, {@code interval} the one with them
     */
    public static int damage(float base, int calm, int interval, double speed) {
        return (int) Math.ceil(base * speed * pace(interval) / calm - 1.0E-6);
    }

    /**
     * When in its volley a target is shot at that is due at {@code tick} by the sweep, but was hit {@code offset} ticks into the volley that
     * began {@code ago} ticks before this one. Earlier than {@link #IMMUNE} ticks after that hit the shot would be lost. Nobody who would
     * have been hit with all shots at the start of their volleys is missed, and nobody is hit in a volley in which he would not have been.
     *
     * @return ticks after the start of the volley; -1 when it cannot be hit in this volley
     */
    public static int due(int tick, long ago, int offset, int interval) {
        return ago < IMMUNE ? -1 : Math.min(interval - 1, (int) Math.max(tick, offset + IMMUNE - ago));
    }

    /** Ticks after the first shot at which shot {@code shot} (0 is the first) of {@code shots} is fired; always before the next volley. */
    public static int tickOf(int shot, int shots, int interval) {
        if (shot <= 0 || shots <= 1) return 0;
        double sweep = Math.min(SWEEP, interval * (shots - 1.0) / shots);
        return Math.min(interval - 1, (int) Math.round(shot * Math.min(GAP, sweep / (shots - 1))));
    }

    /**
     * Puts the targets in the order of the sweep: round the gun by {@code bearing} (radians), beginning after the widest gap, so that the
     * barrel does not turn through empty directions. The same targets in the same places always give the same order.
     */
    public static <T> void sweep(List<T> targets, ToDoubleFunction<T> bearing) {
        int n = targets.size();
        if (n < 2) return;
        targets.sort(Comparator.comparingDouble(bearing));
        int first = 0;
        double widest = -1;
        for (int i = 0; i < n; i++) {
            double gap = bearing.applyAsDouble(targets.get(i)) - bearing.applyAsDouble(targets.get(i == 0 ? n - 1 : i - 1)) + (i == 0 ? Math.TAU : 0);
            if (gap > widest + 1.0E-9) {
                widest = gap;
                first = i;
            }
        }
        java.util.Collections.rotate(targets, -first);
    }
}
