// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

/** The colours of the light a Wingman strikes with, {r, g, b} 0..1. The shapes that stood here until 0.1.11.443 are in the coherent field now. */
public final class PhaseRules {
    private PhaseRules() {}

    public static final float[] CYAN = {0.37F, 0.90F, 1.00F}, VIOLET = {0.65F, 0.55F, 1.00F}, WHITE = {1F, 1F, 1F};

    public static float[] mix(float[] a, float[] b, float k) {
        float t = Float.isFinite(k) ? Math.max(0F, Math.min(1F, k)) : 0F;
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }
}
