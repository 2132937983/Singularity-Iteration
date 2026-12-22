// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import static com.miophas.singularity_iteration.common.client.field.FieldFrame.mix;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.smooth;

/**
 * The nano suit. It has no wave to work with, only a great many small machines: nothing flows, everything is handed on from cell
 * to cell, in steps, on hexagons. The quantum suit is {@link ActionField}.
 */
public final class CellField {
    private CellField() {}

    /** Steps a second in which the cells act. */
    private static final float BEAT = 20;

    private static float step(float t, int steps) { return Math.min(1, (float) Math.floor(t * steps + 1) / steps); }

    /** A burst from the suit: a front of cells, and the ground is taken cell by cell. @param to where it strikes, may be empty */
    public static void burst(FieldMoments all, double now, double x, double y, double z, float radius, float[] rgb, float force, double[][] to) {
        all.add(now, 0.75F, (f, age, t) -> {
            float out = step(smooth(0, 0.55F, t), 12), fade = 1 - smooth(0.35F, 1, t);
            f.tint(rgb[0], rgb[1], rgb[2], 1.5F * force * fade);
            f.shell(x, y, z, mix(0.6F, radius, out), FieldFrame.FRONT, 1, 0, 1, age, 0, 0, 0);
            f.tint(rgb[0], rgb[1], rgb[2], 1.6F * force);
            f.ground(FieldFrame.CELLS, x, y - 0.9, z, radius, t, 1, 0, 0, 0, 0, 1.7F);
            f.post.pulse(0.25F * force * f.flash * (float) Math.exp(-age * 9) / (1 + (float) f.distanceTo(x, y, z) * 0.3F));
        });
        if (to.length > 0) all.add(now + 0.05, 0.6F, (f, age, t) -> {
            for (int i = 0; i < to.length; i++) arc(f, x, y, z, to[i][0], to[i][1], to[i][2], rgb, 1.5F * force * (1 - t), age, i);
        });
    }

