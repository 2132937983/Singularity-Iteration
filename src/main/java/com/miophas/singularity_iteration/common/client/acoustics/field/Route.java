// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.field;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;

/**
 * How one source reaches the ear: straight on (through whatever stands between), along the best way through the building, and as
 * a vibration of the floor. Every share is a power per band, without the distance. The distances are worked out again whenever
 * the listener moves, so a route stays good for the moments until the next one arrives.
 */
public final class Route {
    /** Loss inside a machine row and at the ear are no concern of the caller: 1 means free sight. */
    public final float[] direct = {1, 1, 1};
    /** The way that costs least, through a window or a wall if that is shorter than round it. */
    public final Way way = new Way();
    /** The way through the open air alone, when the other one goes through something: the open door beside the window. */
    public final Way air = new Way();

    /** A way with corners. */
    public static final class Way {
        /** What passes in the whole; it only counts with a corner in it, the straight line is {@link #direct}. */
        public final float[] power = new float[3];
        /** Losses of the walls on the way alone: they decide how the other room is heard. */
        public final float[] walls = new float[3];
        /** Where the other room begins for this ear: the last corner, or the place where the straight way enters a wall. */
        public double x, y, z, rest;
        public int bends;
        public boolean used;

        void clear() {
            used = false;
            bends = 0;
            rest = 0;
            java.util.Arrays.fill(power, 0);
            java.util.Arrays.fill(walls, 0);
        }

        void set(Way from) {
            System.arraycopy(from.power, 0, power, 0, 3);
            System.arraycopy(from.walls, 0, walls, 0, 3);
            x = from.x; y = from.y; z = from.z; rest = from.rest; bends = from.bends; used = from.used;
        }
    }
    /** How much of the listener's room the machine can see, 0..1: whether it stands in the same room. */
    public float share = 1;
    /** Power of the vibration in the floor, low band. */
    public float floor;
    /** What the water leaves over: around the ear, around the source or both. */
    public final float[] medium = {1, 1, 1};

    /** Of the last {@link #add}: the dry power per band, and the direction of the way that brought most of it. */
    public final float[] dry = new float[3];
    public double tx, ty, tz;

    /** How well the listener sees the machine, 0..1. */
    public float sight() { return direct[1]; }
    /** What comes by all ways with corners. */
    public float around(int band) { return way.power[band] + air.power[band]; }
    /** Where the sound of the other room comes in. */
    public Way opening() { return air.used ? air : way; }

    public Route set(Route from) {
        System.arraycopy(from.direct, 0, direct, 0, 3);
        way.set(from.way);
        air.set(from.air);
        floor = from.floor;
        share = from.share;
        System.arraycopy(from.medium, 0, medium, 0, 3);
        return this;
    }

    /** What the rooms do with the sounds of this route. */
    public record Rooms(Room here, Room there) {}

    /**
     * Adds the source to the powers of a voice. {@code level} is its power per band in a metre's distance, {@code radius} its
     * size: inside it the sound does not get louder any more, {@code shake} the share of its vibration that reaches the floor. Returns the power that arrives, as the weight of this machine.
     */
    public double add(float[] power, double sx, double sy, double sz, double ex, double ey, double ez, float[] given, double radius, double shake, Rooms rooms) {
        float[] level = {given[0] * medium[0], given[1] * medium[1], given[2] * medium[2]};
        double dx = sx - ex, dy = sy - ey, dz = sz - ez, d2 = dx * dx + dy * dy + dz * dz, d = Math.sqrt(d2);
        double near = 1 / (d2 + radius * radius), wide = Math.min(1, radius / (d + 0.4 * radius) * 0.8);
        double arrived = 0, low = level[0] * direct[0] * near, mid = level[1] * direct[1] * near, high = level[2] * direct[2] * near;
        // The air swallows the highest sounds on a long way.
        high *= Math.pow(10, -0.012 * d);
        Speakers.add(power, dx, dy, dz, wide, low, mid, high);
        arrived += low + mid + high;
        double most = arrived;
        dry[0] = (float) low; dry[1] = (float) mid; dry[2] = (float) high;
        tx = dx; ty = dy; tz = dz;
        for (int w = 0; w < 2; w++) {
            Way by = w == 0 ? way : air;
            if (by.bends == 0) continue;
            dx = by.x - ex; dy = by.y - ey; dz = by.z - ez;
            double last = Math.sqrt(dx * dx + dy * dy + dz * dz), length = last + by.rest;
            near = 1 / (length * length + radius * radius);
            low = level[0] * by.power[0] * near;
            mid = level[1] * by.power[1] * near;
            high = level[2] * by.power[2] * near * Math.pow(10, -0.012 * length);
            // An opening right beside the ear is not a point.
            Speakers.add(power, dx, dy, dz, Math.min(0.7, 0.7 / (last + 0.6)), low, mid, high);
            arrived += low + mid + high;
            dry[0] += (float) low; dry[1] += (float) mid; dry[2] += (float) high;
            if (low + mid + high > most) { most = low + mid + high; tx = dx; ty = dy; tz = dz; }
        }
        if (floor > 0) {
            low = level[0] * floor * shake;
            Speakers.addAround(power, (float) low);
            arrived += low * 0.5;
        }
        int here = Frame.HERE, there = here + 3;
        // Seen through a doorway is not yet inside.
        double inside = Dsp.smooth((share - 0.3) / 0.45);
        for (int b = 0; b < 3; b++) {
            double other = rooms.there.gain[b], enters = 0, comes = 0;
            for (int w = 0; w < 2; w++) {
                Way by = w == 0 ? way : air;
                if (!by.used) continue;
                dx = by.x - ex; dy = by.y - ey; dz = by.z - ez;
                // A door is an opening of 2 square metres; a wall or a window hums over a larger area.
                double area = by.bends > 0 ? 2 : 6;
                // Only the power that falls on the opening comes over: straight from the machine and out of the ringing of its room.
                enters += by.walls[b] * area * (1 / (4 * Math.PI * (by.rest * by.rest + 1)) + other / (16 * Math.PI));
                comes += by.walls[b] * area / (8 * Math.PI * (dx * dx + dy * dy + dz * dz) + 2 * area);
            }
            double wet = level[b] * answer(rooms.here.gain[b], radius) * (inside + (1 - inside) * Math.min(1, enters));
            power[here + b] += (float) wet;
            arrived += wet;
            wet = level[b] * other * (1 - inside) * comes;
            power[there + b] += (float) wet;
            arrived += wet;
        }
        return arrived;
    }

    /** The answer of a room is never louder than the source itself: what carries far would fill a closet beyond all measure. */
    public static double answer(double gain, double radius) { return gain / (1 + 0.5 * gain * Math.max(0, radius * radius - 1)); }
}
