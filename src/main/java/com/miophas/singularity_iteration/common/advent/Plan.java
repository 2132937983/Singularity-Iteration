// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: everything about one call that the clients need to work out every part of it by themselves, in one long: the server
 * sends it once with the piece and no position afterwards. {@code settle}: ticks after the contact in which this piece closes.
 */
public record Plan(Route route, Formation formation, Tempo tempo, int seed, int settle) {
    public static final Plan PLAIN = new Plan(Route.CARRIER, Formation.FLIGHT, Tempo.STANDARD, 0, Tempo.STANDARD.settle);

    public Plan {
        seed &= 0xFFFF;
        settle = Math.max(1, Math.min(255, settle));
    }

    public long pack() {
        return route.ordinal() | (long) formation.ordinal() << 4 | (long) tempo.ordinal() << 8 | (long) settle << 12 | (long) seed << 20;
    }

    public static Plan unpack(long bits) {
        return new Plan(Route.of((int) bits & 15), Formation.of((int) (bits >> 4) & 15), Tempo.of((int) (bits >> 8) & 15), (int) (bits >> 20) & 0xFFFF, (int) (bits >> 12) & 255);
    }

    public Plan settle(int ticks) { return new Plan(route, formation, tempo, seed, ticks); }

    /** 0.1.11.470: out of a bay that looks {@code turn} eighths of a circle round from +z to +x, or back into it. */
    public static Plan docked(Route route, Tempo tempo, int turn, int piece) { return docked(route, Berth.of(route), tempo, turn, piece); }

    /** f: the way of the suit, for a tool that comes with it. */
    public static Plan docked(Route route, Formation f, Tempo tempo, int turn, int piece) {
        return new Plan(route, f, tempo, turn & 7, Berth.settle(f, tempo, piece));
    }

    /** Where the suit in the bay looks, in radians from +z to +x. */
    public float bay() { return (seed & 7) * 0.7853982F; }

    public Plan route(Route r) { return new Plan(r, formation.suits(r) ? formation : Formation.FLIGHT, tempo, seed, settle); }

    /** A number in 0..1 that is fixed for this call and {@code key}. */
    public float pick(int key) { return pick(seed, key); }

    static float pick(int seed, int key) {
        int h = seed * 0x9E3779B1 ^ key * 0x85EBCA6B;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) & 0xFFFFFF) / (float) 0x1000000;
    }
}
