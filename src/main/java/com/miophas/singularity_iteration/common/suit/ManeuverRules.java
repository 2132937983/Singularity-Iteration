// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import net.minecraft.world.phys.Vec3;

/**
 * Pure-math flight envelope, dual-core dynamics, autopilot and acoustic-delay rules for Special Maneuver Mode V2.
 *
 * <p>Kept free of client-only classes so both logical sides and headless GameTests can evaluate every stage,
 * threshold, braking curve, geodesic autopilot law, chunk-boundary soft buffer and Graviton Collapse Slam wave.
 */
public final class ManeuverRules {
    private ManeuverRules() {}

    /** Four progressive electromagnetic / metric-phase flight stages. */
    public enum Stage {
        HOVER("hover"),
        DEFLECTION_CRUISE("cruise"),
        PHASE_BREACH("breach"),
        METRIC_SLIPSTREAM("slipstream");

        public final String hudKey;
        Stage(String hudKey) { this.hudKey = hudKey; }
    }

    // ---- Control bitflags for ManeuverControl / ManeuverV2State packets
    public static final byte FLAG_SLIPSTREAM = 1;
    public static final byte FLAG_AIR_BRAKE = 1 << 1;
    public static final byte FLAG_SPEED_LOCK = 1 << 2;
    public static final byte FLAG_AUTOPILOT = 1 << 3;
    public static final byte FLAG_GRAVITON_SLAM = 1 << 4;

    // ---- PhaseTransitCue kinds (512-block long-range visual & delayed acoustic sync)
    public static final byte CUE_PHASE_BREACH = 0;
    public static final byte CUE_SLIPSTREAM_IGNITE = 1;
    public static final byte CUE_DECOHERENCE_COLLAPSE = 2;
    public static final byte CUE_GRAVITON_SLAM = 3;

    // ---- Four-stage speed envelope (blocks per tick; 1 b/t = 20 m/s = 72 km/h)
    /** Stage 1 Lorentz Hover horizontal ceiling (blocks/tick). */
    public static final double HOVER_CEILING = 0.65;
    /** Stage 2 -> Stage 3 Phase Breach threshold (230.4 km/h) and sub-breach re-arm speed (10 % hysteresis). */
    public static final double PHASE_BREACH_SPEED = 3.2;
    public static final double PHASE_BREACH_REARM = 2.88;
    /** Top speed of a Quantum Chestplate with the Graviton Bulwark core (sub-breach zero-drift platform). */
    public static final double GRAVITON_TOP_SPEED = 3.2;
    /** Top speed of a standard Quantum Chestplate without a propulsion/graviton core (324.0 km/h). */
    public static final double STANDARD_TOP_SPEED = 4.5;
    /** Stage 3 top speed with the Advanced Propulsion core before slipstream ignition (396.0 km/h). */
    public static final double PROPULSION_TOP_SPEED = 5.5;
    /** Stage 4 Metric Slipstream top speed with the Advanced Propulsion core (633.6 km/h). */
    public static final double SLIPSTREAM_TOP_SPEED = 8.8;

    // ---- Metric Slipstream coherence & gesture rules
    /** Minimum coherence required to ignite Metric Slipstream. */
    public static final float SLIPSTREAM_MIN_COHERENCE = 12.0F;
    /** Coherence drained per second while sustaining Metric Slipstream (0.5 per tick). */
    public static final float SLIPSTREAM_COHERENCE_PER_SEC = 10.0F;
    /** Minimum speed (blocks/tick) at which double-tapping Boost/Sprint can ignite Metric Slipstream. */
    public static final double SLIPSTREAM_ARM_SPEED = 2.72;
    /** Maximum ticks between two key taps for double-tap gestures (Boost slipstream, Shift autopilot / slam). */
    public static final int DOUBLE_TAP_TICKS = 8;

