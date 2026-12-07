package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.LivingEntity;

public abstract class MeshHumanoidLayer<E extends LivingEntity, S extends HumanoidRenderState, M extends HumanoidModel<S>>
        extends RenderLayer<S, M> {
    private final Class<E> wearerType;

    protected MeshHumanoidLayer(RenderLayerParent<S, M> parent, Class<E> wearerType) {
        super(parent);
        this.wearerType = wearerType;
    }

    @Override
    public final void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yaw, float pitch) {
        LivingEntity entity = SuitRenderState.wearer(state);
        if (!wearerType.isInstance(entity)) return;
        float partial = state.partialTick;
        RenderGeometry geometry = new RenderGeometry();
        pose.pushPose();
        try {
            render(pose, geometry, light, wearerType.cast(entity), state.walkAnimationPos, state.walkAnimationSpeed,
                partial, state.ageInTicks, yaw, pitch);
        } finally {
            pose.popPose();
        }
        geometry.submit(new PoseStack(), collector);
    }

    protected abstract void render(PoseStack pose, MultiBufferSource buffers, int light, E entity, float limbSwing,
        float limbSwingAmount, float partial, float age, float headYaw, float headPitch);
}
