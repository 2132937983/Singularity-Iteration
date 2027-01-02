// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

/**
 * 0.1.11.483 (BASTION III): the way of a Wingman between his bay or dock and the open air before it. He stands until what holds him has let go, comes out along the axis of the bay and
 * rises; he comes home backwards along the same axis, so that he stands as he left. Pure (java.* only); {@link WingmanPassage} moves him along it.
 *
 * <p>Places are {out, up, aside}: blocks before the bay, over its floor, to its left. Times are ticks; {@code quick}: his owner is in a fight.
 */
public final class BerthWay {
    private BerthWay() { }

    /** Where he hands over to his own flying: as far out and up as {@link Bay#mouth}. */
    public static final double OUT = 1.6, UP = 1.3;
    private static final double HOME = 22, STANDS = 5;

    public static double unlock(boolean quick) { return quick ? 4 : 9; }
    /** Ticks from the call to the place where he hands over. */
    public static double ticks(boolean quick) { return unlock(quick) + (quick ? 7 : 11); }
    public static double homeTicks() { return HOME + STANDS; }

    /** Where he is {@code t} ticks after the call. */
    public static double[] out(double t, boolean quick) {
        double u = Math.pow(clamp((t - unlock(quick)) / (ticks(quick) - unlock(quick))), 1.6);      // faster and faster
        return curve(new double[]{0, 0, 0}, new double[]{.9, 0, 0}, new double[]{OUT, .25, 0}, new double[]{OUT, UP, 0}, u);
    }

    /** Where he is {@code t} ticks after he began his way in from {@code from}: first before the bay, then straight back into it. */
    public static double[] home(double[] from, double t) {
        double u = clamp(t / HOME);
        u = u * u * (3 - 2 * u);
        return curve(from, new double[]{Math.max(OUT, from[0]), Math.max(.3, from[1] * .5), from[2] * .3}, new double[]{OUT, 0, 0}, new double[]{0, 0, 0}, u);
    }

    /** He stands in it, and what holds him may close. */
    public static boolean stands(double t) { return t >= HOME; }

    private static double[] curve(double[] a, double[] b, double[] c, double[] d, double u) {
        double v = 1 - u;
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) out[i] = v * v * v * a[i] + 3 * v * v * u * b[i] + 3 * v * u * u * c[i] + u * u * u * d[i];
        return out;
    }

    private static double clamp(double x) { return Math.max(0, Math.min(1, x)); }
}