    // ---- Palm Electromagnetic Air-Brake
    /** Exponential velocity retention per tick during active palm air-braking. */
    public static final double AIR_BRAKE_DECAY = 0.80;
    /** Linear velocity removed per tick during active palm air-braking (blocks/tick^2). */
    public static final double AIR_BRAKE_LINEAR = 0.085;
    /** Speed below which an active air-brake hands control smoothly back to Lorentz Hover. */
    public static final double AIR_BRAKE_HANDOFF_SPEED = 0.22;
    /** Window (ticks) after high-speed air-braking in which Core Discharge / Force Field triggers Kinetic Discharge. */
    public static final int KINETIC_DISCHARGE_WINDOW_TICKS = 16;

    // ---- Graviton Anchor & Graviton Collapse Slam (pure physics shove, zero damage)
    /** Razor-sharp vectoring grip of a Graviton-anchored chestplate while steering in cruise. */
    public static final double GRAVITON_CRUISE_GRIP = 0.82;
    /** Rapid velocity damping per tick when a Graviton-anchored flyer releases controls (zero-drift stop). */
    public static final double GRAVITON_STOP_DRAG = 0.20;
    /** Minimum radar clearance above ground/fluid (blocks) required to trigger Graviton Collapse Slam. */
    public static final double SLAM_MIN_ALTITUDE = 6.0;
    /** Initial downward collapse speed and terminal downward speed (blocks/tick). */
    public static final double SLAM_START_SPEED = 2.2, SLAM_MAX_SPEED = 3.2, SLAM_ACCEL = 0.25;
    /** Minimum and maximum shockwave reach of a Graviton Collapse Slam (blocks). */
    public static final float SLAM_MIN_RADIUS = 5.5F, SLAM_MAX_RADIUS = 9.0F;

    // ---- Geodesic Autopilot & Terrain Warning
    /** Minimum cruise speed (blocks/tick) to engage Speed Lock or Geodesic Autopilot. */
    public static final double LOCK_MIN_SPEED = 0.70;
    /** Safe clearance above terrain ahead maintained by Geodesic Autopilot (blocks). */
    public static final double AUTOPILOT_SAFE_CLEARANCE = 8.0;
    public static final double AUTOPILOT_KP = 0.14, AUTOPILOT_KD = 0.45, AUTOPILOT_MAX_VY = 0.90;

    // ---- Long-range Phase Transit sync & delayed spatial thunder
    /** Broadcast radius (blocks) for high-altitude Phase Breach / Slipstream / Slam cues. */
    public static final double TRANSIT_SYNC_RANGE = 512.0;
    /** Speed of sound in blocks per tick (343 m/s / 20 ticks/s = 17.15 blocks/tick). */
    public static final double SOUND_SPEED_BPT = 17.15;

    /** Top speed (blocks/tick) allowed for the current frame-core and slipstream state. */
    public static double topSpeed(boolean graviton, boolean propulsion, boolean slipstream) {
        if (graviton) return GRAVITON_TOP_SPEED;
        if (propulsion && slipstream) return SLIPSTREAM_TOP_SPEED;
        if (propulsion) return PROPULSION_TOP_SPEED;
        return STANDARD_TOP_SPEED;
    }

    /** Phase index relative to {@link #PHASE_BREACH_SPEED} (1.0 at Phase Breach, ~2.75 at full Metric Slipstream). */
    public static double phaseIndex(double speed) {
        double s = Double.isFinite(speed) ? Math.max(0.0, speed) : 0.0;
        return s / PHASE_BREACH_SPEED;
    }

    /** Phase Breach hysteresis: engages at {@link #PHASE_BREACH_SPEED}, drops back below {@link #PHASE_BREACH_REARM}. */
    public static boolean breached(boolean wasBreached, double speed) {
        double s = Double.isFinite(speed) ? speed : 0.0;
        return s >= PHASE_BREACH_SPEED || (wasBreached && s >= PHASE_BREACH_REARM);
    }

    /** Resolves the active flight stage from speed, core type, slipstream state and hysteresis. */
    public static Stage stage(double speed, float throttle, boolean graviton, boolean slipstream, boolean wasBreached) {
        double s = Double.isFinite(speed) ? Math.max(0.0, speed) : 0.0;
        if (!graviton && slipstream && s >= PHASE_BREACH_REARM * 0.85) return Stage.METRIC_SLIPSTREAM;
        if (!graviton && breached(wasBreached, s)) return Stage.PHASE_BREACH;
        if (throttle > 0.02F || s > HOVER_CEILING) return Stage.DEFLECTION_CRUISE;
        return Stage.HOVER;
    }

