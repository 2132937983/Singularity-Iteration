// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.util.Mth;

/**
 * The small rules around the way a Wingman carries itself ({@link WingmanBearing}), as pure math: its speed against its body, the
 * float and the corrections of a hover, the watch each one keeps in its own sector, the lift-off one after another, its thrusters
 * and their sound, and what battle damage shows.
 */
public final class WingmanPoise {
    private WingmanPoise() {}

    // ---- the flight (client)

    /** {ahead, right} of the horizontal motion {@code dx, dz} (blocks per tick) for a body yaw in degrees. */
    public static float[] bodyFrame(double dx, double dz, float bodyYaw) {
        double yaw = Math.toRadians(bodyYaw), sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new float[]{(float) (dz * cos - dx * sin), (float) (-dx * cos - dz * sin)};
    }

    /** 0..1: how much it flies at high speed (from 1.5 to 2.5 blocks per tick ahead), for its effects; none on the ground. */
    public static float proneTarget(float ahead, float air) {
        return Mth.clamp(finite(ahead) - 1.5F, 0, 1) * clamp01(air);
    }

    // ---- the hover (client)

    /** Ticks by which the idle motion of one Wingman is off from another's, so that a salvo does not float in step. */
    public static float phase(int id) { return Math.floorMod(id * 37, 97) * 0.59F; }

    /** The slow float of a hover, blocks: 3.5 cm, 6 cm when it hovers {@code ready}; none on the ground or at speed. */
    public static float hoverBob(float age, float air, float flight, float ready) {
        return Mth.sin(finite(age) * 0.11F) * Mth.lerp(clamp01(ready), 0.035F, 0.06F) * clamp01(air) * (1 - clamp01(flight));
    }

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

    // ---- the landed guard (client)

    /** Blocks within which a hostile keeps the eyes of a guard up; how often it looks over its suit, and for how long, ticks. */
    public static final double ALERT_RANGE = 8;
    public static final int CHECK_EVERY = 640, CHECK_TICKS = 46;

    /** True while the landed guard {@code id} looks over its suit: now and then, each at its own time, never with a hostile near. */
    public static boolean checks(int id, int tick, boolean alert) { return !alert && Math.floorMod(tick + id * 131, CHECK_EVERY) < CHECK_TICKS; }

    // ---- the thrusters and the engine (client)

    /** Length (blocks) of the thrust under a boot, in a beat of two lengths. */
    public static float thrustLength(float speed, float prone, int tick) {
        float base = 0.35F + Mth.clamp(finite(speed), 0, 4) * 0.45F + clamp01(prone) * 0.6F;
        return base * ((tick >> 1 & 1) == 0 ? 1 : 0.82F);
    }

    /** {volume, pitch} of the engine: a low drone in the hover, louder and higher with speed, a kick after a boost, silent when landed. */
    public static float[] engineMix(float speed, int sinceBoost, boolean landed) {
        if (landed) return new float[]{0, 0.8F};
        float s = Mth.clamp(finite(speed) / 2F, 0, 1);
        float kick = sinceBoost >= 0 && sinceBoost < 10 ? (1 - sinceBoost / 10F) * 0.35F : 0;
        return new float[]{Math.min(1F, 0.16F + 0.5F * s + kick), 0.82F + 0.5F * s + kick * 0.6F};
    }

    /** Volume and pitch the engine gains at a full acceleration, and the acceleration counted as full, blocks per tick per tick. */
    public static final float ENGINE_ACCEL_VOLUME = 0.25F, ENGINE_ACCEL_PITCH = 0.15F, ENGINE_FULL_ACCEL = 0.06F;
    /** Loss of speed in one tick (blocks per tick) that sounds a brake. */
    public static final float BRAKE_THUMP = 0.08F;

    /** {volume, pitch} the engine gains from an acceleration of {@code accel} blocks per tick per tick. */
    public static float[] engineAccel(float accel) {
        float k = Mth.clamp(finite(accel) / ENGINE_FULL_ACCEL, 0, 1);
        return new float[]{k * ENGINE_ACCEL_VOLUME, k * ENGINE_ACCEL_PITCH};
    }

    /**
     * 0.1.11.450: {volume, pitch} of an engine that is not whole or has more to pull than itself. {@code thrust}: what its thrusters give
     * now, 0 to 1; {@code core}: how worn the core is; {@code strain}: 0 alone, 1 with another suit on its line. It drops in both when a
     * thruster cuts out, a weak core runs low and uneven, a load makes it louder and lower.
     */
    public static float[] engineWorn(float[] mix, float thrust, float core, float strain, float time) {
        if (mix[0] <= 0) return mix;
        float t = clamp01(thrust), c = clamp01(core), l = clamp01(strain);
        float uneven = 0.05F * c * (Mth.sin(finite(time) * 1.7F) + Mth.sin(time * 0.63F + 1));
        return new float[]{Mth.clamp(mix[0] * (0.45F + 0.55F * t) + 0.14F * l, 0, 1), Mth.clamp(mix[1] * (1 - 0.22F * (1 - t) - 0.16F * c - 0.09F * l) + uneven, 0.5F, 2)};
    }

    /** Blocks a sound goes in a tick. */
    private static final double SOUND = 17.15;

    /** 0.1.11.450: how much higher one hears it that comes nearer with {@code closing} blocks a tick (below 0: it goes away). */
    public static float doppler(double closing) {
        return Double.isFinite(closing) ? (float) Math.max(0.78, Math.min(1.3, SOUND / (SOUND - Math.max(-6, Math.min(5, closing))))) : 1;
    }

    // ---- battle damage (client)

    /**
     * 0 sound, 1 sparks (below {@link WingmanTension#SPARK_BELOW}), 2 also smoke and an unsteady flight (below
     * {@link WingmanTension#SMOKE_BELOW}), for the worse of health and durability.
     */
    public static int damageLevel(float worst) {
        if (!Float.isFinite(worst) || worst >= WingmanTension.SPARK_BELOW) return 0;
        return worst < WingmanTension.SMOKE_BELOW ? 2 : 1;
    }

    /** The unsteady flight of a badly damaged suit: {pitch, roll}, at most 3.5 degrees. */
    public static float[] damageShake(float time, int level, float air) {
        if (level < 2) return new float[]{0, 0};
        float a = clamp01(air), t = finite(time);
        return new float[]{(Mth.sin(t * 0.73F) * 1.6F + Mth.sin(t * 1.91F + 0.4F) * 0.9F) * a,
            (Mth.sin(t * 0.57F + 1.1F) * 2.0F + Mth.sin(t * 2.37F) * 1.2F) * a};
    }

    private static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float clamp01(float v) { return Float.isFinite(v) ? Mth.clamp(v, 0, 1) : 0; }

    private static float finite(float v) { return Float.isFinite(v) ? v : 0; }
}
