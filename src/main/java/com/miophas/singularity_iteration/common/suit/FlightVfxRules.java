// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

/**
 * Pure math rules for the Volumetric &amp; Shader-Native Flight VFX System (0.1.11.364):
 * <ul>
 *   <li>2.1-second volumetric expanding plasma wakes &amp; high-G wingtip ionized vortex filaments.</li>
 *   <li>3D parabolic Prandtl-Glauert / electromagnetic bow-shock envelope &amp; view-angle Fresnel softness.</li>
 *   <li>Low-altitude water &amp; ground skimming Kelvin/Mach V-wake and lateral spray wall dynamics.</li>
 * </ul>
 * Client-independent so headless GameTests verify all physical &amp; alpha-falloff invariants directly.
 */
public final class FlightVfxRules {
    private FlightVfxRules() {}

    /** Persistence of a player's volumetric plasma wake in ticks (2.1 s at 20 TPS). */
    public static final float PLAYER_WAKE_AGE_TICKS = 42.0F;
    /** Persistence of a flying Wingman's volumetric plasma trail in ticks (0.8 s). */
    public static final float WINGMAN_WAKE_AGE_TICKS = 16.0F;
    /** Persistence of high-G / supersonic wingtip vortex filaments in ticks (1.1 s). */
    public static final float VORTEX_AGE_TICKS = 22.0F;

    /** Maximum altitude above water or solid terrain (in blocks) where the skimming shock wake forms. */
    public static final double SKIM_MAX_ALTITUDE = 10.5;
    /** Minimum flight speed (in blocks/tick, ~97 km/h) required to disturb water/ground into a skimming wake. */
    public static final double SKIM_MIN_SPEED = 1.35;

    /**
     * Volumetric outer plasma-mist wake half-width (in blocks) along normalized {@code age} (0 at pod, 1 at tail).
     * Starts focused at the dorsal thruster port, billows outward through turbulent mixing, and softly tapers at fadeout.
     */
    public static float wakeMistHalfWidth(float age, double mach) {
        float a = clamp(age);
        float superBoost = smoothstep(0.85F, 1.85F, (float) mach);
        float billow = (float) Math.sin(Math.min(1.0, Math.pow(a, 0.62)) * Math.PI * 0.88);
        return (0.085F + 0.030F * superBoost) + (0.34F + 0.22F * superBoost) * billow;
    }

    /**
     * Incandescent inner plasma core half-width (in blocks) along normalized {@code age} (0..1).
     * Stays narrow so Bliss Shaders HDR bloom produces rich cyan/violet/magenta halos without white-clipping.
     */
    public static float wakeCoreHalfWidth(float age, double mach) {
        float a = clamp(age);
        float superBoost = smoothstep(0.90F, 2.0F, (float) mach);
        float taper = 1.0F - smoothstep(0.0F, 0.58F, a);
        return (0.032F + 0.018F * superBoost) * (0.22F + 0.78F * taper);
    }

    /** Opacity envelope for the hot inner plasma core (concentrated in the fresh first half of the 2.1 s wake). */
    public static float wakeCoreAlpha(float age) {
        float a = clamp(age);
        return (float) Math.pow(1.0F - smoothstep(0.0F, 0.62F, a), 1.45);
    }

    /** Opacity envelope for the billowing outer ionized mist stream over the full 2.1 s wake. */
    public static float wakeMistAlpha(float age) {
        float a = clamp(age);
        float headEase = smoothstep(0.0F, 0.04F, a);
        return headEase * (float) Math.pow(1.0F - a, 1.35);
    }

    /**
     * Strength (0..1) of the twin wingtip / shoulder ionized vortex filaments during high-G banking turns,
     * supersonic Phase Breach cruise, or Metric Slipstream.
     */
    public static float vortexLevel(double mach, float absTurnSpeedDegPerSec, float slipBlend) {
        if (mach < 0.42) return 0F;
        float speedGate = smoothstep(0.42F, 0.82F, (float) mach);
        float gTurn = smoothstep(32.0F, 115.0F, Math.abs(absTurnSpeedDegPerSec)) * speedGate;
        float superVortex = smoothstep(0.96F, 1.35F, (float) mach) * 0.72F;
        return clamp(Math.max(gTurn, Math.max(superVortex, clamp(slipBlend) * 0.95F)));
    }

    /**
     * Strength (0..1) of the 3D parabolic ionized bow-shock envelope around the flyer across pre-breach gather,
     * Phase Breach transit, and sustained Stage 4 Metric Slipstream.
     */
    public static float bowShockAlpha(float gather, float warpSinceTicks, double mach, float slipBlend) {
        float g = clamp(gather) * 0.52F;
        float breach = 0F;
        if (warpSinceTicks >= 0F && warpSinceTicks < 34F) {
            float t = warpSinceTicks / 34F;
            float attack = smoothstep(0F, 0.08F, t);
            breach = attack * (float) Math.pow(1.0F - t, 1.55) * 0.88F;
        }
        float sustained = smoothstep(1.02F, 1.55F, (float) mach) * 0.24F + clamp(slipBlend) * 0.46F;
        return clamp(Math.max(Math.max(g, breach), sustained));
    }

