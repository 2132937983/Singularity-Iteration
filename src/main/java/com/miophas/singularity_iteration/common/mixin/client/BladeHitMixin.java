// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.handheld.HandFx;
import com.miophas.singularity_iteration.common.client.handheld.Held;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.465: the game tells the client who was hurt and by whom: a cut is shown where a blade really hit ({@link HandFx#struck}), without a message of our own. */
@Mixin(LivingEntity.class)
public abstract class BladeHitMixin {
    @Inject(method = "handleDamageEvent", at = @At("HEAD"), require = 0)
    private void mio_icif$cut(DamageSource source, CallbackInfo ci) { HandFx.struck((LivingEntity) (Object) this, source); }

    /** The same for a blow that was stopped. */
    @Inject(method = "handleEntityEvent", at = @At("HEAD"), require = 0)
    private void mio_icif$blocked(byte event, CallbackInfo ci) {
        if (event == EntityEvent.ATTACK_BLOCKED && ((LivingEntity) (Object) this).level().isClientSide) Held.blocked((LivingEntity) (Object) this);
    }
}
