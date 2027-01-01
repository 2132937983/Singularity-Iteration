// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.armament.Bend;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.469 (KINESIS): the hand is at the end of a bent arm, and a cloak hangs on the chest, unless a suit has its engines there. */
@Mixin(PlayerModel.class)
public abstract class BentPlayerMixin {
    @Shadow @Final private boolean slim;

    @Inject(method = "translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("HEAD"), cancellable = true)
    private void mio_icif$hand(HumanoidArm side, PoseStack pose, CallbackInfo ci) {
        if (Bend.toHand((PlayerModel<?>) (Object) this, side == HumanoidArm.RIGHT, slim, pose)) ci.cancel();
    }

    @WrapMethod(method = "renderCloak(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V")
    private void mio_icif$cloak(PoseStack pose, VertexConsumer buffer, int light, int overlay, Operation<Void> original) {
        if (Bend.laden((PlayerModel<?>) (Object) this)) return;
        Bend.back(pose, ((PlayerModel<?>) (Object) this).crouching, 1.7F, 1.4F);
        original.call(pose, buffer, light, overlay);
        pose.popPose();
    }
}
