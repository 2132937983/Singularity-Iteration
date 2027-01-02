// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.484 (LATTICE): the lines of what moves in a base: a full line is where it is, a dashed one where it will be, and a thin one on the floor the room that it needs. All of it in an
 * {@link Ink}, places from its corner; the offline pictures draw the same.
 */
public final class AheadInk {
    private static final float DASHES = 4;

    private AheadInk() { }

    private static Matrix4f space(Ink ink, Stand s) {
        return new Matrix4f().translate((float) (s.mx() - ink.ox), (float) (s.y() - ink.oy), (float) (s.mz() - ink.oz)).rotateY((float) Math.toRadians(s.kind().yaw(s.turn())));
    }

    private static void line(Ink ink, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float alpha, float width, float dashes) {
        ink.stroke(m.transformPosition(new Vector3f(x0, y0, z0)), m.transformPosition(new Vector3f(x1, y1, z1)), alpha, width, Ink.WHITE, dashes);
    }

    // ------------------------------------------------------------------ a way through that opens
    /** The edges of the leaves where they are, and where they will be: at the jambs, or on each other. */
    public static void leaves(Ink ink, Stand s, Leaves l, Way w, float at, boolean opens, float k) {
        Matrix4f m = space(ink, s);
        float[] lo = w.lo(), hi = w.hi();
        boolean roof = l.roof();
        float far = roof ? hi[2] : hi[0], y = (lo[1] + hi[1]) / 2, is = Math.min(l.gone(at, 0) * (roof ? 1 : s.layout().stretch()), far), end = opens ? far : 0;
        for (int side = -1; side < 2; side += 2) {
            edge(ink, m, lo, hi, roof, y, side * is, .9F * k, 1.8F, 0);
            if (opens || side < 0) edge(ink, m, lo, hi, roof, y, side * end, .7F * k, 1.6F, DASHES);
            if (!opens) continue;
            float x = side < 0 ? lo[0] : hi[0], h = side < 0 ? lo[1] : hi[1];
            if (roof) line(ink, m, x, y, lo[2], x, y, hi[2], .4F * k, 1.2F, DASHES); else line(ink, m, lo[0], h, 0, hi[0], h, 0, .4F * k, 1.2F, DASHES);
        }
    }

    private static void edge(Ink ink, Matrix4f m, float[] lo, float[] hi, boolean roof, float y, float at, float alpha, float width, float dashes) {
        if (roof) line(ink, m, lo[0], y, at, hi[0], y, at, alpha, width, dashes); else line(ink, m, at, lo[1], 0, at, hi[1], 0, alpha, width, dashes);
    }

    /** The room that has to be free: under a roof down to {@code floor} (from the foot of the module); before and behind a door as far as it takes notice of somebody. */
    public static void passage(Ink ink, Stand s, boolean roof, Way w, float floor, float k) {
        Matrix4f m = space(ink, s);
        float[] lo = w.lo(), hi = w.hi();
        float y = (roof ? floor : lo[1]) + .04F, z0 = roof ? lo[2] : (float) -Way.NEAR, z1 = roof ? hi[2] : (float) Way.NEAR;
        for (int c = 0; roof && c < 4; c++) { float x = (c & 1) == 0 ? lo[0] : hi[0], z = (c & 2) == 0 ? z0 : z1; line(ink, m, x, lo[1], z, x, y, z, .4F * k, 1.2F, DASHES); }
        line(ink, m, lo[0], y, z0, hi[0], y, z0, .7F * k, 1.4F, 0);
        line(ink, m, lo[0], y, z1, hi[0], y, z1, .7F * k, 1.4F, 0);
        line(ink, m, lo[0], y, z0, lo[0], y, z1, .7F * k, 1.4F, 0);
        line(ink, m, hi[0], y, z0, hi[0], y, z1, .7F * k, 1.4F, 0);
    }

