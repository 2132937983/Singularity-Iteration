// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.armory.WingmanDebris;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.429: what a heavy blow and a slam throw up from the ground, besides the light of {@link WingmanStrikeFx}: little blocks of
 * what lies there, which tumble, bounce and lie still for a moment ({@link WingmanDebris}), and a thin dust that rolls out along the
 * ground, slows and tears, lit from below by the cracks. There is never more of either than {@link #MOST_BLOCKS} and
 * {@link #MOST_DUST}, whatever the number of Wingmen; the particles option reduces both, and far away neither is made. With a
 * shader pack the dust is the game's own.
 */
public final class WingmanRubble {
    private WingmanRubble() {}

    private static final int MOST_BLOCKS = 72, MOST_DUST = 140;
    private static final double FAR = 32;

    /** A little block, how long it is there, the part of the texture it shows, and how often it has struck the floor. */
    private static final class Chunk {
        final WingmanDebris body;
        final float life, u, v;
        int landed;

        Chunk(WingmanDebris body, float life, float u, float v) {
            this.body = body;
            this.life = life;
            this.u = u;
            this.v = v;
        }
    }

    /** A puff: of the rolling ring ({@code far}: how far it may go) or, with {@code far} 0, where a block came down. */
    private record Puff(Vec3 from, float born, float life, float turn, float far, float s, float r) { }

    /** What threw it up: a heavy blow, a slam, 0.1.11.436 the thrust of a boost. */
    private enum By { BLOW, SLAM, GUST }

    /** What one blow threw up. */
    private static final class Heap {
        final By by;
        final Vec3 at;
        final float start, size;
        final int stop;
        final float[] rgb, dust;
        final TextureAtlasSprite sprite;
        final int tint;
        float near = 1;
        final List<Chunk> chunks = new ArrayList<>();
        final List<Puff> puffs = new ArrayList<>();

        Heap(By by, Vec3 at, float start, int stop, float size, float[] rgb, float[] dust, TextureAtlasSprite sprite, int tint) {
            this.by = by;
            this.at = at;
            this.start = start;
            this.stop = stop;
            this.size = size;
            this.rgb = rgb;
            this.dust = dust;
            this.sprite = sprite;
            this.tint = tint;
        }

        float clock(float now) { return WingmanStrikeFx.clock(now - start, stop); }

        /** How strongly what threw it up still lights it, 1..0. */
        float glow(float age) { return by == By.GUST ? (float) Math.exp(-0.45 * age) : WingmanStrikeFx.glowing(age, by == By.SLAM); }
    }

    private static final List<Heap> HEAPS = ClientState.perLevel(new ArrayList<>());

    static boolean any() { return !HEAPS.isEmpty(); }

    /** How much of it the player wants to see (the particles option), and none far away. */
    private static float amount(Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(at) > FAR * FAR) return 0;
        return mc.options.particles().get() == ParticleStatus.ALL ? 1 : mc.options.particles().get() == ParticleStatus.DECREASED ? 0.5F : 0;
    }

    /** A blow reaches the ground of {@code state} at {@code at}: false when nothing is thrown up (too far, or not wanted). */
    static boolean strike(Level level, Vec3 at, BlockPos on, BlockState state, boolean slam, float start, int stop, float[] rgb, boolean dusty, RandomSource r) {
        float amount = amount(at);
        if (amount <= 0) return false;
        Minecraft mc = Minecraft.getInstance();
        int blocks = 0, dust = 0;
        for (Heap h : HEAPS) {
            blocks += h.chunks.size();
            dust += h.puffs.size();
        }
        int tint = IClientBlockExtensions.of(state).areBreakingParticlesTinted(state, (ClientLevel) level, on) ? mc.getBlockColors().getColor(state, level, on, 0) : -1;
        TextureAtlasSprite sprite = mc.getBlockRenderer().getBlockModelShaper().getTexture(state, level, on);
        Heap heap = new Heap(slam ? By.SLAM : By.BLOW, at, start, stop, slam ? 1.75F : 1, rgb, colour(sprite, tint), sprite, tint);
        float z = slam ? 1.3F : 1;
        int n = Math.min(Math.round((slam ? 22 : 9) * amount), MOST_BLOCKS - blocks);
        for (int i = 0; i < n; i++) {
            boolean big = i < n * 0.4F;
            float a = Mth.TWO_PI * i * 0.618F + r.nextFloat() * 0.7F, size = (big ? 0.1F + 0.07F * r.nextFloat() : 0.045F + 0.04F * r.nextFloat()) * z,
                out = (0.045F + 0.075F * r.nextFloat()) * z, up = (0.2F + 0.17F * r.nextFloat()) * (big ? 0.92F : 1.1F), from = slam ? 0.2F : 0.12F;
            heap.chunks.add(new Chunk(new WingmanDebris(at.add(Mth.cos(a) * from, size / 2 + 0.01, Mth.sin(a) * from), new Vec3(Mth.cos(a) * out, up, Mth.sin(a) * out), size, r),
                (big ? 30 : 20) + 16 * r.nextFloat() * z, r.nextInt(11) / 16F, r.nextInt(11) / 16F));
        }
        if (dusty) {
            // how far the dust may roll each way: to a wall, and not over an edge
            float[] free = new float[12];
            for (int i = 0; i < free.length; i++) {
                Vec3 way = new Vec3(Mth.cos(i * Mth.TWO_PI / free.length), 0, Mth.sin(i * Mth.TWO_PI / free.length));
                free[i] = free(level, at, way, heap.size);
            }
            int m = Math.min(Math.round((slam ? 44 : 18) * amount), MOST_DUST - dust);
            for (int i = 0; i < m; i++) {
                float a = Mth.positiveModulo(i * 2.39996F + r.nextFloat() * 0.5F, Mth.TWO_PI);
                heap.puffs.add(new Puff(at, 1.2F * r.nextFloat(), (slam ? 26 : 19) + 14 * r.nextFloat(), a, Math.max(0.1F, free[(int) (a / Mth.TWO_PI * free.length) % free.length]),
                    r.nextFloat(), r.nextFloat()));
            }
        }
        if (!heap.chunks.isEmpty() || !heap.puffs.isEmpty()) HEAPS.add(heap);
        return true;
    }

    /** How far dust may roll from {@code at}, at most {@code far}: to a wall, and not over an edge. */
    private static float free(Level level, Vec3 at, Vec3 way, float far) {
        for (int j = 1; j <= 3; j++) if (WingmanStrikeFx.ground(level, at.add(way.scale(far * j / 3)).add(0, 0.4, 0), 0.65) == null) return far * (j - 1) / 3;
        return far;
    }

    /**
     * 0.1.11.436: a boost blows the dust at {@code at} away along {@code way}, more of it the nearer the soles are ({@code near} 0..1),
     * lit for a moment by its fire. As much as {@link #MOST_DUST} allows; none with a shader pack.
     */
    public static void gust(Level level, Vec3 at, Vec3 way, float near, float[] rgb, RandomSource r) {
        float amount = WingmanStrikeFx.lightShader() == null || IrisCompat.shaderPackInUse() ? 0 : amount(at);
        BlockPos on = BlockPos.containing(at.add(0, -0.05, 0));
        BlockState state = level.getBlockState(on);
        int dust = 0;
        for (Heap h : HEAPS) dust += h.puffs.size();
        int n = Math.min(Math.round(22 * amount), MOST_DUST - dust);
        if (n <= 0 || state.getRenderShape() == RenderShape.INVISIBLE) return;
        Minecraft mc = Minecraft.getInstance();
        int tint = IClientBlockExtensions.of(state).areBreakingParticlesTinted(state, (ClientLevel) level, on) ? mc.getBlockColors().getColor(state, level, on, 0) : -1;
        TextureAtlasSprite sprite = mc.getBlockRenderer().getBlockModelShaper().getTexture(state, level, on);
        Heap heap = new Heap(By.GUST, at, WingmanStrikeFx.now(), 0, 2.1F, rgb, colour(sprite, tint), sprite, tint);
        heap.near = near;
        float mid = (float) Mth.atan2(way.z, way.x);
        for (int i = 0; i < n; i++) {
            float turn = mid + (r.nextFloat() - 0.5F) * 2.3F, far = free(level, at, new Vec3(Mth.cos(turn), 0, Mth.sin(turn)), heap.size);
            heap.puffs.add(new Puff(at, 0.25F + 0.8F * r.nextFloat(), 13 + 11 * r.nextFloat(), turn, Math.max(0.1F, far), r.nextFloat(), r.nextFloat()));
        }
        HEAPS.add(heap);
    }

    /** 0.1.11.430: a body comes down on {@code state}: a breath of its dust, no blocks. */
    static void settle(Level level, Vec3 at, BlockPos on, BlockState state, float size, float start, boolean dusty, RandomSource r) {
        float amount = dusty ? amount(at) : 0;
        int dust = 0;
        for (Heap h : HEAPS) dust += h.puffs.size();
        int n = Math.min(Math.round(8 * amount), MOST_DUST - dust);
        if (n <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        int tint = IClientBlockExtensions.of(state).areBreakingParticlesTinted(state, (ClientLevel) level, on) ? mc.getBlockColors().getColor(state, level, on, 0) : -1;
        TextureAtlasSprite sprite = mc.getBlockRenderer().getBlockModelShaper().getTexture(state, level, on);
        Heap heap = new Heap(By.BLOW, at, start, 0, 0.6F * size, new float[3], colour(sprite, tint), sprite, tint);
        for (int i = 0; i < n; i++) heap.puffs.add(new Puff(at, r.nextFloat(), 12 + 8 * r.nextFloat(), i * 2.39996F % Mth.TWO_PI, 0.6F * size, r.nextFloat(), r.nextFloat()));
        HEAPS.add(heap);
    }

    /** The colour of the dust: that of the little blocks, paler and greyer. */
    private static float[] colour(TextureAtlasSprite sprite, int tint) {
        float[] sum = new float[3];
        int n = 0;
        for (int x = 0; x < sprite.contents().width(); x += 2)
            for (int y = 0; y < sprite.contents().height(); y += 2) {
                int abgr = sprite.getPixelRGBA(0, x, y);
                if (abgr >>> 24 < 128) continue;
                n++;
                for (int i = 0; i < 3; i++) sum[i] += (abgr >> 8 * i & 255) / 255F * (tint >> 16 - 8 * i & 255) / 255F;
            }
        float grey = (sum[0] + sum[1] + sum[2]) / 3;
        for (int i = 0; i < 3; i++) sum[i] = n == 0 ? 0.6F : 0.24F + 0.76F * (0.5F * sum[i] + 0.5F * grey) / n;
        return sum;
    }

    /** {@code now}: the ticks of {@link WingmanStrikeFx}. */
    static void tick(Level level, int now) {
        for (Heap h : HEAPS) {
            float age = h.clock(now), dt = Mth.clamp(age - h.clock(now - 1), 0, 1);
            for (Chunk c : h.chunks) {
                double struck = c.body.step(level, dt);
                if (struck > 0 && ++c.landed <= 2 && c.body.size >= 0.1F)   // a breath of dust where it comes down
                    h.puffs.add(new Puff(c.body.at.add(0, -c.body.size / 2, 0), age, 9, 0, 0, c.landed == 1 ? 1 : 0.7F, 0));
            }
            h.chunks.removeIf(c -> age >= c.life);
            h.puffs.removeIf(p -> age >= p.born + p.life);
        }
        HEAPS.removeIf(h -> h.chunks.isEmpty() && h.puffs.isEmpty());
    }

    // ---- the blocks

    private static final RenderType BLOCKS = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS);

    /** Draws the little blocks, then once more the light of the cracks on their faces ({@code lit}: not with a shader pack). */
    static void blocks(MultiBufferSource.BufferSource buffers, Level level, float now, float partial, Vec3 cam, boolean lit, float strength) {
        if (HEAPS.isEmpty()) return;
        VertexConsumer vc = buffers.getBuffer(BLOCKS);
        for (Heap h : HEAPS) for (Chunk c : h.chunks) cube(vc, h, c, h.clock(now), partial, cam, LevelRenderer.getLightColor(level, BlockPos.containing(c.body.at)));
        buffers.endBatch(BLOCKS);
        if (!lit) return;
        RenderType type = SiRenderTypes.STRIKE_SURFACE.apply(TextureAtlas.LOCATION_BLOCKS);
        for (Heap h : HEAPS) {
            float light = h.glow(h.clock(now)) * strength;
            if (light < 0.03F || h.chunks.isEmpty()) continue;
            WingmanStrikeFx.light(h.at.subtract(cam).add(0, 0.03, 0), light * 1.4F, h.by == By.SLAM ? 0.75F : 0.45F, h.rgb);
            VertexConsumer again = buffers.getBuffer(type);
            for (Chunk c : h.chunks) cube(again, h, c, h.clock(now), partial, cam, LightTexture.FULL_BRIGHT);
            buffers.endBatch(type);
        }
    }

    private static void cube(VertexConsumer vc, Heap h, Chunk c, float age, float partial, Vec3 cam, int light) {
        float left = Mth.clamp((c.life - age) / 5, 0, 1), half = c.body.size * left / 2;   // it goes by shrinking into the ground
        if (half < 0.002F) return;
        Vec3 at = c.body.was.lerp(c.body.at, partial).subtract(cam).add(0, half - c.body.size / 2, 0);
        Quaternionf turn = new Quaternionf(c.body.wasTurn).slerp(c.body.turn, partial);
        float u0 = h.sprite.getU(c.u), u1 = h.sprite.getU(c.u + 0.3125F), v0 = h.sprite.getV(c.v), v1 = h.sprite.getV(c.v + 0.3125F);
        int colour = 0xFF000000 | h.tint;
        Vector3f n = new Vector3f(), p = new Vector3f();
        for (int i = 0; i < 6; i++) {
            int axis = i % 3, s = i < 3 ? 1 : -1;
            n.set(0).setComponent(axis, s);
            turn.transform(n);
            for (int k = 0; k < 4; k++) {
                int a = k == 0 || k == 3 ? -1 : 1, b = k < 2 ? -1 : 1;
                p.setComponent(axis, s * half);
                p.setComponent((axis + 1) % 3, a * s * half);   // the other way round on the far side, so that it faces outward
                p.setComponent((axis + 2) % 3, b * half);
                turn.transform(p);
                vc.addVertex((float) at.x + p.x, (float) at.y + p.y, (float) at.z + p.z).setColor(colour).setUv(a < 0 ? u0 : u1, b < 0 ? v0 : v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n.x, n.y, n.z);
            }
        }
    }

    // ---- the dust

    /** A puff as it is now, seen from the camera. */
    private record Seen(Vec3 at, float size, float age, float seed, float alpha, float lit, float ground, float[] colour, float[] rgb) { }

    /** The dust, the farthest first, and under each block its shadow. */
    static void dust(Pen pen, Level level, float now, float partial, Vec3 cam, float strength) {
        if (HEAPS.isEmpty() || pen.plain) return;
        List<Seen> all = new ArrayList<>();
        for (Heap h : HEAPS) {
            float age = h.clock(now), glow = h.glow(age) * strength;
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(h.at.x, h.at.y + 0.1, h.at.z));
            float bright = 0.14F + 0.82F * Math.max(LightTexture.block(light), LightTexture.sky(light) * ((ClientLevel) level).getSkyDarken(partial)) / 15;
            float[] c = {h.dust[0] * bright, h.dust[1] * bright, h.dust[2] * bright};
            for (Chunk k : h.chunks) shadow(pen, h, k, age, partial, cam);
            for (Puff p : h.puffs) {
                float u = (age - p.born) / p.life;
                if (u <= 0 || u >= 1) continue;
                float ground = (float) (p.from.y - cam.y);
                if (p.far == 0) {   // where a block came down
                    float grown = 1 - (float) Math.pow(1 - u, 3);
                    all.add(new Seen(p.from.subtract(cam).add(0, 0.06 + 0.05 * u, 0), (0.07F + 0.13F * grown) * p.s, u * 0.9F, p.s * 7, 0.6F * (1 - u), 0, ground, c, h.rgb));
                    continue;
                }
                float t = age - p.born, out = 1 - (float) Math.exp(-0.2F * t), far = Math.min(p.far, (0.12F + 0.85F * out * (0.45F + 0.55F * p.r)) * h.size),
                    size = (0.13F + 0.27F * out + 0.12F * u) * (0.75F + 0.5F * p.s) * (h.by == By.SLAM ? 1.25F : 1), turn = p.turn + 0.12F * out * (p.s - 0.5F);
                Vec3 at = p.from.subtract(cam).add(Mth.cos(turn) * far, size * 0.42 + (0.02 + 0.24 * p.s * h.size) * u, Mth.sin(turn) * far);
                all.add(new Seen(at, size, u, p.r * 16, (h.by == By.BLOW ? 0.5F : h.by == By.SLAM ? 0.44F : 0.8F * h.near) * (float) Math.pow(1 - u, 1.1) * Math.min(1, u * 14),
                    glow * 0.7F / (1 + Mth.square(far / (0.75F * h.size))), ground, c, h.rgb));
            }
        }
        all.sort(Comparator.comparingDouble(s -> -s.at.lengthSqr()));
        for (Seen s : all) pen.dust(s.at, s.size, Pen.mix(s.colour, s.rgb, s.lit * 0.3F), Pen.mix(s.colour, s.rgb, Math.min(0.85F, s.lit)), s.alpha, s.age, (int) s.seed, s.ground);
    }

    private static void shadow(Pen pen, Heap h, Chunk c, float age, float partial, Vec3 cam) {
        Vec3 at = c.body.was.lerp(c.body.at, partial);
        float high = (float) (at.y - h.at.y), left = Mth.clamp((c.life - age) / 5, 0, 1);
        if (high < 0 || high > 1.2F) return;
        pen.shadow(new Vec3(at.x, h.at.y + 0.008, at.z).subtract(cam), c.body.size * (0.95F + 0.6F * high), 0.5F * left * (1 - high / 1.2F));
    }
}
