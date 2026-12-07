// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * 0.1.11.338 (quantum module look, holomap): a wearer looking at the holomap detail view projects a small hologram cube
 * in front of its visor: a green-cyan wire cube turning slowly, flickering points inside (two red ones), two thin rays back
 * to the visor. It grows in 5 ticks and folds back in 4. Seen by everyone near and by the wearer in third person; an entry
 * that is not refreshed for 3 s goes out.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class HoloViewFx {
    private HoloViewFx() {}

    static final int HOLO = SuitModuleType.HOLOMAP.color(), RED = 0xFF6A4D;
    static final int GROW = 5, FOLD = 4, STALE = 60;

    private static final class View { long on, off = -1, seen; }
    private static final Int2ObjectOpenHashMap<View> VIEWS = new Int2ObjectOpenHashMap<>();
    private static ClientLevel of;

    /** Packet entry. */
    public static void accept(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != of) { VIEWS.clear(); of = mc.level; }
        long now = mc.level.getGameTime();
        View v = VIEWS.get(fx.entityId());
        if (fx.a() > 0.5F) {
            if (v == null || v.off >= 0) {
                v = new View();
                v.on = now;
                VIEWS.put(fx.entityId(), v);
            }
            v.seen = now;
        } else if (v != null && v.off < 0) {
            v.off = now;
        }
    }

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles) || VIEWS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float k = FcsClientConfig.quantumFx();
        if (level == null || level != of) { VIEWS.clear(); return; }
        long now = level.getGameTime();
        VIEWS.int2ObjectEntrySet().removeIf(e -> {
            View v = e.getValue();
            if (v.off < 0 && now - v.seen > STALE) v.off = now;
            return v.off >= 0 && now - v.off > FOLD || level.getEntity(e.getIntKey()) == null;
        });
        if (k <= 0 || VIEWS.isEmpty()) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = now + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        boolean any = false;
        for (var e : VIEWS.int2ObjectEntrySet()) {
            Entity ent = level.getEntity(e.getIntKey());
            if (!(ent instanceof LivingEntity wearer)) continue;
            if (ent == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            View v = e.getValue();
            float a = v.off >= 0 ? Mth.clamp(1 - (float) (time - v.off) / FOLD, 0, 1) : Mth.clamp((float) (time - v.on) / GROW, 0, 1);
            if (a <= 0.01F) continue;
            cube(vc, m, cam, wearer, partial, time, a, k);
            any = true;
        }
        if (any) SiFxBuffers.endGlow(buffers);
    }

    private static void cube(VertexConsumer vc, Matrix4f m, Vec3 cam, LivingEntity wearer, float partial, double time, float a, float k) {
        Vec3 eye = wearer.getEyePosition(partial);
        Vec3 look = wearer.getViewVector(partial);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 c = eye.add(flat.scale(0.62)).add(0, -0.12, 0);
        double s = 0.13 * (0.4 + 0.6 * a);
        double spin = time * 0.05;
        Vec3 ax = new Vec3(Math.cos(spin), 0, Math.sin(spin)), az = new Vec3(-Math.sin(spin), 0, Math.cos(spin)), ay = new Vec3(0, 1, 0);
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            p[i] = c.add(ax.scale((i & 1) == 0 ? -s : s)).add(ay.scale((i & 2) == 0 ? -s * 0.7 : s * 0.7)).add(az.scale((i & 4) == 0 ? -s : s));
        }
        float[] col = FxDraw.rgb(HOLO), red = FxDraw.rgb(RED);
        float al = 0.85F * a * k;
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit < 8; bit <<= 1) {
                int j = i | bit;
                if (j == i) continue;
                FxDraw.line(vc, m, p[i], p[j], cam, 0.012F, col[0], col[1], col[2], al);
            }
        }
        // the floor grid of the little map and its flickering points (two red: the hostiles)
        java.util.Random r = new java.util.Random(wearer.getId() * 7919L);
        for (int i = 0; i < 12; i++) {
            Vec3 q = c.add(ax.scale((r.nextDouble() - 0.5) * 1.6 * s)).add(ay.scale((r.nextDouble() - 0.7) * 1.0 * s)).add(az.scale((r.nextDouble() - 0.5) * 1.6 * s));
            float tw = 0.5F + 0.5F * (float) Math.sin(time * 0.6 + i * 1.7);
            float[] cc = i < 2 ? red : col;
            FxDraw.line(vc, m, q, q.add(0, 0.018, 0), cam, 0.018F, cc[0], cc[1], cc[2], al * tw);
        }
        // two thin rays from the visor to the near corners
        Vec3 visor = eye.add(flat.scale(0.28)).add(0, -0.02, 0);
        FxDraw.line(vc, m, visor, p[0], cam, 0.006F, col[0], col[1], col[2], al * 0.5F);
        FxDraw.line(vc, m, visor, p[1], cam, 0.006F, col[0], col[1], col[2], al * 0.5F);
    }
}
