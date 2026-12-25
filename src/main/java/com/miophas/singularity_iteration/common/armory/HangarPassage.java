// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

/**
 * 0.1.11.445: the way of a Wingman between its bay in the full-size hall and the open. It stands until its locks are open, comes
 * out level along the axis of its bay, and climbs through the ring faster and faster; under a roof it leaves through the open
 * front instead. It comes home the same way, backwards into its bay, so that it stands as it left. Pure (java.* only).
 *
 * <p>Times are ticks. {@code quick}: its owner is in a fight, so everything is shorter; nothing is left out.
 */
public final class HangarPassage {
    private HangarPassage() {}

    /** Up through the ring, or out of the open front of a hall that has a roof close over it. */
    public enum Exit { RING, FRONT }

    /** The feet over the underside of the pad when it hands over to its own flying (over the ring, whose top is at 5.9). */
    public static final double TOP = 7.4;
    /** The same for the open front: how far before the pad, how high. */
    public static final double AHEAD = 3.6, FRONT_UP = 1.9;
    /** Ticks between two Wingmen on the way, and how long one that comes home keeps it to itself. */
    public static final int GAP = 11, QUICK_GAP = 8, HOME_GAP = 34;
    private static final double RISE_FROM = 0.55, POWER = 2.2, FRONT_POWER = 1.7, SLOWER = 1.4;

    public static double unlock(boolean quick) { return quick ? 5 : 10; }
    private static double level(boolean quick) { return quick ? 10 : 14; }
    private static double climb(boolean quick) { return quick ? 9 : 12; }

    /** Ticks from the call to the point where it hands over. */
    public static double ticks(boolean quick) { return unlock(quick) + level(quick) + climb(quick); }

    /** Ticks of the way home. */
    public static double homeTicks() { return ticks(false) * SLOWER; }

    /** Where it hands over, {x, y, z} from the middle of the underside of the pad, before the hall is turned. */
    public static double[] gate(Exit exit) { return exit == Exit.RING ? new double[]{0, TOP, 0} : new double[]{0, FRONT_UP, -AHEAD}; }

    /** The point {@code t} ticks after the call, in the same measure. */
    public static double[] out(int bay, double t, boolean quick, Exit exit) {
        double[] from = HangarHall.stand(bay);
        if (exit == Exit.FRONT) {
            double u = clamp((t - unlock(quick)) / (ticks(quick) - unlock(quick))), e = Math.pow(u, FRONT_POWER), n = 1 - e;
            double[] mouth = HangarHall.before(bay, 2.3, from[1]);
            double a = n * n * n, b = 3 * n * n * e, c = 3 * n * e * e, d = e * e * e;
            return new double[]{a * from[0] + b * mouth[0], from[1] + (FRONT_UP - from[1]) * ease(e), a * from[2] + b * mouth[2] - c * 0.9 - d * AHEAD};
        }
        double s = ease((t - unlock(quick)) / level(quick)), begin = unlock(quick) + RISE_FROM * level(quick);
        return new double[]{from[0] * (1 - s), from[1] + (TOP - from[1]) * Math.pow(clamp((t - begin) / (ticks(quick) - begin)), POWER), from[2] * (1 - s)};
    }

    /** The point {@code t} ticks after it began its way in. */
    public static double[] home(int bay, double t, Exit exit) { return out(bay, ticks(false) - Math.max(0, t) / SLOWER, false, exit); }

    /** Blocks a tick where it hands over. */
    public static double speed(boolean quick, Exit exit) {
        double all = ticks(quick) - unlock(quick);
        return exit == Exit.FRONT ? 3 * (AHEAD - 0.9) * FRONT_POWER / all : (TOP - 1 - HangarHall.SUIT_UP) * POWER / (all - RISE_FROM * level(quick));
    }

    /** How far it has turned from the way it stood (0) to the way it means to fly (1). */
    public static double turned(double t, boolean quick) { return ease((t - unlock(quick) - level(quick)) / climb(quick)); }

    private static double clamp(double x) { return Math.max(0, Math.min(1, x)); }

    private static double ease(double x) {
        double t = clamp(x);
        return t * t * (3 - 2 * t);
    }
}
