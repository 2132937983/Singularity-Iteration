// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Hull;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): a module cut along the cells of the world. Each part holds the faces that lie in its cell, its corners counted from the corner of that cell; what
 * reaches a little beyond the cells of the module stays with the nearest of them.
 */
public final class Slices {
    /** Floats of a corner: x y z, u v (0..1 of the picture), how open the place is (0..1). */
    public static final int CORNER = 6;
    /** A lamp that reaches over the edge of a cell by less than this (square blocks) belongs to the other cell alone. */
    private static final float SLIVER = .012F;

    /** Four corners; side: the side of the cell it lies on and looks out of (its number in the order of the game), -1: it lies inside. */
    public record Face(float[] v, float nx, float ny, float nz, boolean glow, boolean glass, int side) { }

    /** A lamp of a part: the middle of what shines, where it looks, how large it is (square blocks). */
    public record Lamp(float x, float y, float z, float nx, float ny, float nz, float area) { }

    public final Kit.Layout layout;
    public final Face[][] parts;
    public final Lamp[][] lamps;

    private Slices(Kit.Layout layout, Face[][] parts, Lamp[][] lamps) {
        this.layout = layout;
        this.parts = parts;
        this.lamps = lamps;
    }

    /** A part that goes by itself: it is not in the blocks, somebody draws it where it is now. */
    public static boolean moves(ArmsModel.Part part) { return part.name.startsWith("move_"); }

    /** What stands still. open: how open each corner of the model lies, four bytes for each face in the order of the file; null: everywhere open. */
    public static Slices of(ArmsModel model, byte[] open, Kit.Layout layout) { return of(model, open, layout, false); }

    /** all: also what moves, as it is at rest: the module as a thing in a slot or in the hand. */
    public static Slices of(ArmsModel model, byte[] open, Kit.Layout layout, boolean all) {
        int n = layout.cells().length;
        List<List<Face>> faces = new ArrayList<>();
        List<List<Lamp>> lamps = new ArrayList<>();
        for (int i = 0; i < n; i++) { faces.add(new ArrayList<>()); lamps.add(new ArrayList<>()); }
        float size = (model.data.containsKey("size") ? model.data.get("size")[0] : 1) / 16;
        Matrix4f[] rest = new Matrix4f[model.parts.size()];
        model.pose(Hull.still(), rest);
        Matrix4f place = new Matrix4f().translate(layout.cx(), 0, layout.cz()).rotateY((float) Math.toRadians(layout.kind().yaw(layout.turn()))).scale(layout.stretch() * size, size, size);
        Vector3f p = new Vector3f(), e = new Vector3f(), f = new Vector3f();
        int k = 0;
        for (ArmsModel.Part part : model.parts) {
            if (!all && moves(part)) { k += part.faces.length; continue; }
            Matrix4f at = new Matrix4f(place).mul(rest[part.index]);
            float largest = 0;
            for (int i = 0; i < part.faces.length; i++) if ((part.flags[i] & ArmsModel.GLOW) != 0) largest = Math.max(largest, area(part.faces[i]));
            for (int i = 0; i < part.faces.length; i++, k++) {
                float[] q = part.faces[i];
                List<float[]> poly = new ArrayList<>();
                for (int c = 0; c < 4; c++) {
                    at.transformPosition(q[c * 5], q[c * 5 + 1], q[c * 5 + 2], p);
                    poly.add(new float[]{p.x, p.y, p.z, q[c * 5 + 3], q[c * 5 + 4], open == null ? 1 : (open[k * 4 + c] & 255) / 255F});
                }
                e.set(poly.get(2)[0] - poly.get(0)[0], poly.get(2)[1] - poly.get(0)[1], poly.get(2)[2] - poly.get(0)[2]);
                f.set(poly.get(3)[0] - poly.get(1)[0], poly.get(3)[1] - poly.get(1)[1], poly.get(3)[2] - poly.get(1)[2]);
                Vector3f m = e.cross(f, new Vector3f());
                if (m.lengthSquared() < 1e-12F) continue;
                m.normalize();
                boolean glow = (part.flags[i] & ArmsModel.GLOW) != 0, shines = glow && area(q) > largest * .35F;
                for (List<float[]> piece : cut(poly, layout)) {
                    float[] mid = middle(piece);
                    int at0 = layout.near(mid[0] - m.x * .02F, mid[1] - m.y * .02F, mid[2] - m.z * .02F);
                    int[] cell = layout.cells()[at0];
                    for (float[] c : piece) for (int d = 0; d < 3; d++) c[d] -= cell[d];
                    for (float[] v : quads(piece)) faces.get(at0).add(new Face(v, m.x, m.y, m.z, glow, part.kind.equals("glass"), side(v, m)));
                    if (shines && spread(piece) > SLIVER) lamps.get(at0).add(new Lamp(mid[0] - cell[0], mid[1] - cell[1], mid[2] - cell[2], m.x, m.y, m.z, spread(piece)));
                }
            }
        }
        return new Slices(layout, faces.stream().map(l -> l.toArray(new Face[0])).toArray(Face[][]::new), lamps.stream().map(Slices::merged).toArray(Lamp[][]::new));
    }

