// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

/** 0.1.12 prototype (FORGE): how a component goes from one end of its way to the other. */
public final class Ease {
    private Ease() { }

    /** LINE: as it is. GLIDE: starts and stops softly. CLACK: falls shut and rebounds a little. SNAP: fast first, then it settles. WAVE: a full swing, for what goes to and fro. SLAM: gathers speed until it hits. */
    public static final String[] NAMES = {"line", "glide", "clack", "snap", "wave", "slam"};

    public static float of(int kind, float x, boolean bounded) {
        if (bounded) x = x < 0 ? 0 : x > 1 ? 1 : x;
        return switch (kind) {
            case 1 -> { float u = x < 0 ? 0 : x > 1 ? 1 : x; yield u * u * u * (u * (u * 6 - 15) + 10); }
            case 2 -> x >= 1 ? 1 : x <= 0 ? 0 : 1 - (float) (Math.exp(-7 * x) * Math.cos(x * 9.5) * (1 - x));
            case 3 -> 1 - (1 - x) * (1 - x) * (1 - x);
            case 4 -> (float) Math.sin(x * 6.283185307F);
            case 5 -> x * x * (0.3F + 0.7F * x);
            default -> x;
        };
    }
}
