// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): how the units take hold of a thing and how they travel. A unit has a home in a wall. Called to a task, a group leaves its homes, closes up into one block,
 * goes one way together and opens out into its places; the last ones lag behind, and that is their weight. Eight groups of seven hold a box by its corners, along the strokes of
 * {@link Ink#corners}: what they hold stays in sight.
 */
public final class Grip {
    private Grip() { }

    /** How far apart units stand, and how large one is, in blocks. */
    public static final float CELL = .1F, SIZE = .088F;
    /** Units at one corner: one in it, two along each edge. */
    public static final int CORNER = 7;
    private static final int[][] PLACES = {{0, 0, 0}, {1, 0, 0}, {2, 0, 0}, {0, 1, 0}, {0, 2, 0}, {0, 0, 1}, {0, 0, 2}};

    /** The places at corner c (bit i: the far side of axis i) of a box in the space m: seven times xyz. */
    public static float[] corner(Matrix4f m, Vector3f lo, Vector3f hi, int c) {
        float[] out = new float[CORNER * 3];
        Vector3f p = new Vector3f();
        for (int k = 0; k < CORNER; k++) {
            for (int i = 0; i < 3; i++) {
                boolean far = (c >> i & 1) != 0;
                float in = PLACES[k][i] * CELL - CELL * .6F;
                p.setComponent(i, far ? hi.get(i) - in : lo.get(i) + in);
            }
            m.transformPosition(p);
            out[k * 3] = p.x; out[k * 3 + 1] = p.y; out[k * 3 + 2] = p.z;
        }
        return out;
    }

    /** Homes in a wall of units: rows of `wide`; m: the wall, its front +z; x, y: the middle of the lowest row, in blocks. */
    public static float[] homes(Matrix4f m, float x, float y, int count, int wide) {
        float[] out = new float[count * 3];
        Vector3f p = new Vector3f();
        for (int i = 0; i < count; i++) {
            m.transformPosition(p.set(x + (i % wide - (wide - 1) / 2F) * .125F, y + i / wide * .125F, .05F));
            out[i * 3] = p.x; out[i * 3 + 1] = p.y; out[i * 3 + 2] = p.z;
        }
        return out;
    }

    public static Vector3f middle(float[] places) {
        Vector3f m = new Vector3f();
        for (int i = 0; i < places.length; i += 3) m.add(places[i], places[i + 1], places[i + 2]);
        return m.mul(3F / places.length);
    }

    /** Of the whole task: how far the last unit lags, and the part in which a group closes up and, at the other end, opens. */
    private static final float LAG = .16F, GATHER = .22F;

    /**
     * A group on its way from its places A to its places B. way: from the middle of A to the middle of B. k 0..1: how far the task is; at 1 all are at B. turn0, turn: how they stand in both (their fronts are their z).
     * heart: how bright they are while they work; at rest they are dim.
     */
    public static void travel(Ink ink, float[] a, float[] b, Path way, float k, Quaternionf turn0, Quaternionf turn, float white, float heart) {
        int n = a.length / 3, side = (int) Math.ceil(Math.cbrt(n) - 1e-6);
        float h = (side - 1) / 2F;
        Vector3f ma = middle(a), mb = middle(b), at = new Vector3f();
        for (int i = 0; i < n; i++) {
            float t = Curve.clamp(k * (1 + LAG) - LAG * i / n);
            float gather = Curve.glide(t, 0, GATHER), open = Curve.glide(t, 1 - GATHER, 1);
            way.on(Curve.glide(t), at);
            float[] block = {(i % side - h) * CELL, (i / side % side - h) * CELL, (i / side / side - h) * CELL};
            for (int c = 0; c < 3; c++) {
                float from = Curve.mix(a[i * 3 + c] - ma.get(c), block[c], gather);
                at.setComponent(c, at.get(c) + Curve.mix(from, b[i * 3 + c] - mb.get(c), open));
            }
            ink.unit(at.x, at.y, at.z, new Quaternionf(turn0).slerp(turn, Curve.glide(t)), SIZE, white, Curve.mix(.25F, heart, Math.min(1, t * 8)));
        }
    }
}