    /**
     * Radius (in blocks) of the 3D parabolic bow-shock envelope at axial fraction {@code axialT} (0 = nose apex, 1 = aft skirt).
     * Narrows into a sharper Mach paraboloid at higher speeds and expands outward during a Phase Breach burst.
     */
    public static float bowShockRadius(float axialT, double mach, float burstExpand) {
        float t = clamp(axialT);
        float machTighten = 1.0F - 0.28F * smoothstep(1.0F, 2.5F, (float) mach);
        float rSpan = (1.38F + 0.85F * clamp(burstExpand)) * machTighten;
        return 0.14F + rSpan * (float) Math.sqrt(t) * (0.72F + 0.28F * t);
    }

    /**
     * View-angle Fresnel softness for 3D curved shock/plume shells: prevents paper-thin edge spikes while keeping
     * smooth volumetric limb brightening and soft face-on translucency.
     */
    public static float fresnelSoftness(double absViewDotNormal) {
        float d = clamp((float) Math.abs(absViewDotNormal));
        float sinTheta = (float) Math.sqrt(Math.max(0.0F, 1.0F - d * d));
        float limb = (float) Math.pow(sinTheta, 0.55);
        return clamp(0.28F + 0.72F * limb * (1.0F - 0.25F * d * d));
    }

    /**
     * Normalized intensity (0..1) of the low-altitude water/ground skimming shock wake.
     * Zero above {@link #SKIM_MAX_ALTITUDE} or below {@link #SKIM_MIN_SPEED}.
     */
    public static float skimIntensity(double speedBlocksPerTick, double altitudeAboveSurface) {
        if (!Double.isFinite(speedBlocksPerTick) || !Double.isFinite(altitudeAboveSurface)) return 0F;
        if (speedBlocksPerTick < SKIM_MIN_SPEED || altitudeAboveSurface >= SKIM_MAX_ALTITUDE || altitudeAboveSurface < -0.6) {
            return 0F;
        }
        float spd = smoothstep((float) SKIM_MIN_SPEED, 3.6F, (float) speedBlocksPerTick)
            * (0.76F + 0.24F * smoothstep(3.6F, 7.8F, (float) speedBlocksPerTick));
        float alt = 1.0F - smoothstep(1.1F, (float) SKIM_MAX_ALTITUDE, (float) Math.max(0.0, altitudeAboveSurface));
        return clamp(spd * (float) Math.pow(alt, 1.30));
    }

    /**
     * Half-angle (in radians) of the V-shaped Kelvin/Mach surface shock wake carved across water or ground.
     * Sweeps from ~34 deg in subsonic skimming down to ~15 deg in 634 km/h Metric Slipstream.
     */
    public static float skimWakeHalfAngleRad(double mach) {
        float sweep = smoothstep(0.55F, 2.45F, (float) mach);
        float deg = 34.0F - 19.0F * sweep;
        return (float) Math.toRadians(deg);
    }

    /** Outward lateral spray velocity (in blocks/tick) for water/ground skimming shock walls. */
    public static float skimSprayLateralSpeed(double speedBlocksPerTick, float intensity) {
        float spdFactor = smoothstep((float) SKIM_MIN_SPEED, 7.5F, (float) speedBlocksPerTick);
        return (0.26F + 0.68F * spdFactor) * (0.45F + 0.55F * clamp(intensity));
    }

    // ---- 4-Stage Escalating Fusion Rules (Chase Cam, Giant Wings of Light Gate, Mach Lances & Singularity Rift)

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

    /** High-frequency aerodynamic Mach camera buffet amplitude (in degrees) for supersonic flight &amp; low-altitude skimming. */
    public static float machBuffetAmplitudeDeg(double mach, float slipBlend, float skimIntensity, float scale) {
        float s = Math.max(0F, Math.min(2F, scale));
        if (s <= 0.001F) return 0F;
        float highMach = 0.20F * smoothstep(0.95F, 1.60F, (float) mach) + 0.16F * clamp(slipBlend);
        float skimVib = 0.22F * clamp(skimIntensity);
        return (highMach + skimVib) * s;
    }

    /** Length (in blocks) of the AC6-style dorsal Mach-Diamond Plasma Thruster Lances (2.4 m -> 5.4 m). */
    public static float machLanceLength(float throttle, double mach, float boostKick, float slipBlend) {
        float thr = clamp(throttle);
        if (thr <= 0.05F && slipBlend <= 0.02F) return 0F;
        float base = 1.65F + 2.35F * thr + 0.85F * smoothstep(0.95F, 1.8F, (float) mach) + 0.75F * clamp(slipBlend);
        return base * (1.0F + 0.35F * clamp(boostKick));
    }

    /** Singularity Event Horizon dark-core inversion strength (0..1), active during Stage 4 Metric Slipstream. */
    public static float singularityVoidStrength(float slipBlend) {
        return smoothstep(0.08F, 0.65F, clamp(slipBlend));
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
