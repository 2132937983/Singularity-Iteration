// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

/**
 * 0.1.11.312 (Wingman audit P12): the service record of a suit, kept by its Armory: kills, sorties and times shot down over
 * all its flights, and the veteran rank the kills give. The rank is for show only: it changes nothing in a fight.
 */
public final class WingmanRank {
    private WingmanRank() {}

    /** Kills for each rank: recruit, regular, veteran, ace, legend. */
    public static final int[] KILLS = {0, 10, 50, 150, 400};
    public static final int MAX = KILLS.length - 1;

    /** The rank of a suit with {@code kills} kills in all. */
    public static int of(int kills) {
        int r = 0;
        for (int i = 1; i < KILLS.length; i++) if (kills >= KILLS[i]) r = i;
        return r;
    }

    /** Kills still needed for the next rank, or -1 at the top. */
    public static int toNext(int kills) {
        int r = of(kills);
        return r >= MAX ? -1 : KILLS[r + 1] - kills;
    }

    public static String key(int rank) { return "gui.siteration.wingman.rank." + Math.max(0, Math.min(MAX, rank)); }

    /** The record columns: kills, sorties, times shot down. */
    public static final int KILL = 0, SORTIE = 1, DOWN = 2, COLUMNS = 3;
}
