// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.state;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** 0.1.11.419: the one place that tells {@link ClientState} that a level or a session has ended. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class ClientStateEvents {
    private ClientStateEvents() {}

    /** The level the state belongs to. */
    private static ClientLevel level;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) endLevel();
    }

    /** The level can also go without an unload event (the configuration phase between two servers of a proxy). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void tick(ClientTickEvent.Pre event) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == level) return;
        if (level != null) endLevel();
        level = now;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) { ClientState.endSession(); }

    /** The client makes a new player at a respawn and in another dimension; the kept values go along. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void clone(ClientPlayerNetworkEvent.Clone event) { EntityState.carryOver(event.getOldPlayer(), event.getNewPlayer()); }

    private static void endLevel() {
        level = null;
        ClientState.endLevel();
    }
}
