// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.util.Mth;

/**
 * 0.1.11.323 (escort audit batch B, the user's choice "mixed": a fighter in the air, a bodyguard on the ground): the poise of
 * a Wingman that only escorts, as pure math. The suit pitches by its acceleration (a hard dip into a start, a clear flare on
 * a stop, settled by a stiff spring with a little overshoot) on top of a lower cruise lean; it banks at escort speeds; it
 * hovers ready (knees bent, arms forward) and every few seconds drifts and snaps back with a shoulder jet; each Wingman
 * watches its own sector outward from the formation, sweeping its head with pauses, snaps to a threat and now and then looks
 * back at its owner; landed suits brace before they lift off one after another.
 */
public final class WingmanPoise {
    private WingmanPoise() {}

    // ---- the pitch (client)

    /** Degrees of pitch per block per tick per tick of forward acceleration; the dip and the flare it may reach. */
    public static final float ACCEL_LEAN = 260F, DIP_MAX = 24F, FLARE_MAX = 18F;
    /** Share of the speed lean kept at a slow cruise (rising to all of it at full speed). */
    public static final float CRUISE_SHARE = 0.6F;
    /** Smoothing per tick of the acceleration the pitch reads. */
    public static final float ACCEL_SMOOTH = 0.45F;
    /** The pitch spring: stiffness and damping per sub-step, sub-steps per tick (a quick settle with a small overshoot). */
    public static final float SPRING_K = 0.5F, SPRING_DAMP = 0.8F;
    public static final int SPRING_STEPS = 4;
    /** The bank at escort speeds: the speed share the bank counts at least, once moving. */
    public static final float BANK_FLOOR = 0.5F;

    /**
     * The target pitch, degrees: {@code basePitch} (the attitude of 0.1.11.45 with its full speed lean) with the speed lean cut
     * to {@link #CRUISE_SHARE} at a slow cruise and the acceleration term added, all times {@code air}.
     *
     * @param forward smoothed forward speed, blocks per tick
     * @param accel smoothed forward acceleration, blocks per tick per tick (negative: braking)
     */
    public static float pitch(float basePitch, float forward, float accel, float air) {
        float a = Mth.clamp(finite(air), 0, 1);
        float f = Mth.clamp(finite(forward) / WingmanPose.FULL_SPEED, 0, 1);
        float share = CRUISE_SHARE + (1 - CRUISE_SHARE) * f * f;
        float speedLean = f * WingmanPose.MAX_LEAN * a;
        float p = finite(basePitch) - (1 - share) * speedLean + accelPitch(accel) * a;
        return Mth.clamp(p, WingmanPose.MIN_PITCH, WingmanPose.MAX_PITCH);
    }

    /** The pitch of an acceleration alone, degrees: a dip forward when it speeds up, a flare back when it brakes. */
    public static float accelPitch(float accel) {
        return Mth.clamp(finite(accel) * ACCEL_LEAN, -FLARE_MAX, DIP_MAX);
    }

    /**
     * One tick of the pitch spring: {@code state} = {pitch, rate}, moved toward {@code target} in {@link #SPRING_STEPS}
     * sub-steps; a non-finite target leaves it.
     */
    public static void spring(float[] state, float target) {
        if (!Float.isFinite(target)) return;
        float dt = 1F / SPRING_STEPS;
        for (int i = 0; i < SPRING_STEPS; i++) {
            state[1] += ((target - state[0]) * SPRING_K - state[1] * SPRING_DAMP) * dt;
            state[0] += state[1] * dt;
        }
        if (!Float.isFinite(state[0]) || !Float.isFinite(state[1])) { state[0] = target; state[1] = 0; }
    }

    /** The extra bank at escort speeds, degrees (none in a hover): the bank counts at least {@link #BANK_FLOOR} of full speed. */
    public static float bank(float turn, float speed, float air) {
        float s = Mth.clamp(finite(speed), 0, 1);
        if (s >= BANK_FLOOR) return 0;
        float moving = Math.min(1, s / 0.15F);
        return Mth.clamp(finite(turn) / WingmanPose.FULL_TURN, -1, 1) * WingmanPose.BANK * (BANK_FLOOR - s) * moving * Mth.clamp(finite(air), 0, 1);
    }

    // ---- the ready hover (client)

    /** The hover bob of the ready hover, blocks (it was 3.5 cm). */
    public static final float BOB = 0.06F;
    /** Ticks between two station-keeping corrections (from, to), of the drift and of the snap back. */
    public static final int JOLT_GAP_MIN = 30, JOLT_GAP_MAX = 60, DRIFT_TICKS = 18, SNAP_TICKS = 4;
    /** Degrees of the drift's tilt, and blocks it slides aside. */
    public static final float JOLT_TILT = 2.6F, JOLT_SLIDE = 0.07F;

