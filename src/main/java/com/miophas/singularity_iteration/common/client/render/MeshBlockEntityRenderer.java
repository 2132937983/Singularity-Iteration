// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Extracts a block entity's procedural mesh before submitting it to the feature renderer. */
public interface MeshBlockEntityRenderer<T extends BlockEntity> extends BlockEntityRenderer<T, MeshBlockEntityRenderer.State> {
    @Override
    default State createRenderState() {
        return new State();
    }

    @Override
    default void extractRenderState(T entity, State state, float partialTick, Vec3 camera,
                                    ModelFeatureRenderer.@Nullable CrumblingOverlay crumble) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, crumble);
        state.geometry = new RenderGeometry();
        render(entity, partialTick, new PoseStack(), state.geometry, state.lightCoords, OverlayTexture.NO_OVERLAY);
    }

    @Override
    default void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        state.geometry.submit(pose, collector);
    }

    void render(T entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay);

    final class State extends BlockEntityRenderState {
        private RenderGeometry geometry;
    }
}
