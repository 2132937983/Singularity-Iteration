// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 0.1.11.488 (BASTION IV): blocks that are open now only for who looks: racks with their flaps away, Armories with their roof up. Their section shows what is behind it instead of a
 * front, and who draws them draws the front. Also asked by the threads that build sections. What nobody has drawn for a while is shut again.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class Ajar {
    private Ajar() { }

    private static final int FORGETS = 20;
    private static final Map<Long, Long> OPEN = ClientState.perLevel(new ConcurrentHashMap<>());

    static boolean open(BlockPos p) { return !OPEN.isEmpty() && OPEN.containsKey(p.asLong()); }

    /** To be said again in every picture while it is open. */
    static void shows(BlockPos p, boolean open) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        boolean was = open ? OPEN.put(p.asLong(), level.getGameTime()) != null : OPEN.remove(p.asLong()) == null;
        if (!was) Minecraft.getInstance().levelRenderer.setSectionDirty(SectionPos.blockToSectionCoord(p.getX()), SectionPos.blockToSectionCoord(p.getY()), SectionPos.blockToSectionCoord(p.getZ()));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.getGameTime() % FORGETS != 0) return;
        GearWallView.ALL.keySet().removeIf(BlockEntity::isRemoved);      // a row knows its racks: what is gone would never be forgotten
        for (Map.Entry<Long, Long> e : OPEN.entrySet()) if (Math.abs(level.getGameTime() - e.getValue()) > FORGETS) shows(BlockPos.of(e.getKey()), false);
    }
}
