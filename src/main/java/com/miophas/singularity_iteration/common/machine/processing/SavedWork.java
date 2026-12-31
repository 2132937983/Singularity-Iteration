// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

/** 0.1.11.455: work that an older version saved against another length of the operation: the player keeps the share that was done. */
public final class SavedWork {
    private SavedWork() { }

    /**
     * {@code done} of {@code was} ticks as ticks of {@code now}. What was finished stays finished; what was not stays below the end.
     *
     * @return -1 when {@code done} was no work of such an operation (the save is damaged)
     */
    public static int scaled(int done, int was, int now) {
        if (was <= 0 || now <= 0 || done < 0 || done > was) return -1;
        return done == was ? now : (int) Math.min(now - 1L, (long) done * now / was);
    }
}
