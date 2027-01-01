// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.handheld.Points;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 0.1.11.464: the line of the electric rod begins at the end of the rod as it is drawn. */
@Mixin(FishingHookRenderer.class)
public abstract class FishingLineMixin {
    @Inject(method = "getPlayerHandPos", at = @At("RETURN"), cancellable = true, require = 0)
    private void mio_icif$rodEnd(Player player, float angle, float partial, CallbackInfoReturnable<Vec3> cir) {
        Vec3 end = Points.of(player, player.getMainHandItem().canPerformAction(ItemAbilities.FISHING_ROD_CAST) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (end != null) cir.setReturnValue(end);
    }
}
