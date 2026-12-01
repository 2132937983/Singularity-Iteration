// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import net.minecraft.util.Mth;

/** 0.1.11.239 (SlashBlade collab R1): how the halves of a split model move, by the age in ticks (as in the SA demo). */
public final class SplitMotion {
    private SplitMotion() {}

    /** Ticks until both halves have burnt away: as the death's smoke (tick 20) rises. */
    public static final int LIFE = 21;
    private static final float BURN = 11;

    /** How far the upper half has slid down the cut, for a model 0.6 blocks wide: a quick slip, a moment's rest, then it falls. */
    public static float slide(float age) {
        float fall = Math.max(0, age - 3) / 13F;
        return 0.34F * easeOut(age / 5F) + 1.05F * fall * fall;
    }

    /** How far the upper half has dropped besides. */
    public static float drop(float age) {
        float t = Math.max(0, age - 8) / 11F;
        return 0.45F * t * t;
    }

    /** How far a loose piece has fallen, for a piece {@code height} over the ground. */
    public static float fall(float age, float height) {
        float t = Math.max(0, age - 1);
        return Math.min(Math.max(0, height), 0.03F * t * t);
    }

    /** How far it has tipped over, in radians. */
    public static float tip(float age) {
        float t = Math.max(0, age - 4) / 14F;
        return Math.min(1.3F, 0.04F * easeOut(age / 5F) + 1.1F * t * t);
    }

    /** How much of each half has burnt away from the cut outward (0..1). */
    public static float burn(float age) {
        float t = Mth.clamp((age - BURN) / (LIFE - BURN), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Glow of the cut faces (1 at the split, cooling; bright again while they burn). */
    public static float heat(float age) {
        float cooling = Mth.clamp(1 - age / 20F, 0, 1);
        float burning = 0.8F * Mth.clamp((age - BURN + 3) / 5F, 0, 1);
        return Math.max(cooling * cooling, burning);
    }

    /** The slide and the drop grow with the model's width, within limits. */
    public static float scale(float width) { return Mth.clamp(width / 0.6F, 0.6F, 3F); }

    private static float easeOut(float t) {
        float k = 1 - Mth.clamp(t, 0, 1);
        return 1 - k * k * k;
    }
}
