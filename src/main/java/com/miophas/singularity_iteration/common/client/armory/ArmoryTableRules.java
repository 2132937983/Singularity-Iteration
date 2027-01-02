// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

/**
 * 0.1.11.290, 0.1.11.488: the rules of what an Armory shows. Pure (java.* only). One suit at a time: after a unit install that suit stays for {@link #INSTALL_TICKS}; otherwise the stored
 * suits take turns, {@link #TURN_TICKS} each ({@link #featured}). In its window each suit has a bar ({@link #bar}).
 */
public final class ArmoryTableRules {
    private ArmoryTableRules() {}

    /** Ticks a stored suit stays on the table (one turn of the hologram). */
    public static final int TURN_TICKS = 200;
    /** Ticks the installed suit stays over the roof after a unit install; the units work for {@link #INSTALL_WORK} of them. */
    public static final int INSTALL_TICKS = 100, INSTALL_WORK = 50;
    /** Hologram scale (an armour stand is two blocks tall). */
    public static final float HOLO_SCALE = 0.42F;
    public static final int EMPTY = 0, HOME = 1, OUT = 2, WORKING = 3;
    /** 0.1.11.304 (Wingman combat C1): shot down, under repair (a slow green breath). */
    public static final int REPAIR = 4;

    /**
     * Suit shown at game time {@code time}: the suit that got a unit within {@link #INSTALL_TICKS}, else the stored suits
     * ({@code stored} bit per suit) in turn, else -1.
     */
    public static int featured(int stored, int installSet, long installTime, long time) {
        if (installSet >= 0 && time - installTime >= 0 && time - installTime < INSTALL_TICKS) return installSet;
        int n = Integer.bitCount(stored & 0x3F);
        if (n == 0) return -1;
        int k = (int) Math.floorMod(time / TURN_TICKS, (long) n);
        for (int set = 0; set < 6; set++) {
            if ((stored >> set & 1) == 0) continue;
            if (k-- == 0) return set;
        }
        return -1;
    }

    /** Status light of a suit: out as a Wingman, being serviced, stored, or empty. */
    public static int status(boolean stored, boolean wingman, boolean servicing) {
        return status(stored, wingman, servicing, false);
    }

    /** 0.1.11.304: as {@link #status(boolean, boolean, boolean)}; a suit shot down shows {@link #REPAIR} while it is repaired. */
    public static int status(boolean stored, boolean wingman, boolean servicing, boolean repairing) {
        if (wingman) return OUT;
        if (repairing && stored) return REPAIR;
        if (!stored) return EMPTY;
        return servicing ? WORKING : HOME;
    }

    /** 0.1.11.488: how high the bar of a suit stands, 0..1 in five steps; -1: there is no suit. A suit that is out or shot down keeps the lowest: its place is taken, and nothing is ready in it. */
    public static float bar(int status, float ready) {
        return status == EMPTY ? -1 : status == OUT || status == REPAIR ? .08F : Math.max(.2F, Math.round(5 * Math.max(0, Math.min(1, ready))) / 5F);
    }

    /** True while the units work for an install at {@code age} ticks. */
    public static boolean installing(long age) {
        return age >= 0 && age < INSTALL_WORK;
    }
}
