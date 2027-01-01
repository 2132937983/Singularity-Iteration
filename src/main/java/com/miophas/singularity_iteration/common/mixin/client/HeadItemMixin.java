// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.armament.Worn;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.469: earmuffs are no armour for the game, so it stuck the flat picture of the item into the head. They are worn now, by the armour layer. */
@Mixin(CustomHeadLayer.class)
public abstract class HeadItemMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void si$worn(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity wearer, float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (Worn.onHead(wearer)) ci.cancel();
    }
}
