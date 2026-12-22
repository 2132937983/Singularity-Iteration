// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

/**
 * Numbers of the special flight's body and camera that do not need the client (0.1.11.364; the light of the flight moved to
 * {@code client.field} in 0.1.11.444).
 */
public final class FlightVfxRules {
    private FlightVfxRules() {}

    /**
     * Target unfurl (0..1) of the 10-block Giant "Wings of Light":
     * stays strictly 0 below Phase Breach (&le; 230 km/h) so subsonic cruise highlights the AC6 Mach-diamond thruster
     * lances, then explodes open to 1.0 upon entering Phase Breach or Metric Slipstream!
     */
    public static float giantWingTarget(boolean breached, float slipBlend) {
        if (!breached && slipBlend <= 0.05F) return 0F;
        return clamp(Math.max(breached ? 1.0F : 0F, clamp(slipBlend)));
    }

    /**
     * Target steady-state third-person chase camera distance (in blocks) before transient catapult kicks:
     * draws slightly closer during pre-breach gather (3.35 m), opens to 5.8 m in Phase Breach to frame the 10-block
     * Wings of Light, widens to 6.5 m in 634 km/h Metric Slipstream, and compresses to 3.25 m during Air-Brake Flare.
     */
    public static float chaseCamTargetDistance(double mach, float gather, float slipBlend, float brakeFlare, float scale) {
        float s = Math.max(0F, Math.min(2F, scale));
        if (s <= 0.001F) return 4.0F;
        float brk = clamp(brakeFlare);
        float speedOpen = (1.75F * smoothstep(0.92F, 1.45F, (float) mach) + 0.75F * clamp(slipBlend)) * (1.0F - brk);
        float gatherPull = -0.68F * clamp(gather) * (1.0F - smoothstep(0.98F, 1.08F, (float) mach));
        float brakePull = -1.15F * brk;
        float delta = (speedOpen + gatherPull + brakePull) * (0.65F + 0.35F * s);
        return Math.max(2.85F, Math.min(9.5F, 4.0F + delta));
    }

    /**
     * Anthem-style off-center horizontal banking offset (in blocks, along camera-left axis) from yaw turn rate (deg/s):
     * shifts the flyer toward the inner golden-ratio third of the frame so giant wings &amp; curved wakes sweep diagonally.
     */
    public static float chaseCamLateralOffset(float yawRateDegPerSec, double mach, float scale) {
        float s = Math.max(0F, Math.min(2F, scale));
        if (s <= 0.001F) return 0F;
        float cruise = smoothstep(0.25F, 0.85F, (float) mach);
        float normTurn = Math.max(-1F, Math.min(1F, yawRateDegPerSec / 135.0F));
        return normTurn * (1.35F * cruise) * (0.65F + 0.35F * s);
    }

    /**
     * How far the camera trembles, in degrees (0.1.11.444): with the waves that pile up before the barrier and with the ground
     * close by. Past the barrier nothing pushes back any more, and the slipstream is still.
     */
    public static float buffetDegrees(float gather, float lowness, float slipBlend, float scale) {
        float g = clamp(gather);
        return (0.30F * g * g + 0.16F * clamp(lowness)) * (1 - clamp(slipBlend)) * Math.max(0F, Math.min(2F, scale));
    }

    /** Smoothstep utility on [0, 1]. */
    public static float smoothstep(float edge0, float edge1, float x) {
        if (Math.abs(edge1 - edge0) < 1.0E-6F) return x >= edge1 ? 1F : 0F;
        float t = clamp((x - edge0) / (edge1 - edge0));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp(float x) {
        return Float.isFinite(x) ? Math.max(0F, Math.min(1F, x)) : 0F;
    }
}
