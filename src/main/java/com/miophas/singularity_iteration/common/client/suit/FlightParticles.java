// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.particle.PlasmaMistParticle;
import com.miophas.singularity_iteration.common.particle.mio_icif_Particles;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;

/**
 * Client-side volumetric fluid emitters for Special Maneuver Mode V2:
 * <ul>
 *   <li>World-anchored billowing ionized cloud-rings on Phase Breach &amp; Metric Slipstream ignition.</li>
 *   <li>Continuous turbulent plasma mist puffs along the high-speed wake.</li>
 *   <li>Low-altitude water spray walls &amp; ground pressure-dust shockwaves.</li>
 * </ul>
 */
public final class FlightParticles {
    private FlightParticles() {}

    public static void addMist(ClientLevel level,
                               double x, double y, double z,
                               double vx, double vy, double vz,
                               float r0, float g0, float b0,
                               float r1, float g1, float b1,
                               float startScale, float endScale,
                               float peakAlpha, int lifetimeTicks,
                               float drag, float gravityFactor, float turbulence) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) return;
        SpriteSet sprites = PlasmaMistParticle.sprites();
        if (sprites != null) {
            mc.particleEngine.add(new PlasmaMistParticle(
                level, sprites, x, y, z, vx, vy, vz,
                r0, g0, b0, r1, g1, b1,
                startScale, endScale, peakAlpha, lifetimeTicks,
                drag, gravityFactor, turbulence
            ));
        } else {
            level.addParticle(mio_icif_Particles.PLASMA_MIST.get(), x, y, z, vx, vy, vz);
        }
    }

    /**
     * Spawns a persistent (1.8-2.6 s), world-anchored 3D billowing ionized vapor/plasma cloud-ring where a flyer
     * punches through Phase Breach or ignites Stage 4 Metric Slipstream.
     */
    public static void spawnBreachCloudRing(ClientLevel level, Vec3 pos, Vec3 axis, boolean slipstream, boolean ownFirstPerson) {
        if (!FcsClientConfig.vaporEffects()) return;
        Vec3 dir = axis.lengthSqr() > 1.0E-4 ? axis.normalize() : new Vec3(0, 0, 1);
        Vec3 t = FxDraw.perp(dir);
        Vec3 b = dir.cross(t).normalize();
        RandomSource rnd = level.random;

        // 1. Man of Steel scale Multi-Tiered Conical Sonic Cloud Wall (expands to 11..15m radius!)
        int ringCount = ownFirstPerson ? 32 : 60;
        Vec3 origin = ownFirstPerson ? pos.subtract(dir.scale(1.8)) : pos.subtract(dir.scale(0.45));
        for (int i = 0; i < ringCount; i++) {
            double ang = (i + rnd.nextDouble() * 0.75) * (Math.PI * 2.0 / ringCount);
            Vec3 radial = t.scale(Math.cos(ang)).add(b.scale(Math.sin(ang)));
            boolean outerTier = (i % 2 == 0);
            double rStart = (ownFirstPerson ? 1.55 : 0.85) + (outerTier ? 0.65 : 0.0) + rnd.nextDouble() * 0.55;
            double vRad = (outerTier ? (slipstream ? 0.72 : 0.56) : (slipstream ? 0.42 : 0.32)) + rnd.nextDouble() * 0.24;
            double vAft = (outerTier ? -0.14 : -0.05) - rnd.nextDouble() * 0.10;
            Vec3 p = origin.add(radial.scale(rStart)).add(dir.scale((rnd.nextDouble() - 0.5) * 0.55));
            Vec3 vel = radial.scale(vRad).add(dir.scale(vAft));

            // In Metric Slipstream, inner tier spawns dark abyssal void mist surrounded by blazing magenta-gold outer cloud!
            boolean darkCorePuff = slipstream && !outerTier && (i % 4 == 1);
            float r0 = darkCorePuff ? 0.03F : (slipstream ? 1.00F : 0.86F);
            float g0 = darkCorePuff ? 0.01F : (slipstream ? 0.82F : 0.97F);
            float b0 = darkCorePuff ? 0.06F : 1.00F;
            float r1 = darkCorePuff ? 0.08F : (slipstream ? 0.94F : 0.38F);
            float g1 = darkCorePuff ? 0.02F : (slipstream ? 0.22F : 0.54F);
            float b1 = darkCorePuff ? 0.15F : 1.00F;

            float s0 = (outerTier ? 0.68F : 0.48F) + rnd.nextFloat() * 0.25F;
            float s1 = (outerTier ? (slipstream ? 3.25F : 2.75F) : 1.85F) + rnd.nextFloat() * 0.75F;
            int life = (slipstream ? 42 : 36) + rnd.nextInt(18);
            addMist(level, p.x, p.y, p.z, vel.x, vel.y, vel.z,
                r0, g0, b0, r1, g1, b1, s0, s1, darkCorePuff ? 0.85F : 0.50F, life, 0.89F, -0.006F, 0.008F);
        }

        // 2. Axial Prandtl-Glauert ionized funnel mist pulled behind the breach plane
        int coneCount = ownFirstPerson ? 10 : 18;
        for (int i = 0; i < coneCount; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2.0;
            double frac = rnd.nextDouble();
            Vec3 radial = t.scale(Math.cos(ang)).add(b.scale(Math.sin(ang)));
            Vec3 p = origin.subtract(dir.scale(0.5 + frac * 2.2)).add(radial.scale(0.35 + frac * 1.15));
            Vec3 vel = radial.scale(0.10 + frac * 0.14).subtract(dir.scale(0.12 + rnd.nextDouble() * 0.14));
            float r0 = slipstream ? 1.00F : 0.45F;
            float g0 = slipstream ? 0.42F : 0.88F;
            float b0 = slipstream ? 0.88F : 1.00F;
            addMist(level, p.x, p.y, p.z, vel.x, vel.y, vel.z,
                r0, g0, b0, 0.48F, 0.32F, 0.96F,
                0.34F, 1.30F + rnd.nextFloat() * 0.40F, 0.40F,
                26 + rnd.nextInt(16), 0.90F, -0.004F, 0.007F);
        }
    }

    /**
     * Continuously sheds billowing turbulent plasma-mist puffs into the flyer's high-speed wake so the 2.1 s
     * spline stream carries genuine 3D fluid volume in all viewing directions.
     */
    public static void spawnFlightWakeMist(ClientLevel level, Vec3 bodyCenter, Vec3 velocity, double mach,
                                           float slipBlend, boolean ownFirstPerson) {
        if (!FcsClientConfig.vaporEffects() || mach < 0.52) return;
        double spd = velocity.length();
        if (spd < 0.45) return;
        Vec3 dir = velocity.scale(1.0 / spd);
        Vec3 right = FxDraw.perp(dir);
        Vec3 up = dir.cross(right).normalize();
        RandomSource rnd = level.random;

        float intensity = Mth.clamp((float) ((mach - 0.52) / 0.85), 0.15F, 1.0F);
        int count = mach >= 1.55 ? 3 : (mach >= 0.95 ? 2 : (rnd.nextFloat() < intensity ? 1 : 0));
        if (ownFirstPerson && count > 1) count = 1;
        if (count == 0) return;

        float[] lineCol = LightTrailRules.playerLineColor(mach);
        float[] veilCol = LightTrailRules.playerCurtainColor(mach);
        float[] coreCol = LightTrailRules.playerCoreColor(mach);

        for (int i = 0; i < count; i++) {
            int side = (i % 2 == 0) ? 1 : -1;
            if (count == 1) side = rnd.nextBoolean() ? 1 : -1;
            double aft = (ownFirstPerson ? 1.8 : 0.65) + rnd.nextDouble() * Math.min(2.6, spd * 0.75);
            double lat = side * (0.20 + rnd.nextDouble() * 0.16);
            double vert = (rnd.nextDouble() - 0.5) * 0.18;
            Vec3 p = bodyCenter.subtract(dir.scale(aft)).add(right.scale(lat)).add(up.scale(vert));
            Vec3 vel = velocity.scale(0.08 + rnd.nextDouble() * 0.07)
                .add(right.scale(side * (0.03 + 0.05 * rnd.nextDouble())))
                .add(up.scale((rnd.nextDouble() - 0.45) * 0.04));

            float s0 = 0.18F + 0.10F * intensity + 0.06F * slipBlend;
            float s1 = 0.68F + 0.52F * intensity + 0.35F * slipBlend;
            int life = 22 + Math.round(16 * intensity) + rnd.nextInt(10);
            addMist(level, p.x, p.y, p.z, vel.x, vel.y, vel.z,
                Mth.lerp(0.45F, lineCol[0], coreCol[0]),
                Mth.lerp(0.45F, lineCol[1], coreCol[1]),
                Mth.lerp(0.45F, lineCol[2], coreCol[2]),
                veilCol[0], veilCol[1], veilCol[2],
                s0, s1, 0.32F + 0.14F * intensity, life, 0.91F, -0.005F, 0.006F);
        }
    }

    /**
     * Sheds shimmering photon feather embers across the 10-block Giant Wings of Light (Destiny Gundam style!)
     * whenever the flyer is past Phase Breach (> 230 km/h) or in Metric Slipstream.
     */
    public static void spawnWingFeatherEmbers(ClientLevel level, Vec3 bodyCenter, Vec3 velocity,
                                              double mach, float giantWing, float slipBlend, boolean ownFirstPerson) {
        if (!FcsClientConfig.vaporEffects() || giantWing <= 0.22F || ownFirstPerson) return;
        double spd = velocity.length();
        if (spd < 0.8) return;
        Vec3 dir = velocity.scale(1.0 / spd);
        Vec3 right = FxDraw.perp(dir);
        Vec3 up = dir.cross(right).normalize();
        RandomSource rnd = level.random;

        float effMach = Math.max((float) mach, slipBlend > 0.25F ? 2.45F : (float) mach);
        float[] edge = LightTrailRules.playerLineColor(effMach);
        float[] core = LightTrailRules.playerCoreColor(effMach);

        int count = slipBlend > 0.3F ? 6 : 4;
        for (int i = 0; i < count; i++) {
            int side = (i % 2 == 0) ? 1 : -1;
            double spanFrac = 0.20 + 0.80 * rnd.nextDouble();
            double lat = side * (0.35 + 4.35 * giantWing * spanFrac);
            double aft = 0.35 + 1.45 * spanFrac + rnd.nextDouble() * 0.65;
            double vert = (rnd.nextDouble() - 0.35) * 0.85 * giantWing;
            Vec3 p = bodyCenter.add(right.scale(lat)).subtract(dir.scale(aft)).add(up.scale(vert));
            Vec3 vel = velocity.scale(0.14 + 0.12 * rnd.nextDouble())
                .add(right.scale(side * (0.06 + 0.10 * rnd.nextDouble())))
                .add(up.scale((rnd.nextDouble() - 0.4) * 0.08));

            addMist(level, p.x, p.y, p.z, vel.x, vel.y, vel.z,
                core[0], core[1], core[2],
                edge[0], edge[1], edge[2],
                0.22F + 0.12F * rnd.nextFloat(), 0.04F,
                0.82F, 14 + rnd.nextInt(12),
                0.90F, -0.004F, 0.012F);
        }
        if (rnd.nextFloat() < 0.75F) {
            Vec3 spk = bodyCenter.subtract(dir.scale(1.4 + rnd.nextDouble() * 2.2))
                .add(right.scale((rnd.nextDouble() - 0.5) * 0.6))
                .add(up.scale((rnd.nextDouble() - 0.5) * 0.5));
            level.addParticle(ParticleTypes.END_ROD, spk.x, spk.y, spk.z,
                -dir.x * 0.25 + (rnd.nextDouble() - 0.5) * 0.14,
                -dir.y * 0.25 + (rnd.nextDouble() - 0.5) * 0.14,
                -dir.z * 0.25 + (rnd.nextDouble() - 0.5) * 0.14);
        }
    }

    /**
     * Spawns twin outward-roaring walls of ionized water spray + splash droplets when skimming low over water at high speed.
     */
    public static void spawnWaterSkimSpray(ClientLevel level, Vec3 surfacePt, Vec3 horizDir, Vec3 horizRight,
                                           double speed, double mach, float intensity) {
        if (!FcsClientConfig.vaporEffects() || intensity <= 0.04F) return;
        RandomSource rnd = level.random;
        float latSpd = FlightVfxRules.skimSprayLateralSpeed(speed, intensity);
        float[] col = LightTrailRules.playerLineColor(mach);

        int pairs = intensity > 0.65F ? 4 : (intensity > 0.30F ? 3 : 1);
        for (int i = 0; i < pairs; i++) {
            double along = (rnd.nextDouble() - 0.65) * Math.min(5.5, Math.max(1.4, speed * 1.05));
            for (int side : new int[]{-1, 1}) {
                double offsetOut = 0.50 + rnd.nextDouble() * (0.95 + 1.25 * intensity);
                Vec3 p = surfacePt.add(horizDir.scale(along)).add(horizRight.scale(side * offsetOut)).add(0, 0.10 + rnd.nextDouble() * 0.18, 0);
                double vx = horizRight.x * side * latSpd * (0.85 + 0.55 * rnd.nextDouble()) + horizDir.x * speed * 0.14;
                double vz = horizRight.z * side * latSpd * (0.85 + 0.55 * rnd.nextDouble()) + horizDir.z * speed * 0.14;
                double vy = (0.28 + 0.62 * intensity) * (0.75 + 0.65 * rnd.nextDouble());

                // Towering Man-of-Steel water spray column infused with ionized light
                addMist(level, p.x, p.y, p.z, vx, vy, vz,
                    Mth.lerp(0.55F, 0.85F, col[0]),
                    Mth.lerp(0.55F, 0.96F, col[1]),
                    1.0F,
                    Mth.lerp(0.45F, 0.45F, col[0]),
                    Mth.lerp(0.45F, 0.78F, col[1]),
                    1.0F,
                    0.34F + 0.18F * intensity, 1.45F + 1.15F * intensity,
                    0.42F + 0.18F * intensity, 20 + rnd.nextInt(14),
                    0.89F, 0.042F, 0.006F);

                // Crisp physical water dropletsarching alongside the ionized mist wall
                level.addParticle(ParticleTypes.SPLASH, p.x, p.y + 0.05, p.z, vx * 1.15, vy * 1.25, vz * 1.15);
                if (intensity > 0.45F && rnd.nextBoolean()) {
                    level.addParticle(ParticleTypes.CLOUD, p.x, p.y + 0.10, p.z, vx * 0.55, vy * 0.45, vz * 0.55);
                }
            }
        }
    }

    /**
     * Spawns outward-rolling ionized pressure-wave mist along solid terrain when skimming low over ground at high speed.
     */
    public static void spawnGroundSkimWave(ClientLevel level, Vec3 surfacePt, Vec3 horizDir, Vec3 horizRight,
                                           double speed, double mach, float intensity) {
        if (!FcsClientConfig.vaporEffects() || intensity <= 0.05F) return;
        RandomSource rnd = level.random;
        float latSpd = FlightVfxRules.skimSprayLateralSpeed(speed, intensity) * 0.85F;
        float[] col = LightTrailRules.playerLineColor(mach);
        float[] veil = LightTrailRules.playerCurtainColor(mach);

        int pairs = intensity > 0.65F ? 2 : 1;
        for (int i = 0; i < pairs; i++) {
            double along = (rnd.nextDouble() - 0.6) * Math.min(3.8, Math.max(1.0, speed * 0.8));
            for (int side : new int[]{-1, 1}) {
                double offsetOut = 0.55 + rnd.nextDouble() * (0.85 + 0.80 * intensity);
                Vec3 p = surfacePt.add(horizDir.scale(along)).add(horizRight.scale(side * offsetOut)).add(0, 0.12, 0);
                double vx = horizRight.x * side * latSpd * (0.8 + 0.4 * rnd.nextDouble()) + horizDir.x * speed * 0.08;
                double vz = horizRight.z * side * latSpd * (0.8 + 0.4 * rnd.nextDouble()) + horizDir.z * speed * 0.08;
                double vy = 0.05 + 0.14 * intensity * rnd.nextDouble();

                addMist(level, p.x, p.y, p.z, vx, vy, vz,
                    Mth.lerp(0.45F, 0.80F, col[0]),
                    Mth.lerp(0.45F, 0.88F, col[1]),
                    Mth.lerp(0.45F, 0.96F, col[2]),
                    veil[0], veil[1], veil[2],
                    0.28F + 0.12F * intensity, 1.15F + 0.65F * intensity,
                    0.34F + 0.16F * intensity, 18 + rnd.nextInt(12),
                    0.88F, -0.005F, 0.006F);
            }
        }
    }

    /** Spawns a dense radial golden-violet ionized shock cloud wave on Graviton Collapse Slam touchdown. */
    public static void spawnGravitonSlamCloud(ClientLevel level, Vec3 impactPos) {
        if (!FcsClientConfig.vaporEffects()) return;
        RandomSource rnd = level.random;
        int n = 36;
        for (int i = 0; i < n; i++) {
            double ang = (i + rnd.nextDouble() * 0.6) * (Math.PI * 2.0 / n);
            double c = Math.cos(ang), s = Math.sin(ang);
            double spd = 0.36 + rnd.nextDouble() * 0.28;
            addMist(level,
                impactPos.x + c * 0.75, impactPos.y + 0.22, impactPos.z + s * 0.75,
                c * spd, 0.06 + rnd.nextDouble() * 0.10, s * spd,
                1.00F, 0.86F, 0.52F,
                0.62F, 0.32F, 1.00F,
                0.42F, 1.65F + rnd.nextFloat() * 0.45F,
                0.50F, 28 + rnd.nextInt(14),
                0.88F, -0.006F, 0.006F);
        }
    }
}
