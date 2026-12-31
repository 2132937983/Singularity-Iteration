// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * What the suit does for a wearer who flies fast at a wall (0.1.11.450, reflex {@link Reflex#BRAKE}). It looks along the way that
 * the flight will really take, a turn that has begun included, and acts only when that way ends at a side face:
 *
 * <ul>
 *   <li>an edge that a small climb clears is climbed over;</li>
 *   <li>before anything higher the palms brake, as late as they can and still stop in front of it.</li>
 * </ul>
 *
 * <p>It never turns the view or the heading and never speeds up. A look away from the wall ends it as soon as the turn clears the
 * wall. The ground is left to the wearer: a dive ends in a landing, and a hard one is meant. All lengths in blocks, speeds in blocks
 * per tick.
 */
public final class FlightGuard {
    private FlightGuard() {}

    /** What the guard asks about the world. */
    @FunctionalInterface
    public interface Way {
        /**
         * How far the body gets from here along (dx, dy, dz), as a part of it.
         *
         * @return 1 and more: all the way; 0..1: a side face stops it there; -1..0: a floor or a ceiling does, at the part {@code -result}
         */
        double free(double x, double y, double z, double dx, double dy, double dz);
    }

    /** What to do in this tick. {@code lift}: the least vertical speed, NaN for none. */
    public record Advice(boolean brake, double lift) { }

    public static final Advice NONE = new Advice(false, Double.NaN);

    /** Slower than this a wall is met by hand. */
    public static final double FROM = 0.9;
    /** Blocks left before the wall. */
    public static final double GAP = 1.2;
    /** Heights of an edge that it climbs over, and the steepest climb as a part of the speed. */
    static final double[] EDGES = {1.25, 2.25, 3.25};
    public static final double CLIMB = 0.28;
    /** Who looks down steeper than this (sine) means to go down. */
    static final double DIVES = 0.42;
    /** Blocks between the body and what it slides along. */
    private static final double OFF = 0.2;
    /** Ticks in one step of the prediction. */
    private static final int STEP = 3;

    /** One tick of the palm brake, by its decay and its linear part. */
    public static double braked(double speed, double decay, double linear) { return Math.max(0, speed * decay - linear); }

    /** Blocks until the palm brake stops this speed. */
    public static double stopping(double speed, double decay, double linear) {
        double way = 0;
        for (int i = 0; i < 80 && speed > 0; i++) way += speed = braked(speed, decay, linear);
        return way;
    }

    /**
     * @param px    the feet of the flyer
     * @param vx    the velocity it flies on with when the guard says nothing: could it still stop after that?
     * @param wx    the velocity the flight steers to (the view times the speed asked for)
     * @param grip  part of the difference between the two that goes in a tick
     * @param decay the brake, see {@link #braked}
     * @param brakes it braked in the last tick: it goes on until there is clearly room, not for a tick and again
     */
    public static Advice look(double px, double py, double pz, double vx, double vy, double vz, double wx, double wy, double wz,
                              double grip, double decay, double linear, boolean brakes, Way way) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz), aim = Math.sqrt(wx * wx + wy * wy + wz * wz);
        if (!(speed >= FROM) || !(aim < 1.0E4)) return NONE;
        double need = stopping(speed, decay, linear) + speed * (brakes ? 2.5 : 1) + GAP;   // it may still fly one tick as it is
        boolean dives = aim > 1.0E-6 && wy / aim < -DIVES;
        double far = Math.max(need, EDGES[EDGES.length - 1] / CLIMB + speed);              // a climb begins earlier than the brake
        // The brake works along the way it flies at that moment, not along the turn. So it may fly on when it could still stop after this
        // tick, or when the turn takes it to a place from which it can; with a wall before the first such place it brakes now.
        boolean stops = stops(px, py, pz, vx, vy, vz, need, dives, way);
        double gone = 0, x = px, y = py, z = pz, ux = vx, uy = vy, uz = vz;
        for (int t = 0; (gone < far || !stops) && t < 60; t += STEP) {
            double dx = 0, dy = 0, dz = 0;
            for (int i = 0; i < STEP; i++) {
                ux += (wx - ux) * grip;
                uy += (wy - uy) * grip;
                uz += (wz - uz) * grip;
                dx += ux;
                dy += uy;
                dz += uz;
            }
            double step = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (step < 1.0E-3) return NONE;
            double free = way.free(x, y, z, dx, dy, dz);
            if (free < 0) {                                                               // the ground, or a ceiling: it slides along
                if (dives && dy < 0) return NONE;                                         // it lands before there is anything to run into
                y += dy < 0 ? Math.min(0, OFF - dy * free) : Math.max(0, -dy * free - OFF);
                dy = uy = 0;
                step = Math.sqrt(dx * dx + dz * dz);
                if (step < 1.0E-3 || (free = way.free(x, y, z, dx, 0, dz)) < 0) return NONE;
            }
            if (free >= 1) {
                gone += step;
                x += dx;
                y += dy;
                z += dz;
                if (!stops) stops = stops(x, y, z, ux, uy, uz, stopping(Math.sqrt(ux * ux + uy * uy + uz * uz), decay, linear) + GAP, dives, way);
                continue;
            }
            double left = gone + step * free;
            if (!dives && left <= far) {
                double hx = x + dx * free, hy = y + dy * free, hz = z + dz * free;
                double flat = Math.sqrt(dx * dx + dz * dz), ticks = Math.max(1, left / speed - 1);
                if (flat > 1.0E-6) for (double edge : EDGES) {
                    double climb = (hy + edge - py) / ticks;
                    if (climb > speed * CLIMB) break;
                    // room over the flyer, along the way at that height, and past the edge
                    if (Math.abs(way.free(px, py, pz, 0, edge, 0)) >= 1 && way.free(px, hy + edge, pz, hx - px, 0, hz - pz) >= 1
                        && way.free(hx, hy + edge, hz, dx / flat * 1.6, 0, dz / flat * 1.6) >= 1) return new Advice(false, climb);
                }
            }
            return stops ? NONE : new Advice(true, Double.NaN);
        }
        return NONE;
    }

    /** No side face within {@code need} blocks straight ahead; whoever meets the ground slides on along it, or has landed when they dive. */
    private static boolean stops(double x, double y, double z, double vx, double vy, double vz, double need, boolean dives, Way way) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (speed < FROM) return true;
        double k = need / speed, dx = vx * k, dy = vy * k, dz = vz * k, free = way.free(x, y, z, dx, dy, dz);
        if (free < 0 && !(dives && dy < 0))
            free = way.free(x, y + (dy < 0 ? Math.min(0, OFF - dy * free) : Math.max(0, -dy * free - OFF)), z, dx, 0, dz);
        return free < 0 || free >= 1;
    }
}
