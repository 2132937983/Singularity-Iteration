// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): how strokes and units become faces. The game and the offline pictures both draw with it. Strokes keep their width on the screen however far they are, and each has
 * a dark rim, so that white is seen on white. Everything is counted from the eye.
 */
public final class Nib {
    /** Four corners make a face; both of its sides are seen. */
    public interface Lines { void corner(float x, float y, float z, int colour, int alpha); }

    public interface Cubes {
        /** The next faces stand here. */
        void at(float x, float y, float z);
        /** lit: it gives light itself. */
        void corner(float x, float y, float z, float nx, float ny, float nz, int colour, boolean lit);
    }

    /** Blocks at which everything has faded, and over how many it does. */
    public static final float FAR = 56, FADE = 16;
    /** Beyond it a unit is only a cube. */
    private static final float FINE = 20;
    private static final float RIM = 1.1F, RIM_ALPHA = .3F, NEARER = .9985F;
    private static final int BODY = 0x2E3236, EDGE = 0x595F65, FRONT = 0xCCD2D8, SHELL = 0xEEF2F4, HEART = 0xF0FAFF;

    /** Where the ink begins and where one looks, counted from the eye; point: blocks that a 720th of the picture takes up one block away; least: the thinnest stroke, in such points. */
    private final Vector3f from, look;
    private final float point, least;
    private final Vector3f a = new Vector3f(), b = new Vector3f(), way = new Vector3f(), side = new Vector3f(), p = new Vector3f(), q = new Vector3f();

    public Nib(Vector3f from, Vector3f look, float point, float least) { this.from = from; this.look = look; this.point = point; this.least = least; }

    /** How much is left of what is so far away. */
    public static float near(float far) { return Math.max(0, Math.min(1, (FAR - far) / FADE)); }

    public void strokes(Ink ink, Lines out) {
        for (int i = 0; i < ink.strokes(); i++) stroke(ink, i, out, true);
        for (int i = 0; i < ink.strokes(); i++) stroke(ink, i, out, false);
    }

    private void stroke(Ink ink, int i, Lines out, boolean rim) {
        float[] s = ink.stroke();
        int o = i * Ink.STROKE;
        a.set(s[o], s[o + 1], s[o + 2]).add(from);
        b.set(s[o + 3], s[o + 4], s[o + 5]).add(from);
        float alpha = s[o + 6] * near(Math.min(a.length(), b.length())) * (rim ? RIM_ALPHA : 1);
        way.set(b).sub(a);
        float length = way.length();
        if (alpha <= .01F || length < 1e-5F) return;
        way.div(length);
        int dashes = Math.round(s[o + 8] * length);
        float width = (Math.max(s[o + 7], least) / 2 + (rim ? RIM : 0)) * point;
        for (int d = 0; d < Math.max(1, dashes); d++) {
            p.set(a); q.set(b);
            if (dashes > 1) { p.fma(length * d / dashes, way); q.set(a).fma(length * (d + .58F) / dashes, way); }
            ribbon(width, rim ? 0 : ink.colour(i), Math.round(alpha * 255), out);
        }
    }

    /** From p to q, turned to the eye, as wide as it has to be where it is; a little longer than it is, so that two of them close a corner. */
    private void ribbon(float width, int colour, int alpha, Lines out) {
        float wa = width * Math.max(.05F, p.dot(look)), wb = width * Math.max(.05F, q.dot(look));
        side.set(p).add(q).cross(way);
        if (side.lengthSquared() < 1e-10F) return;
        side.normalize();
        p.fma(-wa, way).mul(NEARER);      // a hair nearer than what it lies on
        q.fma(wb, way).mul(NEARER);
        out.corner(p.x + side.x * wa, p.y + side.y * wa, p.z + side.z * wa, colour, alpha);
        out.corner(p.x - side.x * wa, p.y - side.y * wa, p.z - side.z * wa, colour, alpha);
        out.corner(q.x - side.x * wb, q.y - side.y * wb, q.z - side.z * wb, colour, alpha);
        out.corner(q.x + side.x * wb, q.y + side.y * wb, q.z + side.z * wb, colour, alpha);
    }

    /** Small dark cubes with a lighter edge; front and back are silver, with a small light in the middle while they work. Only the three sides that look this way. */
    public void units(Ink ink, Cubes out) {
        float[] u = ink.unit();
        Quaternionf turn = new Quaternionf();
        Vector3f[] axis = {new Vector3f(), new Vector3f(), new Vector3f()};
        for (int i = 0; i < ink.units(); i++) {
            int o = i * Ink.UNIT;
            a.set(u[o], u[o + 1], u[o + 2]).add(from);
            float far = a.length(), half = u[o + 7] / 2, heart = u[o + 9];
            if (far > FAR) continue;
            out.at(a.x, a.y, a.z);
            turn.set(u[o + 3], u[o + 4], u[o + 5], u[o + 6]);
            for (int k = 0; k < 3; k++) turn.transform(axis[k].set(0, 0, 0).setComponent(k, 1));
            for (int k = 0; k < 3; k++) {
                float s = axis[k].dot(a) > 0 ? -1 : 1;
                Vector3f x = axis[(k + 1) % 3], y = axis[(k + 2) % 3];
                boolean front = k == 2, fine = far < FINE;
                face(axis[k], x, y, s, half, half, mix(front ? FRONT : fine ? EDGE : BODY, SHELL, u[o + 8]), false, out);
                if (!fine) continue;
                if (!front) face(axis[k], x, y, s, half * 1.02F, half * .68F, mix(BODY, SHELL, u[o + 8]), false, out);
                else if (heart > .1F) face(axis[k], x, y, s, half * 1.02F, half * .32F, mix(FRONT, HEART, heart), heart > .5F, out);
            }
        }
    }

    private void face(Vector3f n, Vector3f x, Vector3f y, float s, float out, float size, int colour, boolean lit, Cubes to) {
        for (int k = 0; k < 4; k++) {
            float i = (k == 0 || k == 3 ? -size : size) * s, j = k < 2 ? -size : size, d = out * s;
            to.corner(a.x + n.x * d + x.x * i + y.x * j, a.y + n.y * d + x.y * i + y.y * j, a.z + n.z * d + x.z * i + y.z * j, n.x * s, n.y * s, n.z * s, colour, lit);
        }
    }

    private static int mix(int a, int b, float k) {
        int out = 0;
        for (int i = 0; i < 24; i += 8) out |= Math.round((a >> i & 255) + ((b >> i & 255) - (a >> i & 255)) * Math.max(0, Math.min(1, k))) << i;
        return out;
    }
}
