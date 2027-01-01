// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.armament.Bend;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.469 (KINESIS): the skin of a player, and armour of the game on it, on arms and legs that bend ({@link Bend}). */
@Mixin(AgeableListModel.class)
public abstract class BentModelMixin {
    @Shadow protected abstract Iterable<ModelPart> headParts();

    @Shadow protected abstract Iterable<ModelPart> bodyParts();

    @Inject(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), cancellable = true)
    private void mio_icif$bends(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        if ((Object) this instanceof HumanoidModel<?> m && Bend.draw(m, headParts(), bodyParts(), pose, buffer, light, overlay, color)) ci.cancel();
    }
}
