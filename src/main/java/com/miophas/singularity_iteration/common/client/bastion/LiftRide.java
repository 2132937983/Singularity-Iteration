// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.LiftEntity;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * 0.1.11.470 (BASTION): the lifts that are under way here. They go at the end of a tick, when everybody has made his own steps: so what one sees between two ticks goes as smoothly as
 * the deck does, and in the next tick one finds it under one's feet.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class LiftRide {
    private LiftRide() { }

    private static final Set<LiftEntity> ALL = ClientState.perLevel(new LinkedHashSet<>());

    /** 0.1.11.486: those that are under way. */
    static Set<LiftEntity> all() { return ALL; }

    @SubscribeEvent
    static void comes(EntityJoinLevelEvent event) { if (event.getLevel().isClientSide && event.getEntity() instanceof LiftEntity e) ALL.add(e); }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ALL.isEmpty() || mc.level == null || mc.player == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        ALL.removeIf(e -> e.isRemoved() || e.level() != mc.level);
        for (LiftEntity e : ALL) e.step(mc.player);
    }
}
