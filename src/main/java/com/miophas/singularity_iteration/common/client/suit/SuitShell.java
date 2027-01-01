// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.armory.SuitCall;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Which of its two shells the quantum suit shows: the frame installed in the chestplate says it. Charge, thrust and the switch for its exterior do not. */
public final class SuitShell {
    private SuitShell() {}

    public static boolean apex(@Nullable LivingEntity wearer) { return wearer != null && apexChest(wearer.getItemBySlot(EquipmentSlot.CHEST)); }

    public static boolean apexChest(ItemStack chest) { return SuitCall.eclipse(chest); }
}
