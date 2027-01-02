// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.470 (BASTION): draws things that the game lights by one block ({@link RenderType}s of entities) in the light of the room they stand in ({@link ThingLight}), as the walls
 * round them are. What shines itself stays as it is. share 0..1: how much of it; a thing that leaves its place for the body of a player goes over to the light of the game on the way.
 */
public final class RoomLight implements MultiBufferSource {
    private static final float HIGH = 2.2F;

    private final MultiBufferSource to;
    private final Gleam.Probe probe;
    private final float share, down;
    private final boolean pack = IrisCompat.shaderPackInUse();      // it shades by the normals; without one the shade is in the colour

    private RoomLight(MultiBufferSource to, Gleam.Probe probe, float share, float down) { this.to = to; this.probe = probe; this.share = share; this.down = down; }

    /** For what stands on {@code feet} and is drawn in the space of the camera. */
    public static MultiBufferSource in(ClientLevel level, Vec3 feet, float share, MultiBufferSource buffers) { return in(level, feet, HIGH, share, buffers); }

    /** The same for what is taller, or lower, than a man. */
    public static MultiBufferSource in(ClientLevel level, Vec3 feet, float high, float share, MultiBufferSource buffers) {
        if (share <= .01F || IrisCompat.isShadowPass()) return buffers;
        double eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y;
        return new RoomLight(buffers, ThingLight.at(level, feet.x, feet.y, feet.z, high, high > 5 ? 6 : 4), Math.min(1, share), (float) (eye - SectionPos.blockToSectionCoord(feet.y) * 16.0));
    }

    /** The share of the room in the light of a piece that comes out of a bay or goes back into it. */
    public static float share(ArmoryPieceEntity e, float partial) {
        float u = Curve.glide(e.age(partial) / Math.max(1, e.duration()));
        return e.isReturn() ? u : 1 - u;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        VertexConsumer vc = to.getBuffer(type);
        return type.format() == DefaultVertexFormat.NEW_ENTITY ? new Lit(vc) : vc;
    }

    /** Colour and light wait for the normal, which comes last. */
    /** 0.1.11.492: the next corner has the light it had in a wall ({@link WallLight}), or a share of it. */
    interface Keeps { void keeps(int colour, int light, float share); }

    private final class Lit implements VertexConsumer, Keeps {
        private final VertexConsumer out;
        private final float[] tint = new float[3];
        private float y;
        private int r, g, b, a, block, sky;
        private int wall, wallLight;
        private float keeps;

        Lit(VertexConsumer out) { this.out = out; }

        @Override public void keeps(int colour, int light, float share) { wall = colour; wallLight = light; keeps = share; }
        private int kept(int c, int shift) { return keeps <= 0 ? c : Math.round(Curve.mix(c, wall >> shift & 255, keeps)); }

        @Override public VertexConsumer addVertex(float x, float y, float z) { this.y = y; out.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { this.r = r; this.g = g; this.b = b; this.a = a; return this; }
        @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { block = u; sky = v; return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if ((block | sky << 16) == LightTexture.FULL_BRIGHT) { out.setColor(r, g, b, a).setUv2(block, sky).setNormal(x, y, z); return this; }
            float l = (float) Math.sqrt(x * x + y * y + z * z), n = l < 1e-4F ? 0 : 1 / l;
            probe.at(this.y + down, x * n, n == 0 ? 1 : y * n, z * n, tint);
            float to = Curve.mix(block / 16F, probe.level, share), day = Curve.mix(sky / 16F, probe.sky, share);
            if (keeps > 0) { to = Curve.mix(to, (wallLight & 0xFFFF) / 16F, keeps); day = Curve.mix(day, (wallLight >>> 16) / 16F, keeps); }
            out.setColor(kept(lit(r, 0), 0), kept(lit(g, 1), 8), kept(lit(b, 2), 16), a).setUv2(16 * Math.round(to), 16 * Math.round(day));
            keeps = 0;
            if (pack) out.setNormal(x, y, z); else out.setNormal(x * (1 - share), Curve.mix(y, 1, share), z * (1 - share));
            return this;
        }

        private int lit(int c, int i) { return Math.min(255, Math.round(c * Curve.mix(1, tint[i], share))); }
    }
}
