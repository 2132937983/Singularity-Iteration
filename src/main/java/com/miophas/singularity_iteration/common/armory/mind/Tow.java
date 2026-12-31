// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

/**
 * 0.1.11.450: a suit that is shot down is caught by another, set off somewhere quiet and flies home by itself. What the two can do
 * together, when it is quiet enough to let go, and how hard a landing is that came too late.
 */
public final class Tow {
    private Tow() {}

    /** What is left of a Wingman's flight with another suit on its line. */
    static final double SPEED = 0.6, PUSH = 0.55, BRAKES = 0.6;
    /** Blocks below the one that has hold of it that a suit hangs. */
    public static final double LINE = 2.1;
    /** Speed difference up to which it gets hold: faster than that it slips through its hands. */
    public static final double SLIPS = 1.15;
    /** Ticks a suit takes to start its core anew, and the longest it hangs on a line before it is set down whatever goes on. */
    public static final int REBOOT = 70, LONGEST = 180;
    /**
     * Blocks without an enemy in which it may be let go when its core has just started, and those that must do in the end. The place it
     * is brought to ({@link #off}) is 13 from whoever stands by the owner: to ask for more would keep the catcher out of the fight as long
     * as the owner is in one.
     */
    static final double QUIET = 10, CLOSE = 3;
    /** Landing speed that breaks nothing, and the one from which the catcher is hurt too. */
    public static final double SOFT = 0.45, HARD = 0.8;
    /** The part of its health a suit starts again with, and what is left of the repair at home when it did not hit the ground. */
    public static final double WAKES = 0.15, REPAIR = 0.5;

    public static FlightLaw.Limits limits(FlightLaw.Limits l) { return new FlightLaw.Limits(l.top() * SPEED, l.thrust() * PUSH, l.brake() * BRAKES, l.side() * PUSH); }

    /**
     * What a Wingman gives of itself for the few seconds of a rescue: it dives, so its weight helps, and it runs its thrusters harder
     * than they stand for long. The charge for that speed is the usual one.
     */
    public static FlightLaw.Limits rush(FlightLaw.Limits l) { return new FlightLaw.Limits(l.top() * 1.35 + 0.7, l.thrust() * 1.8, l.brake() * 1.8, l.side() * 1.8); }

    /** Where to fly for one that falls at {@code at} with {@code fall}: to it, with its speed, a moment ahead of its fall. */
    public static FlightLaw.Goal after(V3 at, V3 fall, Fall.Law law) {
        V3 next = law.next(fall);
        return FlightLaw.Goal.with(at.add(next), law.next(next));
    }

    /** It is near enough and falls with it. */
    public static boolean holds(V3 pos, V3 vel, V3 at, V3 fall) { return pos.dist(at) <= Errand.GRASP && vel.dist(fall) <= SLIPS; }

    // ---- a person who falls: held in its arms, not on the line

    /** Speed it takes off the fall of the person it holds in a tick, and the speed at which that person can be let go of. */
    public static final double ARMS = 0.42, EASY = 0.5;

    /** How the two fall the tick after they fell with {@code vy}. */
    public static double slowed(double vy) { return Math.min(0.02, vy + ARMS); }

    /** The height somebody who comes down with {@code vy} fell from: what is left of the fall when the ground is there first. */
    public static double height(double vy) { return vy > -EASY ? 0 : vy * vy / (2 * Fall.Law.PLAYER.pull()); }

    /** The speed of both the moment it has hold: they share what they have. */
    public static V3 together(V3 a, V3 b) { return a.add(b).mul(0.5); }

    /**
     * Where to with it: away from what threatens, over the owner's shoulder, high enough that nothing on the ground gets at either.
     * {@code enemies}: the middle of what is about, or null.
     */
    public static V3 off(V3 owner, V3 look, V3 enemies) {
        V3 away = enemies == null ? look.flat().unitOr(new V3(0, 0, 1)).neg() : owner.sub(enemies).flat().unitOr(look.flat().unitOr(new V3(0, 0, 1)).neg());
        return owner.mad(away, enemies == null ? 5 : 11).add(0, enemies == null ? 3.5 : 7, 0);
    }

    /** Blocks without an enemy round the spot where it is set down in a hurry, the most the ground may be below, and the ticks after which it has not worked. */
    static final double ROOM = 5, DEEP = 18;
    static final int HURRY = 45;

    /**
     * The owner needs the catcher back now ({@link SquadMind#pressed}): where to fly to set its load down right below, or null when an
     * enemy would be on it there; then it goes on to the quiet place and looks again from there. {@code load}: what hangs on the line,
     * and {@code gap} the air under that: it may hang beside a tree the catcher is over.
     */
    public static V3 down(int held, V3 load, double gap, Iterable<V3> enemies) {
        if (held > HURRY || gap > DEEP) return null;
        double floor = load.y() - gap;
        for (V3 e : enemies) if (e.sub(load).flatLen() < ROOM && Math.abs(e.y() - floor) < 5) return null;
        return new V3(load.x(), floor + LINE + 0.05, load.z());
    }

    /** What hangs is on the ground, {@code gap} blocks above it at most, and came down gently. */
    public static boolean sits(double gap, V3 vel) { return gap < 0.4 && -vel.y() <= SOFT; }

    /** It may let go: the core runs again and nothing is near; or it has hung long enough. */
    public static boolean done(int held, V3 at, Iterable<V3> enemies) {
        if (held >= LONGEST) return true;
        if (held < REBOOT) return false;
        double quiet = Math.max(CLOSE, QUIET - (held - REBOOT) * 0.08);
        for (V3 e : enemies) if (e.dist(at) < quiet) return false;
        return true;
    }
}