    /** A discharge: straight pieces with corners, new ones with every beat. */
    public static void arc(FieldFrame f, double x0, double y0, double z0, double x1, double y1, double z1, float[] rgb, float light, float age, int seed) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float way = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (way < 0.05F) return;
        int n = Math.max(3, Math.min(9, Math.round(way * 1.4F))), beat = (int) (age * BEAT);
        float[] u = FieldFrame.across((float) dx / way, (float) dy / way, (float) dz / way);
        double[] v = {(dy * u[2] - dz * u[1]) / way, (dz * u[0] - dx * u[2]) / way, (dx * u[1] - dy * u[0]) / way};
        FieldFrame.Strand line = f.light(light).strand(FieldFrame.THREAD, 0.25F, 1, age * 60, 0.6F);
        for (int i = 0; i <= n; i++) {
            float at = (float) i / n, loose = i == 0 || i == n ? 0 : 0.11F * Math.min(way, 4);
            // six directions only: the corners of a hexagon
            double turn = Math.PI / 3 * (hash(seed, i, beat) % 6);
            double a = Math.cos(turn) * loose, b = Math.sin(turn) * loose;
            line.point(x0 + dx * at + u[0] * a + v[0] * b, y0 + dy * at + u[1] * a + v[1] * b, z0 + dz * at + u[2] * a + v[2] * b, 0.035F, 1, rgb[0], rgb[1], rgb[2]);
        }
        line.end();
    }

    /** The dash: the way it takes, in steps, and the cells it left the ground with. @param path x, y (soles), z of every tick, may grow */
    public static void dash(FieldMoments all, double now, java.util.List<double[]> path, float[] rgb, boolean own) {
        double[] from = path.get(0);
        all.add(now, 0.7F, (f, age, t) -> {
            f.tint(rgb[0], rgb[1], rgb[2], 1.3F);
            f.ground(FieldFrame.CELLS, from[0], from[1], from[2], 2.6F, t, 1, 0, 0, 0, 0, 2.4F);
            for (int k = 0; k < 3; k++) {
                double h = (own ? 0.15 : 0.35) + k * (own ? 0.12 : 0.55);
                FieldFrame.Strand line = f.light(2.6F * (1 - t)).strand(FieldFrame.THREAD, 0.3F, 1, (int) (age * BEAT) * 2 + k * 2, 0.6F);
                int n = path.size();
                for (int i = 0; i < n; i++) {
                    double[] p = path.get(i);
                    line.point(p[0], p[1] + h, p[2], 0.06F, (i + 1F) / n * (1 - smooth(0.3F * i / n, 0.4F + 0.6F * i / n, t)), rgb[0], rgb[1], rgb[2]);
                }
                line.end();
            }
        });
    }

    /** The gel gives and springs back: rings of cells. */
    public static void rebound(FieldMoments all, double now, double x, double y, double z, float[] rgb, float force) {
        all.add(now, 0.55F, (f, age, t) -> {
            f.tint(rgb[0], rgb[1], rgb[2], 1.3F * force);
            f.ground(FieldFrame.CELLS, x, y, z, 1.6F + 1.6F * force, t, 1, 0, 0, 0, 0, 3.0F);
        });
    }

    /** Six corners in a plane. @param u, v the plane, unit vectors */
    private static void hexagon(FieldFrame f, double x, double y, double z, float radius, float[] u, float[] v, float half, float turn, float[] rgb) {
        FieldFrame.Strand line = f.strand(FieldFrame.THREAD, 0.25F, 1, 0, 0.5F);
        for (int i = 0; i <= 6; i++) {
            double a = turn + i * Math.PI / 3, c = Math.cos(a) * radius, s = Math.sin(a) * radius;
            line.point(x + u[0] * c + v[0] * s, y + u[1] * c + v[1] * s, z + u[2] * c + v[2] * s, half, 1, rgb[0], rgb[1], rgb[2]);
        }
        line.end();
    }

    private static final float[] EAST = {1, 0, 0}, SOUTH = {0, 0, 1};

    /** The mesh holds: cells give one ring after the other round the place that was struck. @param nx to where the blow came from */
    public static void struck(FieldMoments all, double now, double x, double y, double z, float nx, float ny, float nz, float[] rgb) {
        float[] u = FieldFrame.across(nx, ny, nz), v = {ny * u[2] - nz * u[1], nz * u[0] - nx * u[2], nx * u[1] - ny * u[0]};
        all.add(now, 0.42F, (f, age, t) -> {
            for (int ring = 0; ring < 3; ring++) {
                float since = t * 6 - ring * 1.2F;
                if (since < 0) continue;
                f.light(2.2F * (float) Math.exp(-Math.floor(since) * 0.8) * (1 - t));
                double in = -0.10 * ring;   // it bends round the body
                hexagon(f, x + nx * in, y + ny * in, z + nz * in, 0.14F + 0.15F * ring, u, v, 0.022F, ring % 2 * (float) Math.PI / 6, rgb);
            }
        });
    }

    /** The cells of a surface lose each other. @param at the soles */
    public static void shorted(FieldMoments all, double now, double[] at, float half, float height, float[] rgb) {
        all.add(now, 0.5F, (f, age, t) -> {
            int beat = (int) (age * BEAT);
            for (int i = 0; i < 7; i++) {
                double a = hash(i, beat, 1) % 628 * 0.01, b = a + 0.9 + hash(i, beat, 2) % 100 * 0.01, h = hash(i, beat, 3) % 1000 * 0.001 * height;
                arc(f, at[0] + Math.cos(a) * half, at[1] + h, at[2] + Math.sin(a) * half,
                    at[0] + Math.cos(b) * half, at[1] + Math.min(height, h + 0.35), at[2] + Math.sin(b) * half, rgb, 3.5F * (1 - t), age, i);
            }
        });
    }

    /** The swarm goes out and looks: a wall of cells passes over the world the way of the eyes, or all round. */
    public static void search(FieldMoments all, double now, double x, double y, double z, float dx, float dy, float dz, float range, boolean round, float[] rgb) {
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), nx = l < 1.0E-4F ? 0 : dx / l, ny = l < 1.0E-4F ? 0 : dy / l, nz = l < 1.0E-4F ? 1 : dz / l;
        all.add(now, 1.2F, (f, age, t) -> {
            float out = step(t, 24), gone = 1 - smooth(0.7F, 1, t);
            f.tint(rgb[0], rgb[1], rgb[2], 2.6F * gone);
            if (round) f.ground(FieldFrame.CELLS, x, y - 1.5, z, range, t, 1, 0, 0, 0, 0, 1.1F);
            // the plane runs from one side of its sphere to the other: that is laid out ahead of the eyes
            else f.ground(FieldFrame.SCAN, x + nx * range * 0.5, y + ny * range * 0.5, z + nz * range * 0.5, range * 0.5F, out, 1, 0, nx, ny, nz, 0);
            // the swarm itself: single cells, new ones with every beat
            int beat = (int) (age * BEAT);
            float[] u = FieldFrame.across(nx, ny, nz), v = {ny * u[2] - nz * u[1], nz * u[0] - nx * u[2], nx * u[1] - ny * u[0]};
            f.light(2.2F * gone);
            for (int i = 0; i < (f.detail == 0 ? 8 : 22); i++) {
                double at = out * range * (0.75 + hash(i, beat, 4) % 250 * 0.001), a = hash(i, beat, 5) % 628 * 0.01, wide = round ? 0 : at * 0.42 * Math.sqrt(hash(i, beat, 6) % 1000 * 0.001);
                double ca = Math.cos(a), sa = Math.sin(a);
                double px = round ? ca * at : nx * at + (u[0] * ca + v[0] * sa) * wide, py = round ? hash(i, beat, 7) % 400 * 0.01 - 1.5 : ny * at + (u[1] * ca + v[1] * sa) * wide;
                double pz = round ? sa * at : nz * at + (u[2] * ca + v[2] * sa) * wide;
                hexagon(f, x + px, y + py, z + pz, 0.07F + 0.008F * (float) at, u, v, 0.010F + 0.0013F * (float) at, 0, rgb);
            }
        });
    }

    /** A creature that was found: a cell opens round its feet and climbs it, in steps. */
    public static void mark(FieldFrame f, double x, double y, double z, float radius, float height, float t, float[] rgb) {
        float up = step(t, 8), half = 0.02F + 0.0022F * (float) f.distanceTo(x, y, z);
        f.light(2.6F * (1 - t));
        hexagon(f, x, y + up * height, z, radius, EAST, SOUTH, half, 0, rgb);
        f.light(1.3F * (1 - t));
        hexagon(f, x, y, z, radius * (1 + 0.5F * up), EAST, SOUTH, half, 0, rgb);
    }

    private static int hash(int a, int b, int c) {
        int h = a * 0x9E3779B1 + b * 0x85EBCA77 + c * 0xC2B2AE35;
        h ^= h >>> 15;
        return h & 0x7FFFFFFF;
    }
}
