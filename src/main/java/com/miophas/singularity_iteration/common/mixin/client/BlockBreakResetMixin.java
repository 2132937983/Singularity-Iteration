package com.miophas.singularity_iteration.common.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.miophas.singularity_iteration.common.item.EnergyStackDiff;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 0.1.11.447: a tool that is charged in the hand (by the suit, by a worn pack) keeps the progress of the block it breaks. NeoForge
 * starts the block again when any component of the held stack changes, so a block that takes longer than the time between two
 * charges never broke. The same rule as {@link ItemInHandReequipMixin}: more energy is not another tool.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class BlockBreakResetMixin {
    @WrapOperation(method = "sameDestroyTarget", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;shouldCauseBlockBreakReset(Lnet/minecraft/world/item/ItemStack;)Z"), require = 0)
    private boolean si$ignoreEnergyOnlyChanges(ItemStack from, ItemStack to, Operation<Boolean> original) {
        return original.call(from, to) && !EnergyStackDiff.energyOnly(from, to);
    }
}
