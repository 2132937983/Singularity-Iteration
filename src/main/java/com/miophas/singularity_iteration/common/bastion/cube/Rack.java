// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Grip;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.488 (BASTION IV): a row of racks: weapons, tools and instruments behind a wall. Each block holds one thing; blocks beside each other share their length, so a long rifle lies
 * there as long as it is when its neighbours are empty or short. Shut it is a wall. It opens like a chest of tools: the lower half comes down and is a tray, the upper half goes up and
 * is a roof with a lamp under it, and the things lie in the light between them.
 *
 * <p>Space of the row: blocks; x along it to the right of who looks at it, y up, z out of the wall to who looks, 0 0 0 the lower left corner of the front.
 * A thing has the space of what is held: its working end to -z, its grip at 0 0 0. In the row it lies with its working end to the left.
 */
public final class Rack {
    private Rack() { }

    /** Most blocks that share their length. */
    public static final int LONGEST = 8;
    /** Pixels: how deep the cavity is, where a thing lies in it, how high it may be there. */
    public static final float DEEP = 12, LIES = 3.25F, ROOM = 11, BETWEEN = 2;
    /** As far as a machine fills a row: below this size it looks for another. */
    public static final float EASY = .7F;

    /** Where the things of a row lie and how large they are. lengths: along the row, blocks, as they are; 0: nothing there. middles: blocks along the row. */
    public record Lay(float[] middles, float size) { }

    public static Lay lay(float[] lengths) {
        int n = 0;
        float all = 0, most = 0;
        for (float l : lengths) if (l > 0) { n++; all += l; most = Math.max(most, l); }
        float gap = BETWEEN / 16, free = lengths.length - gap * (n + 1);
        float size = n == 0 ? 1 : Math.min(1, free / all), at = gap + (n == 0 ? 0 : (free - all * size) / (n + 1)), pad = n == 0 ? 0 : (free - all * size) / (n + 1);
        float[] mid = new float[lengths.length];
        for (int i = 0; i < lengths.length; i++) { if (lengths[i] <= 0) continue; float w = lengths[i] * size; mid[i] = at + w / 2; at += w + gap + pad; }
        return new Lay(mid, size);
    }

    /** How large a thing is in the row: no longer than its share, and it fits into the cavity. */
    public static float size(Lay lay, Vector3f lo, Vector3f hi) { return Math.min(lay.size, Math.min(ROOM / 16 / Math.max(.01F, hi.y - lo.y), (DEEP - 1) / 16 / Math.max(.01F, hi.x - lo.x))); }

    /** From the space of a thing to that of the row, without its size. out: blocks it has come to who looks. */
    public static Matrix4f lies(float middle, float size, Vector3f lo, Vector3f hi, float out) {
        float thick = (hi.x - lo.x) * size;
        return new Matrix4f().translate(middle - (lo.z + hi.z) / 2 * size, LIES / 16 - lo.y * size, -(DEEP / 16 - Math.max(.0F, (DEEP / 16 - thick) / 2)) + hi.x * size + out).rotateY((float) Math.PI / 2);
    }

    /** The way from its left end to its right one, for a side it looks to. */
    public static int[] along(int side) { return Pen.U[side].clone(); }

