// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import net.minecraft.util.Mth;

/**
 * 0.1.11.246: the nanotube the nano blade draws out of its tip while its slash art is played. Lengths are in units of the
 * blade's model. It runs out with the cut and is back in before the blade goes into its sheath.
 */
public final class NanoThread {
    private NanoThread() {}

    public static final float LENGTH = 120;
    /** Ticks of the art: out from the cut to {@link #OUT}, in from {@link #IN} to {@link #GONE}, when the blade is sheathed. */
    public static final int OUT = CollabBlade.NANO_CUT_TICK + 3, IN = 13, GONE = 17;
    /** The spinneret in the model ({@code tools/models/collab_blades.py}), and how far the thread falls for each unit it runs. */
    public static final float TIP_X = -298.6F, TIP_Y = -26.8F, FALL = 0.19F;

    /** How long it is {@code ticks} into the art. */
    public static float length(float ticks) {
        if (ticks <= CollabBlade.NANO_CUT_TICK || ticks >= GONE) return 0;
        float out = Mth.clamp((ticks - CollabBlade.NANO_CUT_TICK) / (OUT - CollabBlade.NANO_CUT_TICK), 0, 1);
        float in = Mth.clamp((ticks - IN) / (GONE - IN), 0, 1);
        return LENGTH * out * (2 - out) * (1 - in * in);
    }
}
