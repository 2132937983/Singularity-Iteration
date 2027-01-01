// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.armament.Bend;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** 0.1.11.469 (KINESIS): folded wings lie on a back that moves. */
@Mixin(ElytraLayer.class)
public abstract class BentWingsMixin {
    @WrapMethod(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V")
    private void mio_icif$wings(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, float a, float b, float c, float d, float e, float f, Operation<Void> original) {
        Bend.back(pose, body.isCrouching(), 3, 0);
        original.call(pose, buffers, light, body, a, b, c, d, e, f);
        pose.popPose();
    }
}
