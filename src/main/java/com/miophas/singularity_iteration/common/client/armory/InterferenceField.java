// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import net.minecraft.util.Mth;

/**
 * 0.1.11.241 (SlashBlade collab R3): the interference of the quantum blade's paths on the ground, plain numbers (the GameTests
 * check it). Every path is a source of waves; the paths to one target add up as waves do, and where N of them are in phase
 * the intensity is N squared, 1 here. Each wave is set so that its target is such a place ({@code lock} 1); before that
 * their phases drift and so do the fringes. One path alone has nothing to interfere with and gives only a faint light. Paths to different targets are different outcomes: their intensities add, they
 * do not interfere.
 */
public final class InterferenceField {
    /** Blocks from one crest to the next. */
    public static final float WAVELENGTH = 1.1F;
    private static final float K = Mth.TWO_PI / WAVELENGTH;

    private final float[] x, z, phase;
    private final int[] group;
    private final float[] targetX, targetZ, weight;
    private final float reach;
    // of every pixel: each source's wave (cosine and sine, times its strength) and each group's share of the light
    private float[][] cos, sin, share;

    /** {@code x}, {@code z}: the sources; {@code group}: the target of each; {@code reach}: how far from a target it shows. */
    public InterferenceField(float[] x, float[] z, int[] group, float[] targetX, float[] targetZ, float reach) {
        this.x = x;
        this.z = z;
        this.group = group;
        this.targetX = targetX;
        this.targetZ = targetZ;
        this.reach = reach;
        this.phase = new float[x.length];
        this.weight = new float[targetX.length];
        int[] count = new int[targetX.length];
        for (int g : group) count[g]++;
        for (int g = 0; g < weight.length; g++) weight[g] = weight(count[g]);
        for (int i = 0; i < x.length; i++) phase[i] = -K * distance(x[i], z[i], targetX[group[i]], targetZ[group[i]]);
    }

    /** How much of its light {@code paths} paths to one target show. */
    public static float weight(int paths) { return paths <= 1 ? 0.1F : paths == 2 ? 0.6F : 1; }

    private static float distance(float ax, float az, float bx, float bz) {
        return (float) Math.sqrt((ax - bx) * (ax - bx) + (az - bz) * (az - bz));
    }

    /** Waves grow weaker with distance. */
    private static float strength(float r) { return 1 / (float) Math.sqrt(r + 0.6F); }

    /** What is left of source {@code i}'s drift. */
    private static float drift(int i, float lock, float time) {
        return (1 - lock) * ((i * 0.618F % 1) * 18 + time * (0.12F + 0.05F * (i % 4)));
    }

    /** Fades out round a target. */
    private float window(int target, float px, float pz) {
        float d = distance(px, pz, targetX[target], targetZ[target]) / reach;
        return d >= 1 ? 0 : (1 - d * d) * (1 - d * d) * weight[target];
    }

    /** The intensity (0..1) at a point. */
    public float at(float px, float pz, float lock, float time) {
        float total = 0;
        for (int g = 0; g < targetX.length; g++) {
            float re = 0, im = 0, sum = 0;
            for (int i = 0; i < x.length; i++) {
                if (group[i] != g) continue;
                float r = distance(px, pz, x[i], z[i]), a = strength(r), angle = K * r + phase[i] + drift(i, lock, time);
                re += a * (float) Math.cos(angle);
                im += a * (float) Math.sin(angle);
                sum += a;
            }
            if (sum > 0) total += (re * re + im * im) / (sum * sum) * window(g, px, pz);
        }
        return Math.min(1, total);
    }

    /** Works out what does not change for a square of {@code size} pixels, {@code side} blocks wide from {@code x0}, {@code z0}. */
    public void prepare(int size, float x0, float z0, float side) {
        int n = size * size;
        cos = new float[x.length][n];
        sin = new float[x.length][n];
        share = new float[targetX.length][n];
        for (int p = 0; p < n; p++) {
            float px = x0 + (p % size + 0.5F) * side / size, pz = z0 + (p / size + 0.5F) * side / size;
            for (int i = 0; i < x.length; i++) {
                float r = distance(px, pz, x[i], z[i]), a = strength(r), angle = K * r + phase[i];
                cos[i][p] = a * (float) Math.cos(angle);
                sin[i][p] = a * (float) Math.sin(angle);
                share[group[i]][p] += a;
            }
            for (int g = 0; g < share.length; g++)
                share[g][p] = share[g][p] > 0 ? window(g, px, pz) / (share[g][p] * share[g][p]) : 0;
        }
    }

    /** The intensity of every pixel {@link #prepare} worked out, as {@link #at}. */
    public void fill(float[] out, float lock, float time) {
        int n = out.length;
        java.util.Arrays.fill(out, 0);
        float[] re = new float[n], im = new float[n];
        for (int g = 0; g < share.length; g++) {
            java.util.Arrays.fill(re, 0);
            java.util.Arrays.fill(im, 0);
            boolean any = false;
            for (int i = 0; i < x.length; i++) {
                if (group[i] != g) continue;
                any = true;
                float d = drift(i, lock, time), c = (float) Math.cos(d), s = (float) Math.sin(d);
                float[] wc = cos[i], ws = sin[i];
                for (int p = 0; p < n; p++) {
                    re[p] += wc[p] * c - ws[p] * s;
                    im[p] += ws[p] * c + wc[p] * s;
                }
            }
            if (!any) continue;
            float[] w = share[g];
            for (int p = 0; p < n; p++) out[p] += (re[p] * re[p] + im[p] * im[p]) * w[p];
        }
        for (int p = 0; p < n; p++) out[p] = Math.min(1, out[p]);
    }

    /** The light of an intensity, packed as NativeImage keeps it (alpha, blue, green, red): violet, then cyan, then white. */
    public static int colour(float i) {
        float b = i * i * (3 - 2 * i);
        float r = Mth.clamp(0.16F * i + 1.1F * Math.max(0, i - 0.55F), 0, 1), g = Mth.clamp(0.05F * i + 0.95F * b, 0, 1), bl = Mth.clamp(1.25F * i, 0, 1);
        return 0xFF000000 | Math.round(bl * 255) << 16 | Math.round(g * 255) << 8 | Math.round(r * 255);
    }
}
