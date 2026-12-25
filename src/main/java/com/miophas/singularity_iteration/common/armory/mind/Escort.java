package com.miophas.singularity_iteration.common.armory.mind;

/**
 * How fast one who follows an owner may fly, by how fast the owner flies: enough to keep up and to catch up a little, and as much
 * push, brake and turn as the owner's own flight asks for. At rest it is the ordinary flight. How it gets to its place with that is
 * {@link FlightLaw}'s business: it does not close in faster than it can stop, nor turn tighter than it can.
 */
public final class Escort {
    private Escort() {}

    /** The speed and the push of the ordinary flight, blocks per tick (and per tick). */
    public static final double CRUISE = 0.9, PUSH = 0.14;
    /** The most there is behind an owner in any flight but the breach of the phase, and behind that. */
    public static final double MOST_SPEED = 6.0, MOST_PUSH = 0.9, WAKE_SPEED = 11.5, WAKE_PUSH = 1.45;
    /** A move of the owner longer than this in one tick is a jump, no flight. */
    public static final double JUMP = 12.0;
    /** How much of a new move of the owner counts at once (the server gets them in uneven steps), and the share of its speed a follower may shed in a tick. */
    public static final double SMOOTH = 0.5, SHED = 0.2, WAKE_SHED = 0.28;

    public static double cap(double owner, double base) { return Math.max(base, Math.min(MOST_SPEED, owner * 1.25 + 0.5)); }
    public static double push(double owner, double base) { return Math.min(MOST_PUSH, base + Math.max(0, owner) * 0.15); }
    public static double brake(double speed, double push) { return Math.min(MOST_PUSH, Math.max(push, SHED * Math.max(0, speed))); }

    /** The same where the phase is torn open before the follower. */
    public static double wakeCap(double owner, double base) { return Math.max(base, Math.min(WAKE_SPEED, owner * 1.25 + 0.5)); }
    public static double wakePush(double owner, double base) { return Math.min(WAKE_PUSH, base + Math.max(0, owner) * 0.16); }
    public static double wakeBrake(double speed, double push) { return Math.min(WAKE_PUSH, Math.max(push, WAKE_SHED * Math.max(0, speed))); }

    /** What a follower at {@code speed} can do behind an owner at {@code owner}: never less than its suit gives ({@code brake}, {@code side}). */
    public static FlightLaw.Limits limits(double owner, double speed, double brake, double side) {
        double p = push(owner, PUSH);
        return new FlightLaw.Limits(cap(owner, CRUISE), p, Math.max(brake(speed, p), brake), Math.max(side, p));
    }

    /** The same in the wake of a breach. */
    public static FlightLaw.Limits wake(double owner, double speed, double brake, double side) {
        double p = wakePush(owner, PUSH);
        return new FlightLaw.Limits(wakeCap(owner, CRUISE), p, Math.max(wakeBrake(speed, p), brake), Math.max(side, p));
    }

    /** The owner's velocity from what it was taken for and the move of this tick. */
    public static V3 velocity(V3 last, V3 move) { return move.len() > JUMP ? V3.ZERO : last.mad(move.sub(last), SMOOTH); }
}
