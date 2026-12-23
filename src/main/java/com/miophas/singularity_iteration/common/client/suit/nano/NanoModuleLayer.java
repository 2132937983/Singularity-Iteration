// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

// Player hair must remain under the closed integrated respirator.
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class NanoModuleLayer {
    private NanoModuleLayer() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void coverHair(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        var hat = event.getRenderer().getModel().hat;
        if (!hat.visible || player.isSpectator()) return;
        var stack = player.getItemBySlot(EquipmentSlot.HEAD);
        var filter = SuitModuleType.TOXIN_FILTER;
        if (SuitModules.isNanoPiece(stack) && SuitModules.tier(stack, filter.id()) > 0
                && ArmorFeatureState.isEnabled(stack, filter.featureKey())) {
            // PlayerRenderer reapplies the player's skin switches before each Pre event.
            hat.visible = false;
        }
    }

}
