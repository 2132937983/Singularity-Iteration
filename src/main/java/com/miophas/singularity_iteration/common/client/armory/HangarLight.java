// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.HangarHall;
import com.miophas.singularity_iteration.common.armory.HangarMotion;

/**
 * 0.1.11.445: the light of the full-size hall, as quads. It exists only in the gaps of the machine: in the grooves of the floor, in
 * the coil of the ring, between the two heads of a bay. Pure (java.* only), so that the drawing tools show the same light as the game.
 *
 * <p>Blocks, from the middle of the underside of the pad, x east, y up, z south, before the hall is turned.
 */
public final class HangarLight {
    /** Four of these in a row make a quad. */
    public interface Sink { void at(double x, double y, double z, float r, float g, float b, float a); }

    private static final double PX = 1 / 16.0, FLOOR = 1 + 0.06 * PX;
    /** Where the groove of a bay comes out under it, and where the apron round the pad begins (tools/hangar/floor.py draws the same lines). */
    private static final double BASE = 10.6 * PX, APRON = 24.6 * PX;
    /** The gap of the ring: its middle over the underside of the pad, half its height; the distance of its faces from the middle, where its sides end. */
    private static final double RING = 5.5, RING_HALF = 1.7 * PX, SIDE = 1.808, BEND = 0.828;

    private final Sink out;
    private final float[] c = new float[3], line = new float[3];
    private float alpha;

    public HangarLight(Sink out) { this.out = out; }

    private void colour(float shift, float a) {
        HangarMotion.colour(shift, c);
        alpha = a;
    }

    private void v(double x, double y, double z, float k) { out.at(x, y, z, c[0], c[1], c[2], alpha * k); }

    // ------------------------------------------------------------------ the floor

    /** The groove from bay {@code i}: lit from {@code from} (0 the bay) to {@code to} (1 the apron). */
    public void groove(int i, float from, float to, float shift, float a) {
        if (to <= from || a <= 0.01F) return;
        HangarHall.Bay bay = HangarHall.bay(i);
        double[] d = HangarHall.look(bay), start = HangarHall.before(i, BASE, 0), end = apron(i);
        double x0 = start[0] + (end[0] - start[0]) * from, z0 = start[2] + (end[1] - start[2]) * from;
        double x1 = start[0] + (end[0] - start[0]) * to, z1 = start[2] + (end[1] - start[2]) * to;
        colour(shift, a);
        strip(x0, z0, x1, z1, d, 1.05 * PX, 1F, 1F);
        colour(shift, a * 0.28F);
        strip(x0, z0, x1, z1, d, 3.4 * PX, 1F, 0F);
        // the front of the light is a point, not a cut
        if (to < 1F || from > 0F) {
            double[] tip = to < 1F ? new double[]{x1, z1} : new double[]{x0, z0};
            colour(shift, a * 0.9F);
            spot(tip[0], tip[1], 3.2 * PX);
        }
    }

    /** Where the groove of a bay meets the apron. */
    private static double[] apron(int i) {
        HangarHall.Bay b = HangarHall.bay(i);
        double[] d = HangarHall.look(b);
        double ox = b.x(), oz = b.z(), along = -(ox * d[0] + oz * d[1]), off2 = ox * ox + oz * oz - along * along, r = 26 * PX;
        double s = along - Math.sqrt(Math.max(0, r * r - off2));
        return new double[]{ox + d[0] * s, oz + d[1] * s};
    }

    private void strip(double x0, double z0, double x1, double z1, double[] d, double half, float middle, float edge) {
        double nx = -d[1] * half, nz = d[0] * half;
        for (int side = -1; side <= 1; side += 2) {
            v(x0, FLOOR, z0, middle);
            v(x1, FLOOR, z1, middle);
            v(x1 + nx * side, FLOOR, z1 + nz * side, edge);
            v(x0 + nx * side, FLOOR, z0 + nz * side, edge);
        }
    }

