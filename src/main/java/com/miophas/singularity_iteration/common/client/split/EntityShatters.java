// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.split.EntityShatterPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * 0.1.11.241 (SlashBlade collab R3): models that break up into tiles ({@link EntityShatterPacket}). The entity is recorded as
 * for a split ({@link EntitySplits#body}) and not drawn itself; its faces, in small tiles, leave one after another, drift
 * outward and up, shrink and glow ({@link ShatterTiles}). An entity that cannot be recorded dies as usual.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class EntityShatters {
    private EntityShatters() {}

    private static final int MAX = 12, MAX_TILES = 1400, HIDE = 60, REVIVE = 6;
    private static final List<Shatter> SHATTERS = new ArrayList<>();
    private static int ticks;

    static {
        EntityShatterPacket.HOOK = EntityShatters::accept;
    }

    /** A tile with its middle, its way out and its chance (which says when it leaves). */
    private record Tile(SplitMesh.Face face, Vec3 middle, Vec3 way, float chance) {}

    private record Shatter(Entity entity, Vec3 origin, List<Tile> tiles, float scale, int rgb, int start) {}

    /** True while this entity's tiles stand in for it. */
    public static boolean hides(Entity entity) {
        for (Shatter s : SHATTERS)
            if (s.entity == entity) return !(ticks - s.start > REVIVE && entity.isAlive());
        return false;
    }

    private static void accept(EntityShatterPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (int id : p.ids()) {
            Entity e = mc.level.getEntity(id);
            if (e == null || SHATTERS.size() >= MAX || hides(e) || EntitySplits.hides(e)) continue;
            SplitMesh mesh = EntitySplits.body(mc, e, partial);
            if (mesh == null) continue;
            float scale = SplitMotion.scale(e.getBbWidth());
            float size = 0.2F * scale;
            List<SplitMesh.Face> faces = tiles(mesh, size);
            while (faces.size() > MAX_TILES && size < 4) faces = tiles(mesh, size *= 1.5F);
            // one draw call for each render type
            faces.sort(Comparator.comparingInt(f -> System.identityHashCode(f.type())));
            Vec3 centre = new Vec3(0, e.getBbHeight() * 0.5, 0);
            RandomSource random = RandomSource.create(e.getId());
            List<Tile> tiles = new ArrayList<>(faces.size());
            for (SplitMesh.Face f : faces) {
                Vec3 middle = middle(f.poly());
                Vec3 way = middle.subtract(centre).normalize().add(random.nextDouble() - 0.5, 0.25 + random.nextDouble() * 0.6, random.nextDouble() - 0.5).normalize();
                tiles.add(new Tile(f, middle, way, random.nextFloat()));
            }
            SHATTERS.add(new Shatter(e, e.getPosition(partial), tiles, scale, p.rgb(), ticks));
        }
    }

    private static List<SplitMesh.Face> tiles(SplitMesh mesh, float size) {
        List<SplitMesh.Face> out = new ArrayList<>();
        for (SplitMesh.Face f : mesh.faces)
            for (float[] tile : ShatterTiles.tiles(f.poly(), size)) out.add(new SplitMesh.Face(f.type(), tile, f.overlay(), f.light()));
        return out;
    }

    private static Vec3 middle(float[] poly) {
        double x = 0, y = 0, z = 0;
        int n = poly.length / SplitClip.STRIDE;
        for (int o = 0; o < poly.length; o += SplitClip.STRIDE) {
            x += poly[o];
            y += poly[o + 1];
            z += poly[o + 2];
        }
        return new Vec3(x / n, y / n, z / n);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            SHATTERS.clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        SHATTERS.removeIf(s -> {
            int age = ticks - s.start;
            return s.entity.level() != mc.level || age > HIDE || age > ShatterTiles.LIFE && (s.entity.isRemoved() || s.entity.isAlive());
        });
    }

    @SubscribeEvent
    static void onRenderAfterOpaqueFeatures(RenderLevelStageEvent.AfterOpaqueFeatures event) {
        onRender(event);
    }

    @SubscribeEvent
    static void onRenderAfterTranslucentBlocks(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        onRender(event);
    }

    @SubscribeEvent
    static void onRenderAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRender(event);
    }

    static void onRender(RenderLevelStageEvent event) {
        if (SHATTERS.isEmpty() || IrisCompat.isShadowPass()) return;
        boolean solid = event instanceof RenderLevelStageEvent.AfterOpaqueFeatures, fx = IrisCompat.isFxStage(event);
        if (!solid && !fx) return;
        Minecraft mc = Minecraft.getInstance();
        float now = ticks + (mc.isPaused() ? 0 : Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        VertexConsumer glow = fx ? SiFxBuffers.glow(buffers) : null;
        for (Shatter s : SHATTERS) {
            float age = now - s.start;
            if (age > ShatterTiles.LIFE) continue;
            List<SplitMesh.Face> moved = new ArrayList<>(s.tiles.size());
            pose.pushPose();
            pose.translate(s.origin.x - cam.x, s.origin.y - cam.y, s.origin.z - cam.z);
            Matrix4f m = pose.last().pose();
            for (Tile t : s.tiles) {
                float size = ShatterTiles.size(age, t.chance);
                if (size <= 0) continue;
                Vec3 out = t.way.scale(ShatterTiles.drift(age, t.chance) * s.scale);
                float[] from = t.face.poly(), poly = from.clone();
                for (int o = 0; o < poly.length; o += SplitClip.STRIDE) {
                    poly[o] = (float) (t.middle.x + (from[o] - t.middle.x) * size + out.x);
                    poly[o + 1] = (float) (t.middle.y + (from[o + 1] - t.middle.y) * size + out.y);
                    poly[o + 2] = (float) (t.middle.z + (from[o + 2] - t.middle.z) * size + out.z);
                }
                if (solid) moved.add(new SplitMesh.Face(t.face.type(), poly, t.face.overlay(), t.face.light()));
                else glow(glow, m, poly, s.rgb, light(age, t.chance));
            }
            if (solid) EntitySplits.draw(buffers, pose, moved);
            pose.popPose();
        }
        if (solid) buffers.endBatch();
        else SiFxBuffers.endGlow(buffers);
    }

    /** A flash of the whole body, then each tile lights up as it leaves and fades. */
    private static float light(float age, float chance) {
        float flash = Mth.clamp(1 - age / 4, 0, 1), away = age - ShatterTiles.leaves(chance);
        float leaving = away < -1 ? 0 : away < 0 ? 1 + away : Mth.clamp(1 - away / 10, 0, 1);
        return Math.max(flash * flash * 0.8F, leaving * 0.75F);
    }

    private static void glow(VertexConsumer vc, Matrix4f m, float[] poly, int rgb, float alpha) {
        if (alpha <= 0.02F) return;
        int n = poly.length / SplitClip.STRIDE;
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
        for (int i = 0; i < 4; i++) {
            int o = Math.min(i, n - 1) * SplitClip.STRIDE;
            vc.addVertex(m, poly[o], poly[o + 1], poly[o + 2]).setColor(r, g, b, Mth.clamp(alpha, 0, 1));
        }
    }

    /** For the capture scene. */
    public static String status() {
        StringBuilder out = new StringBuilder();
        for (Shatter s : SHATTERS) out.append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(s.entity.getType()).getPath())
            .append(" (").append(s.tiles.size()).append(" tiles) ");
        return out.toString().trim();
    }
}
