// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import net.minecraft.util.Mth;

/** 0.1.11.240 (SlashBlade collab R2): the pattern of {@link SlashLight}, plain numbers (the GameTests check it). */
public final class SlashPattern {
    private SlashPattern() {}

    /** Smooth noise (0..1) that repeats for the same seed. */
    public static float noise(float x, float y, long seed) {
        int ix = Mth.floor(x), iy = Mth.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        return Mth.lerp(fy, Mth.lerp(fx, at(ix, iy, seed), at(ix + 1, iy, seed)), Mth.lerp(fx, at(ix, iy + 1, seed), at(ix + 1, iy + 1, seed)));
    }

    private static float at(int x, int y, long seed) {
        long z = seed * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + y * 0xD1B54A32D192ED03L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return (float) ((z ^ z >>> 31) >>> 40) / 0x1000000;
    }

    /**
     * Brightness (0..1) of a crescent at {@code u} along the sweep (0 its start, 1 its end) and {@code v} across it (0 the
     * outer edge, 1 the inner rim); {@code head}: how far the sweep has come (0..1); {@code fade}: 0 fresh, 1 gone.
     */
    public static float body(float u, float v, float head, float fade, long seed) {
        if (u > head || fade >= 1) return 0;
        float taper = (float) Math.pow(Math.max(0, Mth.sin(Mth.PI * Mth.clamp(u, 0, 1))), 0.7);
        float y = v / Math.max(taper, 0.02F);
        if (y >= 1 || taper <= 0.01F) return 0;
        float thread = noise(u * 5, y * 11, seed) * 0.65F + noise(u * 13, y * 23, seed + 1) * 0.35F;
        float light = (1 - y) * (1 - y) * (0.2F + 1.1F * Mth.clamp((thread - 0.25F) * 2, 0, 1));
        // it breaks up from the inner rim and the start of the sweep
        float holes = noise(u * 9, y * 5, seed + 2) * 0.75F + 0.25F * (1 - y);
        float broken = Mth.clamp((holes - fade * 1.05F + 0.1F) * 5, 0, 1);
        return Mth.clamp(light * broken * Mth.clamp(u * 10, 0, 1) * (1 - fade * 0.5F), 0, 1);
    }
}