    private void spot(double x, double z, double r) {
        for (int s = 0; s < 8; s += 2) {
            double a0 = s * Math.PI / 4, a1 = (s + 1) * Math.PI / 4, a2 = (s + 2) * Math.PI / 4;
            v(x, FLOOR, z, 1F);
            v(x + Math.cos(a0) * r, FLOOR, z + Math.sin(a0) * r, 0F);
            v(x + Math.cos(a1) * r, FLOOR, z + Math.sin(a1) * r, 0F);
            v(x + Math.cos(a2) * r, FLOOR, z + Math.sin(a2) * r, 0F);
        }
    }

    // ------------------------------------------------------------------ the ring

    /**
     * Two arcs from the side {@code angle} (degrees clockwise from the front), {@code closed} of the way round, in the coil overhead
     * and in the groove of the apron under it: what goes through goes through both.
     */
    public void ring(float angle, float closed, float shift, float a, int segments) {
        if (closed <= 0F || a <= 0.01F) return;
        double reach = 180.0 * closed, step = 360.0 / segments;
        for (int side = -1; side <= 1; side += 2) {
            for (double at = 0; at < reach; at += step) {
                double to = Math.min(reach, at + step), p = Math.toRadians(angle + side * at), q = Math.toRadians(angle + side * to);
                // brightest at its ends while it closes, even once it is closed
                float k0 = closed >= 1F ? 1F : 0.35F + 0.65F * (float) (at / reach), k1 = closed >= 1F ? 1F : 0.35F + 0.65F * (float) (to / reach);
                double r0 = octagon(p), r1 = octagon(q);
                double x0 = Math.sin(p) * r0, z0 = -Math.cos(p) * r0, x1 = Math.sin(q) * r1, z1 = -Math.cos(q) * r1;
                colour(shift, a);
                band(x0, z0, x1, z1, RING, RING_HALF * 0.55, k0, k1, 1F);
                colour(shift, a * 0.35F);
                band(x0, z0, x1, z1, RING, RING_HALF * 2.2, k0, k1, 0F);
                colour(shift, a * 0.7F);
                double w = 0.75 * PX;
                v(Math.sin(p) * (APRON - w), FLOOR, -Math.cos(p) * (APRON - w), k0);
                v(Math.sin(q) * (APRON - w), FLOOR, -Math.cos(q) * (APRON - w), k1);
                v(Math.sin(q) * (APRON + w), FLOOR, -Math.cos(q) * (APRON + w), k1);
                v(Math.sin(p) * (APRON + w), FLOOR, -Math.cos(p) * (APRON + w), k0);
            }
        }
    }

    /** Distance of the inner face of the ring in the direction {@code a} (radians). */
    private static double octagon(double a) {
        double near = Math.abs(a / (Math.PI / 2) - Math.rint(a / (Math.PI / 2))) * Math.PI / 2;        // from the middle of the nearest side
        return Math.min(SIDE / Math.cos(near), (SIDE + BEND) / Math.sqrt(2) / Math.cos(Math.PI / 4 - near));
    }

    private void band(double x0, double z0, double x1, double z1, double y, double half, float k0, float k1, float edge) {
        for (int side = -1; side <= 1; side += 2) {
            v(x0, y, z0, k0);
            v(x1, y, z1, k1);
            v(x1, y + half * side, z1, k1 * edge);
            v(x0, y + half * side, z0, k0 * edge);
        }
    }

    // ------------------------------------------------------------------ a bay
    /** All light of bay {@code i} at {@code time}; {@code segments} of the sheet between its heads. */
    public void bay(int i, HangarMotion.Bay bay, float time, int segments) {
        bay.line(time, line);
        groove(i, line[0], line[1], bay.lineShift(), 0.85F * line[2]);
        sheet(i, bay.left(), bay.right(), bay.shiftLeft(), bay.shiftRight(), bay.beam(), segments);
        for (int k = 0; k < 6; k++) release(i, HangarMotion.height(k), bay.released(k, time), bay.releasedShift(k));
    }

    /** Whether {@link #bay} would draw anything. */
    public static boolean dark(HangarMotion.Bay bay, float time, float[] line) {
        bay.line(time, line);
        if (line[2] > 0.01F && line[1] > line[0] || bay.beam() > 0.01F) return false;
        for (int k = 0; k < 6; k++) if (bay.released(k, time) >= 0F && bay.released(k, time) <= RELEASE_TICKS) return false;
        return true;
    }

