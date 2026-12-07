// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import net.minecraft.nbt.CompoundTag;

/**
 * 0.1.11.254 (miner overhaul K4): how the derrick of a miner moves. The server sends a {@link View} when it changes, the
 * client steps the motion with the time of its frames. Heights are in 1/16 of a block from the bottom of the machine, as in
 * the models. No client classes: the rules are tested on the server.
 *
 * <p>While it drills, the drive goes down by one pipe ({@link #HIGH} to {@link #LOW}) in about the time of a layer. When the
 * server has put a pipe down, the drive goes up, the next pipe comes in through the door at the back, and the drive comes
 * down onto it. With something above the machine the derrick is folded.
 */
public final class MinerRig {
    /** What is in the drill slot, by number. */
    public static final int NONE = 0, IRON = 1, DIAMOND = 2, IRIDIUM = 3, LASER = 4;
    /** The bottom of the drive at the end and at the beginning of a pipe, and while the next pipe comes in. */
    public static final float LOW = 20, HIGH = 36, OPEN = 38;
    /** A pipe; the top of the body; how far a new pipe stands from the middle at first; the top of the derrick. */
    public static final float PIPE = 16, BODY = 12, DOOR = 6, TOP = 48;
    /** Parts of the pipe change: down to the end, up and open, the new pipe in, down onto it. */
    static final float SINK = 0.15F, RAISE = 0.4F, LOAD = 0.8F;
    private static final float RAISE_SECONDS = 0.9F, MAX_STEP = 0.25F;

    /** What the server sends. {@code tip} is the height of the lowest pipe in the world. */
    public record View(int drill, boolean working, boolean retracting, boolean pipes, int tip, int layerTicks, int speedTenths, int ores, int ore) {
        public static final View EMPTY = new View(NONE, false, false, false, 0, 0, 0, 0, 0);

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putByte("drill", (byte) drill);
            tag.putBoolean("work", working);
            tag.putBoolean("retract", retracting);
            tag.putBoolean("pipes", pipes);
            tag.putInt("tip", tip);
            tag.putInt("layer", layerTicks);
            tag.putInt("speed", speedTenths);
            tag.putInt("ores", ores);
            tag.putInt("ore", ore);
            return tag;
        }

        public static View load(CompoundTag tag) {
            return new View(Math.clamp(tag.getByteOr("drill", (byte) 0), NONE, LASER), tag.getBooleanOr("work", false), tag.getBooleanOr("retract", false), tag.getBooleanOr("pipes", false),
                tag.getIntOr("tip", 0), Math.clamp(tag.getIntOr("layer", 0), 0, 72_000), Math.clamp(tag.getIntOr("speed", 0), 0, 10_000), tag.getIntOr("ores", 0), tag.getIntOr("ore", 0));
        }

