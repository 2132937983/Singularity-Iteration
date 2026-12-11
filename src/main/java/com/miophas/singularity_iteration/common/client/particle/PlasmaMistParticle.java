// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Volumetric ionized airwave &amp; plasma mist particle for Special Maneuver flight VFX.
 *
 * <p>Uses {@link ParticleRenderType#PARTICLE_SHEET_TRANSLUCENT} inside the official {@code particles.png} atlas so
 * Bliss Shaders and all Iris/Oculus shader packs natively integrate it into volumetric sky fog, water surface
 * reflections, and graded HDR emissive bloom.
 */
@SuppressWarnings("null")
public final class PlasmaMistParticle extends TextureSheetParticle {
    @Nullable
    private static volatile SpriteSet cachedSprites;

    private final SpriteSet sprites;
    private final float r0, g0, b0;
    private final float r1, g1, b1;
    private final float startScale, endScale;
    private final float peakAlpha;
    private final float drag;
    private final float turbulence;
    private float rollVel;
    private final float phaseSeed;

    public PlasmaMistParticle(ClientLevel level, SpriteSet sprites,
                              double x, double y, double z,
                              double vx, double vy, double vz,
                              float r0, float g0, float b0,
                              float r1, float g1, float b1,
                              float startScale, float endScale,
                              float peakAlpha, int lifetimeTicks,
                              float drag, float gravityFactor, float turbulence) {
        super(level, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;

        this.r0 = r0;
        this.g0 = g0;
        this.b0 = b0;
        this.r1 = r1;
        this.g1 = g1;
        this.b1 = b1;
        this.startScale = startScale;
        this.endScale = endScale;
        this.peakAlpha = Mth.clamp(peakAlpha, 0.05F, 0.96F);
        this.drag = Mth.clamp(drag, 0.70F, 0.99F);
        this.gravity = gravityFactor;
        this.turbulence = turbulence;
        this.hasPhysics = false;

        this.lifetime = Math.max(6, lifetimeTicks);
        this.quadSize = startScale;
        this.roll = level.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.rollVel = (level.random.nextFloat() - 0.5F) * 0.16F;
        this.phaseSeed = level.random.nextFloat() * Mth.TWO_PI;

        this.setColor(r0, g0, b0);
        this.alpha = this.peakAlpha;
        this.setSpriteFromAge(sprites);
    }

    @Nullable
    public static SpriteSet sprites() {
        return cachedSprites;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        float t = (float) this.age / (float) this.lifetime;
        // Billowing expansion: rapid shock decompression over first 25%, then steady turbulent growth
        float expand = 1.0F - (float) Math.pow(1.0F - t, 2.2);
        this.quadSize = Mth.lerp(expand, this.startScale, this.endScale);

        // Smooth chromatic cooling from hot plasma core tint -> ionized atmospheric mist tint
        float colorShift = Mth.clamp(t * 1.25F, 0F, 1F);
        this.setColor(
            Mth.lerp(colorShift, this.r0, this.r1),
            Mth.lerp(colorShift, this.g0, this.g1),
            Mth.lerp(colorShift, this.b0, this.b1)
        );

        // Keep alpha comfortably above particle.fsh's 0.1 threshold through body life, easing out cleanly at tail
        float env = t < 0.08F ? (t / 0.08F) : (float) Math.pow(1.0F - (t - 0.08F) / 0.92F, 1.15);
        this.alpha = Mth.clamp(this.peakAlpha * env, 0.0F, 0.96F);

        // Curl-like sinusoidal drift + aerodynamic deceleration
        if (this.turbulence > 0F) {
            float wave = this.age * 0.24F + this.phaseSeed;
            this.xd += Mth.sin(wave) * this.turbulence;
            this.yd += Mth.cos(wave * 0.83F + 1.1F) * this.turbulence * 0.65F;
            this.zd += Mth.cos(wave * 1.13F) * this.turbulence;
        }
        this.yd -= 0.04D * this.gravity;
        this.move(this.xd, this.yd, this.zd);
        this.xd *= this.drag;
        this.yd *= this.drag;
        this.zd *= this.drag;

        this.roll += this.rollVel;
        this.rollVel *= 0.95F;
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = Mth.clamp((this.age + partialTick) / (float) this.lifetime, 0F, 1F);
        float expand = 1.0F - (float) Math.pow(1.0F - t, 2.2);
        return Mth.lerp(expand, this.startScale, this.endScale);
    }

    @Override
    protected int getLightColor(float partialTick) {
        // Graded self-emission for Bliss Shaders: full-bright 15 blockLight while newly ionized,
        // cooling smoothly to 9 blockLight as it expands into ambient-lit atmospheric vapor mist!
        float t = Mth.clamp((this.age + partialTick) / (float) this.lifetime, 0F, 1F);
        int worldLight = super.getLightColor(partialTick);
        int worldBlock = LightTexture.block(worldLight);
        int worldSky = LightTexture.sky(worldLight);
        int emissiveBlock = Math.round(Mth.lerp(Mth.clamp((t - 0.25F) / 0.75F, 0F, 1F), 15.0F, 9.0F));
        return LightTexture.pack(Math.max(worldBlock, emissiveBlock), Math.max(worldSky, 12));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
            cachedSprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new PlasmaMistParticle(
                level, this.sprites, x, y, z, vx, vy, vz,
                0.76F, 0.96F, 1.0F,
                0.38F, 0.48F, 1.0F,
                0.28F, 0.95F, 0.78F,
                28 + level.random.nextInt(12),
                0.90F, -0.01F, 0.004F
            );
        }
    }
}