    /** Ticks from the start of correction {@code n} of Wingman {@code id} to the next one (a seeded gap per correction). */
    public static int gap(int id, long n) {
        long h = (id * 0x9E3779B97F4A7C15L) ^ (n * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return JOLT_GAP_MIN + (int) Math.floorMod(h, JOLT_GAP_MAX - JOLT_GAP_MIN + 1) + DRIFT_TICKS + SNAP_TICKS;
    }

    /** The side (+1 right, -1 left) of correction {@code n} of Wingman {@code id}. */
    public static int joltSide(int id, long n) { return ((id * 7 + n * 13) & 2) == 0 ? 1 : -1; }

    /**
     * The correction {@code t} ticks after its start: {tilt share, slide share, jet pulse 0..1}. The drift eases out over
     * {@link #DRIFT_TICKS}, the snap back takes {@link #SNAP_TICKS} with a damped swing; the jet fires on the snap.
     */
    public static float[] jolt(float t) {
        float x = finite(t);
        if (x <= 0) return new float[]{0, 0, 0};
        if (x < DRIFT_TICKS) {
            float e = ease(x / DRIFT_TICKS);
            return new float[]{e, e, 0};
        }
        float q = (x - DRIFT_TICKS) / SNAP_TICKS;
        if (q >= 1) return new float[]{0, 0, 0};
        float swing = (float) (Math.exp(-3 * q) * Math.cos(q * Math.PI * 1.5));
        return new float[]{swing, swing, 1 - q};
    }

    // ---- the watch (server)

    /** Outward watch of each formation slot, degrees off the formation's heading (right positive): front pair, outer pair. */
    public static final float[] WATCH = {-30F, 30F, -75F, 75F};
    /** Half width of the head sweep about the watch, degrees; the sweep's period from, its step per slot, ticks. */
    public static final float SWEEP = 25F;
    public static final int SWEEP_PERIOD = 70, SWEEP_STEP = 11;
    /** Degrees per tick a hovering Wingman turns along its sweep, to a threat, and a landed one. */
    public static final float TURN_WATCH = 8F, TURN_THREAT = 25F, TURN_LANDED = 5F;
    /** Blocks within which an untargeted hostile is watched; ticks between the scans for one. */
    public static final double THREAT_RANGE = 16;
    public static final int THREAT_SCAN = 10;
    /** Ticks between two looks back at the owner (from, to), and how long one lasts. */
    public static final int OWNER_LOOK_MIN = 160, OWNER_LOOK_MAX = 300, OWNER_LOOK_TICKS = 10;

    /** The watch of {@code slot}, degrees off the formation's heading. */
    public static float watch(int slot) { return WATCH[Math.floorMod(slot, WATCH.length)]; }

    private static final float[][] SWEEP_KEYS = {{0, -1}, {.16F, -1}, {.3F, .25F}, {.42F, .25F}, {.56F, 1}, {.72F, 1}, {1, -1}};

    /** The head sweep at {@code tick} for {@code slot}, -1..1: a slow pass from side to side with pauses at the ends. */
    public static float sweep(long tick, int slot) {
        int period = SWEEP_PERIOD + Math.floorMod(slot, 4) * SWEEP_STEP;
        float u = (float) Math.floorMod(tick + slot * 19L, period) / period;
        for (int i = 1; i < SWEEP_KEYS.length; i++) {
            if (u <= SWEEP_KEYS[i][0]) {
                float[] a = SWEEP_KEYS[i - 1], b = SWEEP_KEYS[i];
                return Mth.lerp(ease((u - a[0]) / (b[0] - a[0])), a[1], b[1]);
            }
        }
        return -1;
    }

    /** The yaw a watching Wingman looks along, degrees: the formation's heading, the slot's watch and the sweep. */
    public static float watchYaw(float heading, int slot, long tick) {
        return Mth.wrapDegrees(heading + watch(slot) + SWEEP * sweep(tick, slot));
    }

    // ---- the lift-off (server)

    /** Ticks the owner must move before landed Wingmen lift; ticks of the brace; ticks between two slots' lifts. */
    public static final int LIFT_AFTER = 4, BRACE_TICKS = 3, LIFT_STAGGER = 2;
    /** The upward speed of the lift, blocks per tick (it was 0.22). */
    public static final double LIFT_SPEED = 0.32;

    /** Ticks from the owner's first move to the lift of {@code slot}. */
    public static int liftDelay(int slot) { return BRACE_TICKS + Math.floorMod(slot, 8) * LIFT_STAGGER; }

    // ---- the engine (client)

    /** Volume and pitch the engine gains at a full acceleration, and the acceleration counted as full, blocks per tick per tick. */
    public static final float ENGINE_ACCEL_VOLUME = 0.25F, ENGINE_ACCEL_PITCH = 0.15F, ENGINE_FULL_ACCEL = 0.06F;
    /** Loss of speed in one tick (blocks per tick) that sounds a brake. */
    public static final float BRAKE_THUMP = 0.08F;

    /** {volume, pitch} the engine gains from an acceleration of {@code accel} blocks per tick per tick. */
    public static float[] engineAccel(float accel) {
        float k = Mth.clamp(finite(accel) / ENGINE_FULL_ACCEL, 0, 1);
        return new float[]{k * ENGINE_ACCEL_VOLUME, k * ENGINE_ACCEL_PITCH};
    }

    // ---- on foot (client, 0.1.11.324)

    /** Degrees of lean per block per tick per tick of the foot speed's change; the lean into a start and back from a stop. */
    public static final float FOOT_LEAN = 150F, FOOT_DIP = 7F, FOOT_FLARE = 5F;
    /** Ticks over which a part fades between its keyframe pose and its code pose. */
    public static final float FADE_TICKS = 5F;

    /** The lean on foot from the change of the foot speed, degrees (forward positive). */
    public static float footPitch(float footAccel) {
        return Mth.clamp(finite(footAccel) * FOOT_LEAN, -FOOT_FLARE, FOOT_DIP);
    }

    /** One step of a fade weight toward {@code on} over {@link #FADE_TICKS}, {@code dt} ticks on. */
    public static float fade(float mix, boolean on, float dt) {
        float d = Mth.clamp(finite(dt), 0, 1) / FADE_TICKS;
        return Mth.clamp(finite(mix) + (on ? d : -d), 0, 1);
    }

    private static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float finite(float v) { return Float.isFinite(v) ? v : 0; }
}
