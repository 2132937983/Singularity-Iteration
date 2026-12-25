package com.miophas.singularity_iteration.common.client.area;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * 0.1.11.446: a red frame round the block that a machine names as wrong, visible through walls. It goes away after
 * {@link #TICKS}, or when the block there changes.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class PlaceMarker {
    private PlaceMarker() {}

    private static final int TICKS = 600, MOST = 8;
    private static final float EDGE = 0.04F, OUT = 0.01F;
    private static final double FAR = 128;

    private record Mark(BlockState was, long until) {}
    private static final Map<BlockPos, Mark> MARKS = ClientState.perLevel(new HashMap<>());

    public static void show(BlockPos at) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (MARKS.size() >= MOST) MARKS.clear();
        MARKS.put(at.immutable(), new Mark(level.getBlockState(at), level.getGameTime() + TICKS));
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || MARKS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        MARKS.entrySet().removeIf(e -> now >= e.getValue().until || mc.level.getBlockState(e.getKey()) != e.getValue().was);
        if (MARKS.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        float pulse = 0.75F + 0.25F * (float) Math.sin((now % 40 + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 40F * Math.PI * 2);
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer quads = buffers.getBuffer(SiRenderTypes.XRAY_FILL);
        PoseStack pose = event.getPoseStack();
        for (BlockPos at : MARKS.keySet()) {
            if (at.getCenter().distanceToSqr(cam) > FAR * FAR) continue;
            pose.pushPose();
            pose.translate(at.getX() - cam.x, at.getY() - cam.y, at.getZ() - cam.z);
            Matrix4f m = pose.last().pose();
            float a = -OUT, b = 1 + OUT;
            box(quads, m, a, a, a, b, b, b, (int) (48 * pulse));
            for (int i = 0; i < 4; i++) {   // the twelve edges, four for each axis
                float u = (i & 1) == 0 ? a : b - EDGE, v = (i & 2) == 0 ? a : b - EDGE;
                box(quads, m, a, u, v, b, u + EDGE, v + EDGE, (int) (230 * pulse));
                box(quads, m, u, a, v, u + EDGE, b, v + EDGE, (int) (230 * pulse));
                box(quads, m, u, v, a, u + EDGE, v + EDGE, b, (int) (230 * pulse));
            }
            pose.popPose();
        }
        buffers.endBatch(SiRenderTypes.XRAY_FILL);
    }

    private static void box(VertexConsumer q, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int alpha) {
        quad(q, m, alpha, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        quad(q, m, alpha, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(q, m, alpha, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(q, m, alpha, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        quad(q, m, alpha, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(q, m, alpha, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }

    private static void quad(VertexConsumer q, Matrix4f m, int alpha, float... p) {
        for (int i = 0; i < 12; i += 3) q.addVertex(m, p[i], p[i + 1], p[i + 2]).setColor(0xE8, 0x3A, 0x30, alpha);
    }
}
