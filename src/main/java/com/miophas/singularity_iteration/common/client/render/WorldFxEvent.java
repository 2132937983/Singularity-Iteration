// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.lattice.LatticeSight;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * 0.1.11.419: the moment of a frame to draw light and effects in the world. An effect subscribes to this event instead of a
 * stage of {@link RenderLevelStageEvent}, so one place knows when that is: after the particles, or after the see-through blocks
 * while an Iris shader pack is on ({@link IrisCompat#fxStage}), and never into its shadow map. Posted once a frame, only with a
 * level and a player. 0.1.11.470: while the lattice is open, after the finished level: what is drawn for this event stands out then.
 *
 * <p>Solid parts (the pieces of a mob), passes over the finished picture and see-through lines keep their own stage.
 */
public final class WorldFxEvent extends Event {
    private final RenderLevelStageEvent stage;

    private WorldFxEvent(RenderLevelStageEvent stage) { this.stage = stage; }

    public Camera getCamera() { return stage.getCamera(); }
    public PoseStack getPoseStack() { return stage.getPoseStack(); }
    public DeltaTracker getPartialTick() { return stage.getPartialTick(); }
    public Frustum getFrustum() { return stage.getFrustum(); }
    public Matrix4f getModelViewMatrix() { return stage.getModelViewMatrix(); }
    public Matrix4f getProjectionMatrix() { return stage.getProjectionMatrix(); }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Source {
        private Source() {}

        @SubscribeEvent
        static void stage(RenderLevelStageEvent event) {
            boolean late = LatticeSight.late();
            if (!late && event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) LatticeSight.world(event.getCamera(), event.getProjectionMatrix(), event.getModelViewMatrix());      // with a shader pack: it asks whether its picture is complete
            if (event.getStage() != (late ? RenderLevelStageEvent.Stage.AFTER_LEVEL : IrisCompat.fxStage()) || IrisCompat.isShadowPass()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            if (!late) { NeoForge.EVENT_BUS.post(new WorldFxEvent(event)); return; }
            // 0.1.11.470: the level is finished and its view is gone from the stack: it is put back for what follows
            LatticeSight.world(event.getCamera(), event.getProjectionMatrix(), event.getModelViewMatrix());
            var view = RenderSystem.getModelViewStack();
            view.pushMatrix();
            view.mul(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();
            NeoForge.EVENT_BUS.post(new WorldFxEvent(event));
            mc.renderBuffers().bufferSource().endBatch();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }
}
