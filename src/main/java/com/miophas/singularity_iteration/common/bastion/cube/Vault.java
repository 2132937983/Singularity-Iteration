// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Grip;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.488 (BASTION IV): what moves in the Armory. Shut it is a whole block. When something is to come out, the lock in the middle of its roof sinks, both halves of the roof stand up
 * like the doors of a silo, and the units that lie under them in two sheets of seven by seven come up, take the corners of what rises through the shaft, and make a table under it.
 * Space: blocks, 0 0 0 the middle of its top, its window to +z.
 */
public final class Vault {
    private Vault() { }

    public static final int UNITS = 98;
    public static final float TICKS = 14;
    private static final float HINGE = 6 / 16F, HIGH = .25F / 16, OPEN = 104;

    public static List<Face> lid(boolean right) {
        Form f = new Form().from(right ? .25F : -6, -1.5F, -6);
        float w = 5.75F, k = right ? 0 : w - 2;
        f.box(0, 0, 0, w, 1.25F, 12, Paint.DARK, Paint.WHITE, Paint.FOOT, Paint.FOOT, Paint.EDGE, Paint.FALL);
        f.box(.5F, -.25F, .75F, w - .5F, 0, 11.25F, Paint.D_FALL, null, Paint.D_EDGE, Paint.D_EDGE, Paint.D_FALL, Paint.D_FALL);      // what stiffens it from below
        f.box(k, 1.25F, 4, k + 2, 1.27F, 8, null, Paint.DARK, null, null, null, null);
        float s = right ? w - 1.75F : 1.25F;
        f.box(s, 1.25F, 1.5F, s + .5F, 1.27F, 10.5F, null, Paint.PIT, null, null, null, null);
        f.box(0, 1.25F, 0, w, 1.28F, .5F, null, Paint.LIP, null, null, null, null).box(0, 1.25F, 11.5F, w, 1.28F, 12, null, Paint.FOOT, null, null, null, null);
        return f.faces;
    }

    public static List<Face> lock() { return new Form().box(-1, -1.5F, -1, 1, .25F, 1, Paint.STEEL_DARK, Paint.STEEL_LIT, Paint.STEEL, Paint.STEEL, Paint.STEEL_DARK, Paint.STEEL_DARK).faces; }

    /** q 0..1: the lock goes first. */
    public static Matrix4f lidAt(boolean right, float q) {
        float a = (float) Math.toRadians(OPEN) * Curve.glide(q, .18F, 1) * (right ? -1 : 1), x = right ? HINGE : -HINGE;
        return new Matrix4f().translate(x, -HIGH, 0).rotateZ(-a * -1).translate(-x, HIGH, 0);
    }

    public static Matrix4f lockAt(float q) { return new Matrix4f().translate(0, -Curve.glide(q, 0, .2F) * 4 / 16F, 0).scale(1 - .999F * Curve.span(q, .22F, .3F)); }

    public static float[] rest() {
        float[] p = new float[UNITS * 3];
        for (int i = 0; i < UNITS; i++) { p[i * 3] = (i % 7 - 3) * .102F; p[i * 3 + 1] = -.2F - i / 49 * .102F; p[i * 3 + 2] = (i % 49 / 7 - 3) * .102F; }
        return p;
    }

    /** Seven at each corner of a box; the others are a plate under it, as wide as the shaft. */
    public static float[] holds(Vector3f lo, Vector3f hi) {
        float[] p = new float[UNITS * 3];
        for (int c = 0; c < 8; c++) Swarm.corner(p, c * 7, 7, lo, hi, c);
        for (int i = 56; i < UNITS; i++) { int k = i - 56; p[i * 3] = (k % 7 - 3) * Swarm.CELL; p[i * 3 + 1] = lo.y - .2F; p[i * 3 + 2] = (k / 7 - 2.5F) * Swarm.CELL; }
        return p;
    }

    /** The same corners, and the plate is a band now that goes round it at the height y: it is looked through, and mended. turns: how far its units have walked, in cells. */
    public static float[] scans(Vector3f lo, Vector3f hi, float y, float turns) {
        float[] p = holds(lo, hi);
        int step = (int) Math.floor(turns);
        float k = Curve.glide(turns - step);
        for (int i = 56; i < UNITS; i++) {
            p[i * 3] = Curve.mix(along(i + step, 0), along(i + step + 1, 0), k) * Swarm.CELL;
            p[i * 3 + 1] = y;
            p[i * 3 + 2] = Curve.mix(along(i + step, 1), along(i + step + 1, 1), k) * Swarm.CELL;
        }
        return p;
    }

    /** The forty-two cells of the edge of eleven by twelve. */
    private static float along(int i, int axis) {
        int n = Math.floorMod(i, 42), x, z;
        if (n < 10) { x = n; z = 0; } else if (n < 21) { x = 10; z = n - 10; } else if (n < 31) { x = 31 - n; z = 11; } else { x = 0; z = 42 - n; }
        return axis == 0 ? x - 5 : z - 5.5F;
    }

    /** One of the six bars in its window, as high as the suit behind it is ready. 0..1; five steps. */
    public static List<Face> bar(int i, float high) {
        float u = 2.9F + i * 1.75F + .35F - 8;
        return new Form().what(Face.LIT).box(u, -9.75F, 6.85F, u + .75F, -9.75F + Math.max(.3F, 3.75F * Math.min(1, high)), 6.85F, null, null, null, Paint.LIGHT, null, null).faces;
    }
}
