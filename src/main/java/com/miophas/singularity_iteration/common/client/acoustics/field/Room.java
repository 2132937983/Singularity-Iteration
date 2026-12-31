// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.field;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;

/**
 * The room around a point, felt out with rays. No box is assumed: an L-shaped hall, a half-open shed and a cave all answer with
 * their volume, their mean free path and what their surfaces swallow.
 */
public final class Room {
    private static final int RAYS = 192, BOUNCES = 7;
    /** Real halls of bare concrete ring for five seconds. Half of it still sounds big and leaves the machines readable. */
    private static final double SHORTER = 0.5, CLARITY = Dsp.gain(-10) * Dsp.gain(-10);
    private static final double REACH = 40;
    /** What bubbles, silt and the wet ear keep of each echo under water. */
    private static final double[] MURK = {0.15, 0.35, 0.6};

    /** Reverberation time in seconds per band. */
    public final float[] decay = {0.4f, 0.4f, 0.3f};
    /** Power of the reverberation for a source with the power 1 in one metre's distance. */
    public final float[] gain = new float[3];
    /** Mean free path in metres, volume in cubic metres, share of the directions that lead outside. */
    public float path = 6, volume = 300, open = 1;

    public Room set(Room from) {
        System.arraycopy(from.decay, 0, decay, 0, 3);
        System.arraycopy(from.gain, 0, gain, 0, 3);
        path = from.path;
        volume = from.volume;
        open = from.open;
        return this;
    }

    public void put(com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame.Room to) {
        System.arraycopy(decay, 0, to.decay, 0, 3);
        to.size = path;
    }

    /** Places in the free air of the room; a machine that sees them stands in this room. */
    static final int SPOTS = 12;
    final double[] spots = new double[SPOTS * 3];

    void probe(Space space, double x, double y, double z) {
        int from = space.at(x, y, z);
        under = from >= 0 && space.water(from);
        double cubes = 0, length = 0, hits = 0, escaped = 0, sky = 0;
        double[] kept = new double[3];
        long luck = 0x5eed;
        double[] p = new double[3], v = new double[3];
        for (int ray = 0; ray < RAYS; ray++) {
            // Evenly spread directions (Fibonacci sphere), so that the same place always gives the same room.
            double up = 1 - (2 * ray + 1) / (double) RAYS, flat = Math.sqrt(1 - up * up), turn = ray * 2.399963229728653;
            p[0] = x; p[1] = y; p[2] = z;
            double sx = Math.cos(turn) * flat, sz = Math.sin(turn) * flat;
            v[0] = sx; v[1] = up; v[2] = sz;
            double first = 0;
            for (int bounce = 0; bounce < BOUNCES; bounce++) {
                luck = Dsp.mix(luck + 0x9e3779b97f4a7c15L);
                double way = flight(space, p, v, luck);
                length += Math.abs(way);
                if (bounce == 0) {
                    first = Math.abs(way);
                    if (way < 0) sky++;
                    if (ray % (RAYS / SPOTS) == 5) {
                        int spot = ray / (RAYS / SPOTS) * 3;
                        double out = 0.55 * Math.min(first, 24);
                        spots[spot] = x + sx * out;
                        spots[spot + 1] = y + up * out;
                        spots[spot + 2] = z + sz * out;
                    }
                }
                if (way < 0) { escaped++; break; }
                hits++;
                Substance substance = met.substance;
                for (int b = 0; b < 3; b++) kept[b] += substance.absorption[b] + (under ? MURK[b] : 0.03);
            }
            cubes += first * first * first;
        }
        double all = Math.max(1, hits + escaped);
        path = (float) Math.clamp(length / all, 0.8, REACH);
        volume = (float) Math.max(2, 4 * Math.PI / 3 * cubes / RAYS);
        open = (float) (sky / RAYS);
        double surface = 4 * volume / path;
        for (int b = 0; b < 3; b++) {
            double alpha = Math.clamp((kept[b] + escaped) / all, 0.02, 0.98), lost = -Math.log(1 - alpha);
            decay[b] = (float) Math.clamp(0.04025 * path / (lost + 0.0009 * (b == 2 ? 6 : 1) * path) * SHORTER, 0.1, 3.5);
            // A closet of two blocks would roar.
            gain[b] = (float) Math.min(1.6, 16 * Math.PI * (1 - alpha) / (surface * lost) * CLARITY);
        }
    }

    private Palette.Kind met;
    /** Under water its surface is a wall and the water is not. */
    private boolean under;

    /** Flies to the next surface, puts the point there and turns the direction. Negative when the ray left the window. */
    private double flight(Space space, double[] p, double[] v, long luck) {
        int x = (int) Math.floor(p[0]) - space.x0, y = (int) Math.floor(p[1]) - space.y0, z = (int) Math.floor(p[2]) - space.z0;
        double dx = v[0], dy = v[1], dz = v[2];
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double stepX = Math.abs(1 / (Math.abs(dx) < 1e-9 ? 1e-9 : dx)), stepY = Math.abs(1 / (Math.abs(dy) < 1e-9 ? 1e-9 : dy)), stepZ = Math.abs(1 / (Math.abs(dz) < 1e-9 ? 1e-9 : dz));
        double fx = p[0] - Math.floor(p[0]), fy = p[1] - Math.floor(p[1]), fz = p[2] - Math.floor(p[2]);
        double nextX = (dx > 0 ? 1 - fx : fx) * stepX, nextY = (dy > 0 ? 1 - fy : fy) * stepY, nextZ = (dz > 0 ? 1 - fz : fz) * stepZ;
        while (true) {
            int axis;
            double t;
            if (nextX <= nextY && nextX <= nextZ) { t = nextX; x += sx; nextX += stepX; axis = 0; }
            else if (nextY <= nextZ) { t = nextY; y += sy; nextY += stepY; axis = 1; }
            else { t = nextZ; z += sz; nextZ += stepZ; axis = 2; }
            if (t > REACH || x < 0 || y < 0 || z < 0 || x >= Space.WIDE || z >= Space.WIDE || y >= Space.HIGH) return -Math.min(t, REACH);
            char id = space.cells[Space.index(x, y, z)];
            Palette.Kind kind = space.kinds[id];
            if (under ? kind.substance == Substance.WATER : id == 0) continue;
            if (id != 0 && kind.hit < 0.98f && ((luck >>> 40) & 1023) / 1024f >= kind.hit) { luck = Dsp.mix(luck); continue; }
            met = kind;
            t = Math.max(0, t - 1e-4);
            p[0] += dx * t; p[1] += dy * t; p[2] += dz * t;
            // Walls of blocks and machines scatter: the new direction only knows the side it left from.
            double u = ((luck >>> 8) & 0xffff) / 65536., w = ((luck >>> 24) & 0xffff) / 65536. * 2 * Math.PI;
            double out = Math.sqrt(1 - u) * (axis == 0 ? -sx : axis == 1 ? -sy : -sz), side = Math.sqrt(u);
            v[axis] = out;
            v[(axis + 1) % 3] = side * Math.cos(w);
            v[(axis + 2) % 3] = side * Math.sin(w);
            return t;
        }
    }
}
