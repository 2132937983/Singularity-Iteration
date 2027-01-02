// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import com.miophas.singularity_iteration.common.bastion.cube.Opening;

/**
 * 0.1.11.470 (BASTION): the way through a wall or a roof that opens, in the directions of the module: along it, upwards, through it. Who stands in it, and who is about to come.
 *
 * @param mx the middle of its foot; yaw: where it looks, degrees
 * @param lo a corner of what closes it, blocks from the middle of the foot of the module; hi: the other one
 */
public record Way(double mx, double y0, double mz, float yaw, float[] lo, float[] hi) {
    /** Blocks beside a way at which it opens whatever somebody does there. */
    public static final double NEAR = 1.7;

    /** Null: this module lets nobody through. */
    public static Way of(Stand s) {
        if (!opens(s.kind())) return null;
        float[][] all = s.kind().boxes();
        float[] b = all[all.length - 1];
        float w = s.layout().stretch() / 16;
        return new Way(s.mx(), s.y(), s.mz(), s.kind().yaw(s.turn()), new float[]{b[0] * w, b[1] / 16, b[2] / 16}, new float[]{b[3] * w, b[4] / 16, b[5] / 16});
    }

    /** 0.1.11.488: the same for what a drive opens. */
    public static Way of(Opening o) {
        float w = (o.axis() == 0 || o.axis() == 2 ? o.wide() : o.high()) / 2F, h = o.axis() == 1 ? o.wide() : o.high();
        if (o.normal() == 1) {
            float a = o.axis() == 0 ? o.wide() / 2F : o.high() / 2F, b = o.axis() == 0 ? o.high() / 2F : o.wide() / 2F;
            return new Way(o.x() + a, o.y(), o.z() + b, 0, new float[]{-a, 0, -b}, new float[]{a, 1, b});
        }
        return new Way(o.x() + (o.normal() == 0 ? .5 : w), o.y(), o.z() + (o.normal() == 2 ? .5 : w), o.normal() == 0 ? 90 : 0, new float[]{-w, 0, -.5F}, new float[]{w, h, .5F});
    }

    public static boolean opens(Kit.Kind k) { return k.boxes()[k.boxes().length - 1].length > 6 && (k.family() == Kit.Family.WALL || k.family() == Kit.Family.ROOF); }

    /** True when a part of the module holds a piece of what goes away. */
    public static boolean through(Kit.Layout l, int part) { return l.solid(part, true).size() > l.solid(part, false).size(); }

    private double along(double x, double z) { double a = Math.toRadians(yaw); return x * Math.cos(a) - z * Math.sin(a); }
    private double across(double x, double z) { double a = Math.toRadians(yaw); return x * Math.sin(a) + z * Math.cos(a); }

    /** Somebody stands in it: the middle of his feet, half his width, his height. */
    public boolean blocked(double x, double y, double z, double r, double h) {
        double u = along(x - mx, z - mz), w = across(x - mx, z - mz), v = y - y0;
        return u + r > lo[0] && u - r < hi[0] && w + r > lo[2] && w - r < hi[2] && v + h > lo[1] && v < hi[1];
    }

    /**
     * Somebody is about to go through a wall: he stands right in front of it, or he moves so that he will be there within {@code ticks}. Who walks past it does not open it.
     * The speed in blocks a tick.
     */
    public boolean comes(double x, double y, double z, double vx, double vy, double vz, double h, int ticks) {
        double u = along(x - mx, z - mz), w = across(x - mx, z - mz), v = y - y0;
        if (Math.abs(w) < NEAR && hits(u, v, h, .3)) return true;
        double go = across(vx, vz);
        if (go * w >= -1e-4) return false;
        double t = -w / go;
        return t <= ticks && hits(u + along(vx, vz) * t, v + vy * t, h, .8);
    }

    /** Somebody flies up or down through a roof: he is right at it, or he will be there within {@code ticks}. Who flies along over it does not open it. */
    public boolean falls(double x, double y, double z, double vx, double vy, double vz, double h, int ticks) {
        double u = along(x - mx, z - mz), w = across(x - mx, z - mz), v = y - y0;
        boolean above = v + h / 2 > (lo[1] + hi[1]) / 2;
        double gap = above ? v - hi[1] : lo[1] - v - h;
        if (gap < NEAR && over(u, w, .3)) return true;
        if (above ? vy > -1e-3 : vy < 1e-3) return false;
        double t = gap / Math.abs(vy);
        return t <= ticks && over(u + along(vx, vz) * t, w + across(vx, vz) * t, .8);
    }

    /** A straight line from one place to the other goes through this roof. */
    public boolean crosses(double x, double y, double z, double tx, double ty, double tz) {
        double mid = y0 + (lo[1] + hi[1]) / 2;
        if (y > mid == ty > mid) return false;
        double t = (mid - y) / (ty - y), px = x + (tx - x) * t - mx, pz = z + (tz - z) * t - mz;
        return over(along(px, pz), across(px, pz), .8);
    }

    private boolean over(double u, double w, double more) { return u > lo[0] - more && u < hi[0] + more && w > lo[2] - more && w < hi[2] + more; }

    private boolean hits(double u, double v, double h, double more) { return u > lo[0] - more && u < hi[0] + more && v + h > lo[1] - more && v < hi[1] + more; }
}