        /** Whether the other view is worth a packet: small changes of the times are not. */
        public boolean differs(View other) {
            return drill != other.drill || working != other.working || retracting != other.retracting || pipes != other.pipes || tip != other.tip
                || ores != other.ores || Math.abs(layerTicks - other.layerTicks) * 4 > Math.max(4, other.layerTicks)
                || Math.abs(speedTenths - other.speedTenths) * 4 > Math.max(4, other.speedTenths);
        }
    }

    private View view = View.EMPTY;
    private boolean known;
    /** 0 folded to 1 up; below 0 before the first step, which takes the place at once. */
    private float raised = -1;
    private float drive = HIGH;
    /** 0 to 1 through a pipe change, or -1. */
    private float change = -1;
    private boolean another;
    private float spin, spinSpeed, wheel, wheelSpeed;
    /** Ages of the ores on their way into the body, in seconds (below 0: still to come). */
    private final float[] flights = new float[4];
    private final int[] flightOres = new int[4];
    public static final float FLIGHT = 0.9F;

    public MinerRig() { java.util.Arrays.fill(flights, Float.NaN); }

    public View view() { return view; }

    public void see(View next) {
        if (known) {
            if (next.pipes && view.pipes && !next.retracting && next.tip < view.tip) {
                if (change < 0) change = 0; else another = true;
            }
            int ores = next.working ? Math.min(3, next.ores - view.ores) : 0;
            for (int i = 0; i < ores; i++) fly(next.ore, -0.18F * i);
        }
        if (next.retracting || !next.pipes || next.drill == NONE) { change = -1; another = false; }
        view = next;
        known = true;
    }

    private void fly(int ore, float age) {
        for (int i = 0; i < flights.length; i++) if (Float.isNaN(flights[i])) {
            flights[i] = age;
            flightOres[i] = ore;
            return;
        }
    }

    /** Degrees a second of the pipe at this many steps a second: faster for a better drill, never too fast to see. */
    static float spinFor(float stepsPerSecond) { return Math.min(900, 120 + 90 * (float) Math.sqrt(Math.max(0, stepsPerSecond))); }

    /** Seconds a pipe change takes: a third of the layer, 0.3 to 1.8. */
    float changeSeconds() { return Math.clamp(layerSeconds() / 3, 0.3F, 1.8F); }

    private float layerSeconds() { return view.layerTicks > 0 ? view.layerTicks / 20F : 4; }

    /** {@code free}: there is room for the derrick. */
    public void step(double seconds, boolean free) {
        float dt = (float) Math.clamp(seconds, 0, MAX_STEP);
        if (raised < 0) raised = free ? 1 : 0;
        raised = approach(raised, free ? 1 : 0, dt / RAISE_SECONDS);
        if (view.retracting) {
            change = -1;
            drive += dt * PIPE / RAISE_SECONDS * 3;   // a pipe comes up every 5 ticks
            if (drive >= HIGH) drive = LOW + (drive - HIGH) % PIPE;
        } else if (change >= 0) {
            float before = change;
            change += dt / changeSeconds();
            if (change < SINK) drive = approach(drive, LOW, (drive - LOW) * Math.min(1, dt / Math.max(0.001F, (SINK - before) * changeSeconds())));
            else if (change < RAISE) drive = LOW + (OPEN - LOW) * smooth((change - SINK) / (RAISE - SINK));
            else if (change < LOAD) drive = OPEN;
            else drive = OPEN - (OPEN - HIGH) * smooth((change - LOAD) / (1 - LOAD));
            if (change >= 1) {
                drive = HIGH;
                change = another ? 0 : -1;
                another = false;
            }
        } else if (view.working && view.drill != NONE) {
            drive = approach(drive, LOW, dt * PIPE / Math.max(0.3F, layerSeconds() - changeSeconds()));
        }
        boolean turning = view.working && view.drill != NONE;
        float speed = spinFor(view.speedTenths / 10F);
        float wanted = view.retracting ? -240 : turning && change < 0 && view.drill != LASER ? speed : 0;
        spinSpeed = approach(spinSpeed, wanted, dt * 1800);
        spin = wrap(spin + spinSpeed * dt);
        wheelSpeed = approach(wheelSpeed, view.retracting ? -180 : turning ? speed * 0.6F : 0, dt * 500);
        wheel = wrap(wheel + wheelSpeed * dt);
        for (int i = 0; i < flights.length; i++) {
            if (Float.isNaN(flights[i])) continue;
            flights[i] += dt;
            if (flights[i] >= FLIGHT) flights[i] = Float.NaN;
        }
    }

    private static float approach(float from, float to, float by) { return from < to ? Math.min(to, from + Math.abs(by)) : Math.max(to, from - Math.abs(by)); }
    private static float wrap(float degrees) { return degrees % 360; }
    static float smooth(float t) { float x = Math.clamp(t, 0F, 1F); return x * x * (3 - 2 * x); }

    /** How far the derrick is up, 0 folded to 1, eased. */
    public float raised() { return smooth(raised); }
    /** The bottom of the drive. A laser head hangs still except for a pipe change. */
    public float drive() { return view.drill == LASER && change < 0 ? HIGH - 4 : drive; }
    public float spin() { return spin; }
    public float wheel() { return wheel; }
    /** Degrees a second, for the sparks. */
    public float spinSpeed() { return spinSpeed; }
    public boolean changing() { return change >= 0; }
    /** The beam of a laser is on. */
    public boolean beam() { return view.drill == LASER && view.working && change < 0; }

    /** The pipe under the drive is drawn: at {@link #drive()} - {@link #PIPE}, or still coming in ({@link #incoming()}). */
    public boolean hasPipe() { return view.pipes && view.drill != NONE && view.drill != LASER && (change < 0 || change >= RAISE); }

    /** The bottom of the pipe the drive holds or takes. */
    public float pipeBottom() { return change >= 0 ? HIGH - PIPE : drive - PIPE; }

    /** 0 outside at the door, not up yet, to 1 in the middle; 1 when no pipe is coming in. */
    public float incoming() { return change < 0 || change >= LOAD ? 1 : change < RAISE ? 0 : (change - RAISE) / (LOAD - RAISE); }

    /** A new pipe rises in the first part of its way and goes to the middle in the second. */
    public static float pipeUp(float incoming) { return smooth(incoming / 0.45F); }
    public static float pipeOut(float incoming) { return DOOR * (1 - smooth((incoming - 0.45F) / 0.55F)); }

    /** The top of the pipe that stands in the chuck, below the one at the drive; hidden in the body when not above {@link #BODY}. */
    public float stubTop() {
        if (!view.pipes || view.drill == NONE || view.drill == LASER) return 0;
        return change >= 0 ? change < SINK ? drive : LOW : drive - PIPE;
    }

    /** 0 to 1 on the way of ore {@code i} (below {@link #flightCount()}), or NaN when there is none. */
    public float flight(int i) { return flights[i] < 0 ? Float.NaN : flights[i] / FLIGHT; }
    public int flightOre(int i) { return flightOres[i]; }
    public int flightCount() { return flights.length; }
}
