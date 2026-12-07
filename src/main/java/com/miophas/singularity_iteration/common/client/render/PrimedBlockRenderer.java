// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

/** Renders the fused block through the same block model path as vanilla TNT. */
abstract class PrimedBlockRenderer<T extends Entity> extends EntityRenderer<T, PrimedBlockRenderer.State> {
    private final BlockModelResolver blockModels;
    private final float swellTicks;

    PrimedBlockRenderer(EntityRendererProvider.Context context, float swellTicks) {
        super(context);
        blockModels = context.getBlockModelResolver();
        shadowRadius = 0.5F;
        this.swellTicks = swellTicks;
    }

    protected abstract int fuse(T entity);
    protected abstract BlockState block(T entity);
    protected abstract boolean flashes(int fuse);

    @Override
    public final State createRenderState() {
        return new State();
    }

    @Override
    public final void extractRenderState(T entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        int fuse = fuse(entity);
        state.fuseRemainingInTicks = fuse - partialTick + 1F;
        state.flash = flashes(fuse);
        blockModels.update(state.blockState, block(entity), TntRenderer.BLOCK_DISPLAY_CONTEXT);
    }

    @Override
    public final void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0, 0.5F, 0);
        if (state.fuseRemainingInTicks < swellTicks) {
            float progress = Mth.clamp(1F - state.fuseRemainingInTicks / swellTicks, 0F, 1F);
            progress *= progress;
            progress *= progress;
            float scale = 1F + progress * 0.3F;
            pose.scale(scale, scale, scale);
        }

        pose.mulPose(Axis.YP.rotationDegrees(-90F));
        pose.translate(-0.5F, -0.5F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(90F));
        TntMinecartRenderer.submitWhiteSolidBlock(state.blockState, pose, collector, state.lightCoords, state.flash, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    static final class State extends TntRenderState {
        private boolean flash;
    }
}