    /** One lamp for all that looks the same way out of one cell. */
    private static Lamp[] merged(List<Lamp> in) {
        List<Lamp> out = new ArrayList<>();
        for (Lamp l : in) {
            int i = 0;
            while (i < out.size() && out.get(i).nx * l.nx + out.get(i).ny * l.ny + out.get(i).nz * l.nz < .95F) i++;
            if (i == out.size()) { out.add(l); continue; }
            Lamp o = out.get(i);
            float a = o.area + l.area, k = l.area / a;
            out.set(i, new Lamp(o.x + (l.x - o.x) * k, o.y + (l.y - o.y) * k, o.z + (l.z - o.z) * k, o.nx, o.ny, o.nz, a));
        }
        return out.toArray(new Lamp[0]);
    }

    private static float area(float[] q) {
        float ax = q[10] - q[0], ay = q[11] - q[1], az = q[12] - q[2], bx = q[15] - q[5], by = q[16] - q[6], bz = q[17] - q[7];
        float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
        return (float) Math.sqrt(x * x + y * y + z * z) / 2;
    }

    private static float spread(List<float[]> p) {
        Vector3f s = new Vector3f(), a = new Vector3f(), b = new Vector3f();
        float[] o = p.get(0);
        for (int i = 1; i + 1 < p.size(); i++) {
            float[] c = p.get(i), d = p.get(i + 1);
            s.add(a.set(c[0] - o[0], c[1] - o[1], c[2] - o[2]).cross(b.set(d[0] - o[0], d[1] - o[1], d[2] - o[2])));
        }
        return s.length() / 2;
    }

    private static float[] middle(List<float[]> p) {
        float[] m = new float[3];
        for (float[] c : p) for (int i = 0; i < 3; i++) m[i] += c[i] / p.size();
        return m;
    }

    /** Cuts a face wherever it crosses from one cell into the next. */
    private static List<List<float[]>> cut(List<float[]> face, Kit.Layout l) {
        List<List<float[]>> all = new ArrayList<>(List.of(face));
        int[] limit = {l.wide(), l.kind().h(), l.deep()};
        for (int axis = 0; axis < 3; axis++) for (int k = 1; k < limit[axis]; k++) {
            List<List<float[]>> next = new ArrayList<>();
            for (List<float[]> p : all) {
                float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
                for (float[] c : p) { lo = Math.min(lo, c[axis]); hi = Math.max(hi, c[axis]); }
                if (lo >= k - 1e-3F || hi <= k + 1e-3F) { next.add(p); continue; }
                next.add(half(p, axis, k, 1));
                next.add(half(p, axis, k, -1));
            }
            all = next;
        }
        all.removeIf(p -> p.size() < 3);
        return all;
    }

    private static List<float[]> half(List<float[]> p, int axis, float k, int keep) {
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < p.size(); i++) {
            float[] a = p.get(i), b = p.get((i + 1) % p.size());
            float da = (a[axis] - k) * keep, db = (b[axis] - k) * keep;
            if (da >= 0) out.add(a.clone());
            if (da > 0 && db < 0 || da < 0 && db > 0) {
                float[] c = new float[CORNER];
                float t = da / (da - db);
                for (int j = 0; j < CORNER; j++) c[j] = a[j] + (b[j] - a[j]) * t;
                c[axis] = k;
                out.add(c);
            }
        }
        return out;
    }

    private static List<float[]> quads(List<float[]> p) {
        List<float[]> out = new ArrayList<>();
        for (int i = 1; i + 1 < p.size(); i += 2) {
            float[] v = new float[CORNER * 4];
            int[] at = {0, i, i + 1, Math.min(i + 2, p.size() - 1)};
            for (int c = 0; c < 4; c++) System.arraycopy(p.get(at[c]), 0, v, c * CORNER, CORNER);
            out.add(v);
        }
        return out;
    }

    private static int side(float[] v, Vector3f n) {
        int axis = Math.abs(n.y) > .999F ? 1 : Math.abs(n.z) > .999F ? 2 : Math.abs(n.x) > .999F ? 0 : -1;
        if (axis < 0) return -1;
        boolean up = (axis == 0 ? n.x : axis == 1 ? n.y : n.z) > 0;
        for (int c = 0; c < 4; c++) if (Math.abs(v[c * CORNER + axis] - (up ? 1 : 0)) > 1e-3F) return -1;
        return (axis == 1 ? 0 : axis == 2 ? 2 : 4) + (up ? 1 : 0);
    }
}
