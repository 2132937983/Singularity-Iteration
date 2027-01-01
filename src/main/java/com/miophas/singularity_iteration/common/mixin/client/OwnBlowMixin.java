// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.handheld.Handling;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.464: a drill is not swung like a stick, and a blade strikes in its own way ({@link Handling#pose}). */
@Mixin(HumanoidModel.class)
public abstract class OwnBlowMixin {
    @Inject(method = "setupAttackAnimation(Lnet/minecraft/world/entity/LivingEntity;F)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void mio_icif$ownBlow(LivingEntity body, float age, CallbackInfo ci) {
        if (((HumanoidModel<?>) (Object) this).attackTime > 0 && body instanceof Player p && Handling.ownBlow(p)) ci.cancel();
    }
}
