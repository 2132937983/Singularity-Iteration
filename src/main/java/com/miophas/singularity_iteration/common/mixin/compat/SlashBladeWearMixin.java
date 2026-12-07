// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.compat;

import com.miophas.singularity_iteration.common.armory.blade.BladeResources;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import java.util.function.Consumer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 0.1.11.244: a collab blade with EU does not wear in ordinary use ({@link BladeResources#wear}). Every kind of wear (hits,
 * blocks, slash arts, guards, super arts) comes through {@code damageItem}; SlashBlade's own repair does not.
 */
@Pseudo
@Mixin(targets = "mods.flammpfeil.slashblade.item.ItemSlashBlade", remap = false)
public abstract class SlashBladeWearMixin {
    @Inject(method = "damageItem", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void siteration$poweredBladeDoesNotWear(ItemStack stack, int amount, LivingEntity entity, Consumer<Item> onBroken,
                                                  CallbackInfoReturnable<Integer> cir) {
        CollabBlade kind = CollabBlade.of(stack);
        if (kind != null && amount > 0 && BladeResources.wear(CollabBlade.core(stack), kind, amount, stack.getMaxDamage()) == 0)
            cir.setReturnValue(0);
    }
}
