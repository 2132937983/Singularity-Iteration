// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

/**
 * The heat of the steam boiler (0.1.11.455, taken out of its block entity): water that boils, metal that keeps heat, and how much
 * heat it lets in.
 *
 * <p>A boiler takes what this tick's steam needs, and what brings it {@link #MARGIN} °C above the boiling point. What it has stored
 * above the boiling point makes steam at the same price, so nothing is lost and it steams on for a while without a source. Heat that
 * has to go somewhere, that of hot reactor coolant, is taken beyond that: the feed water carries {@link #DUMP} HU per mB away, as it
 * always did.
 */
public final class BoilerHeat {
    private BoilerHeat() { }

    /** °C per HU. 0.1.11.455: 4 times as fast (0.0005 before): 40,000 HU to boiling, not 160,000. */
    public static final float DEGREES_PER_HU = 2.0E-3F;
    /** °C above the boiling point up to which it takes heat. */
    public static final float MARGIN = 20;
    /** The most HU that a tick uses. */
    public static final int MOST = 1200;
    /** HU that a mB of feed water carries away from a boiler above its margin. */
    public static final int DUMP = 200;

    /** @param water mB that became steam; @param celsius the temperature after the tick */
    public record Step(int water, double celsius) { }

    /**
     * HU it lets in now, {@code held} HU of this tick already there.
     *
     * @param feed   mB of water that it may boil in this tick
     * @param cooler the heat comes from something that must lose it
     */
    public static long room(double celsius, double boiling, double huPerMb, int feed, long held, boolean cooler) {
        double line = (boiling + MARGIN - celsius) / DEGREES_PER_HU, use = feed * (huPerMb + (cooler ? DUMP : 0));
        return Math.clamp((long) Math.ceil(line + use) - held, 0L, Math.max(0L, MOST - held));
    }

    /** Whether it can boil without a source: it holds the heat of at least one mB of steam. */
    public static boolean steamsOn(double celsius, double boiling, double huPerMb, int feed) {
        return feed > 0 && (celsius - boiling) / DEGREES_PER_HU >= huPerMb;
    }

    /** One tick with {@code hu} let in and at most {@code feed} mB of water to boil. */
    public static Step step(double celsius, double boiling, double huPerMb, long hu, int feed) {
        double above = celsius - boiling, have = hu + (Math.abs(above) < 1.0E-4 ? 0 : above / DEGREES_PER_HU);
        int water = have <= 0 ? 0 : (int) Math.min(feed, (Math.min(have, MOST) + 1.0E-3) / huPerMb);
        double after = celsius + (hu - water * huPerMb) * DEGREES_PER_HU, over = (after - boiling - MARGIN) / DEGREES_PER_HU;
        if (over > 0 && water > 0) after -= Math.min(over, (double) water * DUMP) * DEGREES_PER_HU;
        return new Step(water, after);
    }
}
