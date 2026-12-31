// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.event;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.WorldSounds;
import com.miophas.singularity_iteration.core.api.item.ICutterItem;
import com.miophas.singularity_iteration.core.api.item.IHammerItem;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** 0.1.11.451: what a player makes with the hammer or the cutter in a crafting grid is heard; a shift-click makes many and sounds once. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class CraftingSounds {
    private CraftingSounds() {}

    /** The grid still holds what was used. */
    @SubscribeEvent
    static void onCrafted(PlayerEvent.ItemCraftedEvent event) { crafted(event.getEntity(), event.getInventory()); }

    public static void crafted(Player player, Container grid) {
        for (int i = 0; i < grid.getContainerSize(); i++) if (used(player, grid.getItem(i).getItem())) return;
    }

    /** True when {@code tool} is the hammer or the cutter. */
    public static boolean used(Player player, Item tool) {
        boolean hammer = tool instanceof IHammerItem;
        if (!hammer && !(tool instanceof ICutterItem)) return false;
        if (!(player instanceof FakePlayer)) WorldSounds.spaced(player, hammer ? mio_icif_sounds.TOOL_HAMMER_STRIKE : mio_icif_sounds.TOOL_CUTTER_SNIP, 4);
        return true;
    }
}