    /** The row that a block belongs to: blocks along it before and after this one. */
    public static int[] row(Field f, int x, int y, int z) {
        int c = f.at(x, y, z), side = Cell.face(c);
        int[] u = Pen.U[side];
        int[] out = new int[2];
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? -1 : 1;
            while (out[k] < LONGEST * 4 && Cell.what(f.at(x + u[0] * s * (out[k] + 1), y, z + u[2] * s * (out[k] + 1))) == Cell.RACK && Cell.face(f.at(x + u[0] * s * (out[k] + 1), y, z + u[2] * s * (out[k] + 1))) == side) out[k]++;
        }
        if (out[0] + out[1] + 1 <= LONGEST) return out;
        int i = out[0] % LONGEST, n = Math.min(LONGEST, out[0] - i + LONGEST > out[0] + out[1] + 1 ? out[0] + out[1] + 1 - (out[0] - i) : LONGEST);      // a longer wall falls into rows of eight
        return new int[]{i, n - 1 - i};
    }

    /** From the space of a row to the world: the lower left corner of its front, for the block at its left end. */
    public static Matrix4f space(int x, int y, int z, int side) {
        int[] u = Pen.U[side], n = Cell.STEP[side];
        float ox = x + (n[0] > 0 || u[0] < 0 ? 1 : 0), oz = z + (n[2] > 0 || u[2] < 0 ? 1 : 0);
        return new Matrix4f(u[0], 0, u[2], 0, 0, 1, 0, 0, n[0], 0, n[2], 0, ox, y, oz, 1);
    }

    /** Units of a row: one for each place along it, two deep, two high, in the bottom of the cavity. */
    public static float[] homes(Matrix4f row, int blocks, int group) {
        int wide = blocks * 9;
        float[] out = new float[Grip.CORNER * 3];
        Vector3f p = new Vector3f();
        for (int i = 0; i < Grip.CORNER; i++) {
            int k = group * Grip.CORNER + i, a = k % wide, b = k / wide;
            row.transformPosition(p.set(blocks / 2F + (a - (wide - 1) / 2F) * .105F, .125F, -.66F + b * .105F));
            out[i * 3] = p.x; out[i * 3 + 1] = p.y; out[i * 3 + 2] = p.z;
        }
        return out;
    }

    /** One place of a row, for a thing with this box. */
    public static Handover.Rest rest(int blocks, float middle, float size, Vector3f lo, Vector3f hi) {
        Vector3f a = new Vector3f(lo), b = new Vector3f(hi);
        return new Handover.Rest() {
            @Override public Matrix4f lies(float out) { return Rack.lies(middle, size, a, b, out * OUT); }
            @Override public float size() { return size; }
            @Override public float[] homes(Matrix4f row, int group) { return Rack.homes(row, blocks, group); }
        };
    }

    /** How far a thing comes out before it is handed over: over the tray. */
    public static final float OUT = .72F;

    // ------------------------------------------------------------------ what moves
    /** Pixels: a flap is so thick, and turns about the edge of its row. */
    public static final float THICK = 1.5F, HINGE = .25F;
    /** Degrees: the tray lies flat, the roof a little higher than that. */
    private static final float TRAY = 90, ROOF = 96;

    /** What turns: the tray and the roof, in the space of the row, where they are while it is shut. */
    public record Flaps(List<Face> tray, List<Face> roof) { }

    public static Flaps flaps(Field f, int x, int y, int z) {
        int[] r = row(f, x, y, z);
        int side = Cell.face(f.at(x, y, z)), n = r[0] + 1 + r[1];
        int[] u = Pen.U[side];
        int x0 = x - u[0] * r[0], z0 = z - u[2] * r[0];
        Matrix4f to = space(x0, y, z0, side).invert();
        List<Face> tray = new ArrayList<>(), roof = new ArrayList<>();
        for (int k = 0; k < 2; k++) {
            List<Face> out = k == 0 ? tray : roof;
            Vector3f v = new Vector3f();
            Skin skin = new Skin(f, q -> {
                float[] p = q.p().clone();
                for (int i = 0; i < 4; i++) { to.transformPosition(v.set(p[i * 3], p[i * 3 + 1], p[i * 3 + 2])); p[i * 3] = v.x; p[i * 3 + 1] = v.y; p[i * 3 + 2] = v.z; }
                out.add(new Face(p, q.uv(), q.open(), Cell.SOUTH, q.what()));
            });
            for (int i = 0; i < n; i++) skin.flap(x0 + u[0] * i, y, z0 + u[2] * i, k);
        }
        for (int k = 0; k < 2; k++) {      // the backs: a tray with a rim, a roof with a line of light
            Form b = new Form();
            float lo = k * 8 + .25F, hi = lo + 7.5F, w = n * 16 - .25F;
            b.box(.25F, lo, -THICK, w, hi, 0, Paint.FOOT, Paint.LIP, Paint.DARK, null, Paint.EDGE, Paint.FALL);
            if (k == 0) { b.bar(.25F, hi - 1, -THICK - .75F, w, hi, -THICK, true); for (int i = 0; i < n; i++) b.box(i * 16 + 2, 3, -THICK - .1F, i * 16 + 14, 5, -THICK, null, null, Paint.D_PIT, null, null, null); }
            else for (int i = 0; i < n; i++) b.what(Face.LIT).box(i * 16 + 2, 12.5F, -THICK - .25F, i * 16 + 14, 13.5F, -THICK, null, null, Paint.LIGHT, null, null, null).what(Face.PLAIN);
            (k == 0 ? tray : roof).addAll(b.faces);
        }
        return new Flaps(tray, roof);
    }

    /** How far the flaps have turned, 0..1 of the time: they unlatch, swing and come to rest with their weight. */
    public static float turn(float q, boolean roof) { return q >= 1 ? 1 : Curve.glide(q, roof ? .04F : .12F, roof ? .86F : 1); }

    /** Where a flap is in the space of its row. */
    public static Matrix4f swings(float q, boolean roof) {
        float h = (roof ? 16 - HINGE : HINGE) / 16, a = (float) Math.toRadians(turn(q, roof) * (roof ? -ROOF : TRAY));
        return new Matrix4f().translate(0, h, 0).rotateX(a).translate(0, -h, 0);
    }

    /** Ticks until a row is open. */
    public static final float TICKS = 11;
}