    /** True when double-tapping Boost can ignite Metric Slipstream now. */
    public static boolean canIgniteSlipstream(boolean propulsion, boolean graviton, double speed, float coherence, boolean decoherent) {
        if (!propulsion || graviton || decoherent) return false;
        return Double.isFinite(speed) && speed >= SLIPSTREAM_ARM_SPEED
            && Float.isFinite(coherence) && coherence >= SLIPSTREAM_MIN_COHERENCE;
    }

    /** Applies one tick of active Palm Electromagnetic Air-Brake to {@code velocity}. */
    public static Vec3 applyAirBrake(Vec3 velocity) {
        if (velocity == null) return Vec3.ZERO;
        double speed = velocity.length();
        if (!Double.isFinite(speed) || speed <= AIR_BRAKE_HANDOFF_SPEED) return Vec3.ZERO;
        double next = Math.max(0.0, speed * AIR_BRAKE_DECAY - AIR_BRAKE_LINEAR);
        if (next <= AIR_BRAKE_HANDOFF_SPEED) return Vec3.ZERO;
        return velocity.scale(next / speed);
    }

    /**
     * Soft speed ceiling when approaching unloaded chunks ahead: avoids slamming into unloaded chunk boundaries
     * without resorting to client-side {@code noPhysics} desync.
     *
     * @param desiredTop       normal top speed for the active stage
     * @param clearChunksAhead number of loaded chunks verified along the flight path (0..3+)
     */
    public static double chunkBufferLimit(double desiredTop, int clearChunksAhead) {
        double top = Double.isFinite(desiredTop) ? Math.max(0.0, desiredTop) : STANDARD_TOP_SPEED;
        if (clearChunksAhead >= 3) return top;
        if (clearChunksAhead == 2) return Math.min(top, 4.2);
        if (clearChunksAhead == 1) return Math.min(top, 2.1);
        return Math.min(top, 0.85);
    }

    /**
     * Geodesic Autopilot PD vertical velocity controller with forward terrain-clearance lift.
     *
     * @param currentY     flyer's current Y
     * @param targetY      locked cruise altitude Y
     * @param aheadGroundY highest detected solid/fluid surface Y along the forward lookahead (Double.NaN when clear/void)
     * @param currentVy    current vertical velocity (blocks/tick)
     */
    public static double autopilotVertical(double currentY, double targetY, double aheadGroundY, double currentVy) {
        double safeTarget = Double.isFinite(aheadGroundY)
            ? Math.max(targetY, aheadGroundY + AUTOPILOT_SAFE_CLEARANCE)
            : targetY;
        double error = safeTarget - currentY;
        double vy = AUTOPILOT_KP * error - AUTOPILOT_KD * (Double.isFinite(currentVy) ? currentVy : 0.0);
        return Math.max(-AUTOPILOT_MAX_VY, Math.min(AUTOPILOT_MAX_VY, vy));
    }

    /** Normalized strength (0..1; 0 below {@link #SLAM_MIN_ALTITUDE}) of a Graviton Collapse Slam from drop height. */
    public static float slamStrength(double dropBlocks) {
        if (!Double.isFinite(dropBlocks) || dropBlocks < SLAM_MIN_ALTITUDE * 0.8) return 0F;
        float k = clamp01((float) ((dropBlocks - SLAM_MIN_ALTITUDE) / 28.0));
        return 0.45F + 0.55F * k;
    }

    /** Shockwave radius (blocks) of a Graviton Collapse Slam of {@code strength} (0..1). */
    public static float slamRadius(float strength) {
        return SLAM_MIN_RADIUS + (SLAM_MAX_RADIUS - SLAM_MIN_RADIUS) * clamp01(strength);
    }

