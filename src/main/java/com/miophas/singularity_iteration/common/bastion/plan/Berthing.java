// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.function.IntPredicate;

/** 0.1.11.483 (BASTION III): which suit of an Armory a bay takes by itself, and what a bay is doing. What one sees of a base follows from that: a bay at work is lit, a dock opens for who comes. */
public final class Berthing {
    private Berthing() { }

    public enum Task {
        /** Nothing belongs here. */
        NONE,
        /** Its suit hangs here and lacks nothing. */
        READY,
        /** Its suit hangs here and is charged or mended. */
        TENDS,
        /** Its suit is out: worn, or as a Wingman. */
        AWAY,
        /** Its Wingman is on the way home. */
        COMES;

        /** Something is being done here. */
        public boolean works() { return this == TENDS || this == COMES; }
    }

    /**
     * @param here  a piece of the suit hangs here
     * @param lacks it takes charge or repair now
     * @param away  the suit is worn, or out as a Wingman
     * @param comes its Wingman flies home and is near
     */
    public static Task task(boolean here, boolean lacks, boolean away, boolean comes) {
        return comes ? Task.COMES : here ? lacks ? Task.TENDS : Task.READY : away ? Task.AWAY : Task.NONE;
    }

    /**
     * The suit that a bay takes by itself when it stands empty, or -1. Bays on the floor begin with the first suit, docks with the last ({@code last}): so the suits one wears hang
     * where one walks, and those that fly hang where they fly from, and nobody has to say which.
     */
    public static int pick(int sets, boolean last, IntPredicate has, IntPredicate free) {
        for (int k = 0; k < sets; k++) {
            int i = last ? sets - 1 - k : k;
            if (has.test(i) && free.test(i)) return i;
        }
        return -1;
    }
}