    // ------------------------------------------------------------------ a deck, a drum, a bay
    /** A deck from lo to hi that goes up by so much, or down. */
    public static void deck(Ink ink, Vector3f lo, Vector3f hi, float up, float k) {
        Matrix4f is = new Matrix4f(), to = new Matrix4f().translate(0, up, 0);
        ink.box(is, lo, hi, .5F * k, 1.3F, Ink.WHITE, 0);
        ink.box(to, lo, hi, .9F * k, 1.6F, Ink.WHITE, DASHES);
        for (int c = 0; c < 4; c++) {
            Vector3f a = new Vector3f((c & 1) == 0 ? lo.x : hi.x, hi.y, (c & 2) == 0 ? lo.z : hi.z);
            ink.stroke(a, new Vector3f(a).add(0, up, 0), .35F * k, 1.1F, Ink.WHITE, DASHES);
        }
    }

    /** What somebody who stands there takes up. */
    public static void person(Ink ink, Vector3f feet, float yaw, float k) {
        ink.box(new Matrix4f().translate(feet).rotateY((float) Math.toRadians(-yaw)), new Vector3f(-.52F, 0, -.34F), new Vector3f(.52F, 1.95F, .34F), .8F * k, 1.5F, Ink.WHITE, DASHES);
    }

    /** The way of a suit round the axis of a drum to the front, where the feet are: {@code turn} degrees are left. */
    public static void drum(Ink ink, Vector3f feet, float yaw, float turn, float k) {
        double to = Math.toRadians(-yaw);
        person(ink, feet, yaw, k);
        arc(ink, new Vector3f(feet.x - (float) Math.sin(to) * (float) Kit.DRUM, feet.y + .05F, feet.z - (float) Math.cos(to) * (float) Kit.DRUM), (float) Kit.DRUM, -yaw + turn, -yaw, .7F * k, 1.5F);
    }

    /** As far as somebody may stand before a bay to be dressed by it. */
    public static void room(Ink ink, Vector3f floor, float yaw, float reach, float k) { arc(ink, floor, reach, -yaw - 80, -yaw + 80, .7F * k, 1.4F); }

    private static void arc(Ink ink, Vector3f mid, float r, float from, float to, float alpha, float width) {
        int n = Math.max(1, (int) Math.ceil(Math.abs(to - from) / 8));
        Vector3f p = null;
        for (int i = 0; i <= n; i++) {
            double a = Math.toRadians(from + (to - from) * i / n);
            Vector3f q = new Vector3f(mid.x + (float) Math.sin(a) * r, mid.y, mid.z + (float) Math.cos(a) * r);
            if (p != null) ink.stroke(p, q, alpha, width, Ink.WHITE, 0);
            p = q;
        }
    }

    // ------------------------------------------------------------------ what flies
    /** A way that is still before somebody, with points that run ahead on it. {@code clock}: seconds. */
    public static void course(Ink ink, List<Vector3f> corners, double clock, boolean on, float k) {
        Path way = new Path(.8F, corners.toArray(new Vector3f[0]));
        if (way.length() < .05F) return;      // he is there
        ink.way(way, 0, 1, k * (on ? 1 : .85F), on ? 2.4F : 1.9F, Ink.WHITE, DASHES);
        for (float d = (float) (clock * 5 % 4); d < way.length(); d += 4) ink.cross(way.on(d / way.length(), new Vector3f()), .13F, k, 2.2F, Ink.WHITE);
    }

    /** The rest of a curve, fainter the later it comes. */
    public static void curve(Ink ink, Vector3f[] p, float k) {
        for (int i = 1; i < p.length; i++) ink.stroke(p[i - 1], p[i], k * (.75F - .45F * i / (p.length - 1)), 1.3F, Ink.WHITE, DASHES);
    }

    /** A way that is always the same, for him who looks at where it ends. */
    public static void route(Ink ink, Vector3f[] p, float k) {
        for (int i = 1; i < p.length; i++) ink.stroke(p[i - 1], p[i], .7F * k, 1.4F, Ink.WHITE, DASHES);
    }
}
