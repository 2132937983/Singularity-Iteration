// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * 0.1.11.445: a bound Armory comes down only by the hand of its owner (or of an operator), whatever the tool. {@link ArmoryBlock} stops
 * the slow way of a hand; wrenches, area mining, machines and creative mode ask this event and nothing else.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
final class ArmoryGuard {
    private ArmoryGuard() {}

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getState().getBlock() instanceof ArmoryBlock)
                || !(event.getLevel().getBlockEntity(ArmoryBlock.basePos(event.getState(), event.getPos())) instanceof mio_icif_armory armory)
                || armory.mayAccess(event.getPlayer())) return;
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer player)
            player.displayClientMessage(Component.translatable("message.mio_icif.armory.owned", armory.ownerName()), true);
    }
}
