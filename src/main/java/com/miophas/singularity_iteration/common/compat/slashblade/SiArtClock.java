// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 0.1.11.241 (SlashBlade collab R3, from R2's nano cut): what a slash art does on the click of its sheath. It comes from the
 * server's tick, not from the combo, so once the cut is made another click of the mouse does not undo it. It is lost when
 * the wielder is dead, gone to another level, or no longer holds that blade.
 */
final class SiArtClock {
    private SiArtClock() {}

    private record Due(LivingEntity user, ServerLevel level, CollabBlade kind, int at, Runnable action) {}

    private static final List<Due> WAITING = new ArrayList<>();

    /** Runs {@code action} after {@code ticks}, if {@code user} is still there with a {@code kind} blade in the hand. */
    static void after(int ticks, LivingEntity user, ServerLevel level, CollabBlade kind, Runnable action) {
        WAITING.add(new Due(user, level, kind, level.getServer().getTickCount() + ticks, action));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) return;
        int now = event.getServer().getTickCount();
        List<Due> due = new ArrayList<>();
        WAITING.removeIf(d -> d.at <= now && due.add(d));
        for (Due d : due)
            if (d.user.isAlive() && !d.user.isRemoved() && d.user.level() == d.level && CollabBlade.of(d.user.getMainHandItem()) == d.kind)
                d.action.run();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }
}
