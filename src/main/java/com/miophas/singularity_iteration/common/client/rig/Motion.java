// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

/**
 * 0.1.11.455 (PROJECT DYNAMO): how a machine's picture moves. It follows the server's numbers and adds only what a body with
 * weight adds: a rotor takes a moment to reach the speed its power gives it and runs down when the power is gone. Every
 * picture reads the same few values, so a machine at half power turns at half speed in every window.
 *
 * <p>No game class is used: the offline GUI lab runs the same code.
 */
public final class Motion {
    /** Seconds in which a rotor closes 63 % of the gap to its speed: up under power, down in its bearings. */
    public static final double UP = 0.35, DOWN = 1.1;

    /** 0 standing .. 1 at full load: the smoothed share of the machine's power. */
    public double drive;
    /** Seconds at full speed so far: every wheel's angle comes from it. Wraps after an hour. */
    public double turn;
    /** Seconds since the window opened, for what moves by itself (air over a hot part). Wraps after an hour. */
    public double time;
    /** Progress of the operation, 0..1, gliding between two synced ticks. */
    public double work;
    /** The momentum of continuous work, 0..1. */
    public double warm;
    /** True while the machine works. */
    public boolean on;
    /** True when its supply holds it back; the window sets it from the server's report. */
    public boolean limited;
    /** True when it stands because something is wrong. */
    public boolean fault;

    /**
     * @param dt       seconds since the last frame
     * @param running  whether the server says that it works
     * @param load     the share of the full power it gets, 0..1
     * @param progress the synced progress, 0..1
     * @param warmth   the synced momentum, 0..1
     */
    public Motion step(double dt, boolean running, double load, double progress, double warmth, boolean wrong) {
        on = running; fault = wrong && !running; limited = false;
        double goal = running ? Math.clamp(load, 0.05, 1) : 0;
        drive += (goal - drive) * (1 - Math.exp(-dt / (goal > drive ? UP : DOWN)));
        if (goal == 0 && drive < 0.004) drive = 0;
        turn = (turn + dt * drive) % 3600;
        time = (time + dt) % 3600;
        // a new operation starts again at the bottom; within one the picture closes the gap in a tick or two
        work = progress < work - 0.02 ? progress : work + (progress - work) * Math.min(1, dt * 12);
        warm += (Math.clamp(warmth, 0, 1) - warm) * Math.min(1, dt * 2);
        return this;
    }

    /** An angle in radians: {@code perSecond} turns a second at full load. */
    public double angle(double perSecond) { return turn * perSecond % 1 * 2 * Math.PI; }

    /** 0..1, again and again: {@code perSecond} times a second at full load, {@code of} the cycle ahead. */
    public double cycle(double perSecond, double of) { double v = (turn * perSecond + of) % 1; return v < 0 ? v + 1 : v; }

    /** Runs {@code seconds} at a steady state: for a still picture. */
    public static Motion steady(double seconds, boolean running, double load, double progress, double warmth, boolean wrong) {
        var m = new Motion();
        for (double t = 0; t < seconds; t += 0.05) m.step(0.05, running, load, progress, warmth, wrong);
        m.work = progress; m.warm = warmth; m.limited = running && load < 0.97;
        return m;
    }
}
