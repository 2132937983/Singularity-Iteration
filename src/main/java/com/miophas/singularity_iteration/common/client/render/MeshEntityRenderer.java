// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Extracts entity-local procedural meshes before the world geometry pass. */
public abstract class MeshEntityRenderer<T extends Entity> extends EntityRenderer<T, MeshEntityRenderer.State> {
    protected MeshEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public final State createRenderState() {
        return new State();
    }

    @Override
    public final void extractRenderState(T entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.geometry = new RenderGeometry();
        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        render(entity, yaw, partialTick, new PoseStack(), state.geometry, state.lightCoords);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        state.geometry.submit(pose, collector);
        super.submit(state, pose, collector, camera);
    }

    protected abstract void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light);
    protected abstract Identifier getTextureLocation(T entity);

    public static final class State extends EntityRenderState {
        private RenderGeometry geometry;
    }
}