    /**
     * The sheet of light between the two heads of bay {@code i}: a surface from the gap of the left head to the gap of the right one,
     * cut by the suit that stands in it, with a bright rim that bends round the front of the suit, so that it can be seen from the
     * side, from above and level with the eye. Out of tune it falls into fringes, the more the further apart the two lights are; in
     * tune it is even.
     *
     * @param left height of the left head (seen from the bay), block pixels over its floor
     */
    public void sheet(int i, float left, float right, float shiftLeft, float shiftRight, float a, int segments) {
        if (a <= 0.01F) return;
        float beat = Math.abs(shiftLeft - shiftRight);
        for (int s = 0; s < segments; s++) {
            double u0 = s / (double) segments, u1 = (s + 1) / (double) segments;
            float h0 = left + (right - left) * (float) u0, h1 = left + (right - left) * (float) u1;
            float a0 = tune(u0, shiftLeft, shiftRight, beat), a1 = tune(u1, shiftLeft, shiftRight, beat);
            tint(u0, shiftLeft, shiftRight, a * a0 * 0.45F); place(i, x(u0), h0, rim(u0));
            tint(u1, shiftLeft, shiftRight, a * a1 * 0.45F); place(i, x(u1), h1, rim(u1));
            tint(u1, shiftLeft, shiftRight, a * a1); place(i, x(u1), h1, 7.4);
            tint(u0, shiftLeft, shiftRight, a * a0); place(i, x(u0), h0, 7.4);
            for (int side = -1; side <= 1; side += 2) for (int soft = 0; soft < 2; soft++) {
                float wide = side * (soft == 0 ? 0.45F : 2.2F), k = soft == 0 ? 1.5F : 0.45F, edge = soft == 0 ? k : 0F;
                tint(u0, shiftLeft, shiftRight, a * a0 * k); place(i, x(u0), h0, rim(u0));
                tint(u1, shiftLeft, shiftRight, a * a1 * k); place(i, x(u1), h1, rim(u1));
                tint(u1, shiftLeft, shiftRight, a * a1 * edge); place(i, x(u1), h1 + wide, rim(u1));
                tint(u0, shiftLeft, shiftRight, a * a0 * edge); place(i, x(u0), h0 + wide, rim(u0));
            }
        }
    }

    private static double x(double u) { return (u * 2 - 1) * 9.95; }

    /** How far in front the light passes: beside the suit it is level with the heads, before the chest it clears the plates. */
    private static double rim(double u) { return -0.9 - 4.2 * Math.sin(Math.PI * u); }

    /** The strength across the sheet: fringes when the heads disagree; a little brighter at both heads. */
    private static float tune(double u, float shiftLeft, float shiftRight, float beat) {
        float wave = (float) Math.cos(Math.PI * (u - 0.5) * (1 + 7 * beat));
        return (1F - Math.min(1F, beat * 2F) * (1F - wave * wave)) * (0.6F + 0.4F * (float) Math.abs(2 * u - 1));
    }

    private void tint(double u, float shiftLeft, float shiftRight, float a) { colour(shiftLeft + (shiftRight - shiftLeft) * (float) u, a); }

    public static final float RELEASE_TICKS = 10F;

    /** A flash round a piece that lets go of its bay, {@code age} ticks ago. */
    public void release(int i, float height, float age, float shift) {
        if (age < 0F || age > RELEASE_TICKS) return;
        float k = 1F - age / RELEASE_TICKS;
        sheet(i, height, height, shift, shift, 0.8F * k * k, 6);
    }

    /** A point in the frame of a bay: {@code x} from the middle of the suit to the right of who looks in from the hall is negative, {@code y} over its floor, {@code z} into the wall; block pixels. */
    private void place(int i, double x, double y, double z) {
        HangarHall.Bay b = HangarHall.bay(i);
        double[] d = HangarHall.look(b);
        double ahead = (8 - z) * PX, side = x * PX;       // the bay looks along d; its right hand is d turned clockwise
        v(b.x() + d[0] * ahead - d[1] * side, 1 + y * PX, b.z() + d[1] * ahead + d[0] * side, 1F);
    }
}