    /**
     * Pure-physics zero-damage shove {horizontal, vertical} (blocks/tick) of a Graviton Collapse Slam
     * at {@code distance} blocks from the impact point.
     */
    public static float[] slamShove(float distance, float strength) {
        float s = clamp01(strength);
        if (s <= 0F || !Float.isFinite(distance) || distance < 0F) return new float[]{0F, 0F};
        float r = slamRadius(s);
        if (distance >= r) return new float[]{0F, 0F};
        float falloff = 1.0F - distance / r;
        float horiz = falloff * (0.95F + 1.10F * s);
        float vert = (0.35F + 0.65F * falloff) * (0.36F + 0.32F * s);
        return new float[]{horiz, vert};
    }

    /**
     * True 3D felt G-load from consecutive per-tick velocity vectors (blocks/tick):
     * {@code |a + g_up| / g}, where {@code 1 b/t = 20 m/s} and {@code dt = 0.05 s}, so {@code a_mps2 = dv * 400}.
     * Level steady flight or hover yields {@code 1.0 G}; a steep high-speed turn yields {@code 3..9+ G}.
     */
    public static float gLoad(Vec3 prevVel, Vec3 nowVel) {
        if (prevVel == null || nowVel == null) return 1.0F;
        double ax = (nowVel.x - prevVel.x) * 400.0;
        double ay = (nowVel.y - prevVel.y) * 400.0 + 9.81;
        double az = (nowVel.z - prevVel.z) * 400.0;
        double g = Math.sqrt(ax * ax + ay * ay + az * az) / 9.81;
        return Double.isFinite(g) ? Math.max(0.0F, Math.min(15.0F, (float) g)) : 1.0F;
    }

    /**
     * Radar terrain warning level from radar altitude {@code ralt} (blocks above ground) and downward/forward speed:
     * {@code 0 = clear}, {@code 1 = amber caution}, {@code 2 = red pull-up warning}.
     */
    public static int terrainWarning(double ralt, double speed, double verticalSpeedBpt) {
        if (!Double.isFinite(ralt) || ralt < 0 || speed < 1.2) return 0;
        double sink = Math.max(0.0, -verticalSpeedBpt);
        double dangerAlt = 4.5 + speed * 1.4 + sink * 6.0;
        if (ralt <= dangerAlt * 0.55) return 2;
        if (ralt <= dangerAlt) return 1;
        return 0;
    }

    /** Frame-rate-independent exponential smoothing factor {@code 1 - exp(-rate * dt)}. */
    public static float expAlpha(float rate, float dtSeconds) {
        if (!Float.isFinite(rate) || !Float.isFinite(dtSeconds) || rate <= 0F || dtSeconds <= 0F) return 0F;
        float dt = Math.min(0.1F, dtSeconds);
        return 1.0F - (float) Math.exp(-rate * dt);
    }

    /** Speed-of-sound acoustic delay (in game ticks, 0..60) for an observer {@code distanceBlocks} away. */
    public static int soundDelayTicks(double distanceBlocks) {
        if (!Double.isFinite(distanceBlocks) || distanceBlocks <= 24.0) return 0;
        return (int) Math.min(60L, Math.round((distanceBlocks - 24.0) / SOUND_SPEED_BPT));
    }

    /** Distance-attenuated volume (0..1.35) for long-range spatial thunder across {@link #TRANSIT_SYNC_RANGE}. */
    public static float distantThunderVolume(double distanceBlocks) {
        if (!Double.isFinite(distanceBlocks) || distanceBlocks > TRANSIT_SYNC_RANGE) return 0F;
        double d = Math.max(16.0, distanceBlocks);
        double spread = Math.sqrt(48.0 / Math.max(48.0, d));
        double edge = clamp01((float) ((TRANSIT_SYNC_RANGE - d) / 80.0));
        return (float) (1.25 * spread * edge);
    }

    /** Atmospheric low-pass pitch shift (0.56..1.0) for distant spatial thunder. */
    public static float distantThunderPitch(double distanceBlocks) {
        if (!Double.isFinite(distanceBlocks)) return 1.0F;
        float frac = clamp01((float) (distanceBlocks / TRANSIT_SYNC_RANGE));
        return 1.0F - 0.44F * frac;
    }

    private static float clamp01(float v) {
        return Float.isFinite(v) ? Math.max(0.0F, Math.min(1.0F, v)) : 0.0F;
    }
}
