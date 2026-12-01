// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * 0.1.11.241 (SlashBlade collab R3): cutting a model's faces into small tiles and moving them apart, on plain numbers (the
 * GameTests check it). Vertices are those of {@link SplitClip}.
 */
public final class ShatterTiles {
    private ShatterTiles() {}

    /** Ticks until the last tile is gone: as the death's smoke (tick 20) rises. */
    public static final int LIFE = 20;
    private static final int STRIDE = SplitClip.STRIDE, MAX_SIDE = 8;

    /** The tiles, at most {@code size} wide, of a four-cornered face; any other face is one tile. */
    public static List<float[]> tiles(float[] face, float size) {
        List<float[]> out = new ArrayList<>();
        if (face.length != 4 * STRIDE) {
            out.add(face);
            return out;
        }
        int nu = parts(face, 0, 1, size), nv = parts(face, 1, 2, size);
        for (int i = 0; i < nu; i++)
            for (int j = 0; j < nv; j++) {
                float[] tile = new float[4 * STRIDE];
                corner(face, i / (float) nu, j / (float) nv, tile, 0);
                corner(face, (i + 1) / (float) nu, j / (float) nv, tile, 1);
                corner(face, (i + 1) / (float) nu, (j + 1) / (float) nv, tile, 2);
                corner(face, i / (float) nu, (j + 1) / (float) nv, tile, 3);
                out.add(tile);
            }
        return out;
    }

    private static int parts(float[] f, int a, int b, float size) {
        float l = 0;
        for (int k = 0; k < 3; k++) {
            float d = f[a * STRIDE + k] - f[b * STRIDE + k];
            l += d * d;
        }
        return Mth.clamp(Mth.ceil(Math.sqrt(l) / size - 1.0E-3), 1, MAX_SIDE);
    }

    private static void corner(float[] f, float u, float v, float[] out, int at) {
        for (int k = 0; k < STRIDE; k++)
            out[at * STRIDE + k] = Mth.lerp(v, Mth.lerp(u, f[k], f[STRIDE + k]), Mth.lerp(u, f[3 * STRIDE + k], f[2 * STRIDE + k]));
    }

    /** When a tile leaves (its {@code chance} is 0..1). */
    public static float leaves(float chance) { return 1 + chance * 9; }

    /** How far it has drifted, for a model 0.6 blocks wide. */
    public static float drift(float age, float chance) {
        float t = Math.max(0, age - leaves(chance));
        return 0.05F * t + 0.006F * t * t;
    }

    /** How much of its size it still has (0..1). */
    public static float size(float age, float chance) { return Mth.clamp(1 - (age - leaves(chance)) / 10, 0, 1); }
}
