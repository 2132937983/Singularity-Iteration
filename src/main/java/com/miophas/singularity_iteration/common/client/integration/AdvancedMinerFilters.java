package com.miophas.singularity_iteration.common.client.integration;

import com.miophas.singularity_iteration.common.client.screen.AdvancedMinerScreen;
import com.miophas.singularity_iteration.common.client.screen.UiSound;
import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import com.miophas.singularity_iteration.common.network.MarksPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.209: dragging an item from the recipe viewer's list (JEI or EMI) onto a filter slot of the Advanced Miner sets
 * the filter, as a click with the item does; nothing is consumed (the slots only hold a marker) and the server is told.
 */
public final class AdvancedMinerFilters {
    private AdvancedMinerFilters() {}

    /** A filter slot and where it is on the screen (16 x 16 at {@code x, y}). */
    public record Target(Slot slot, int x, int y) {}

    /** The filter slots of the open screen. */
    public static List<Target> targets(AdvancedMinerScreen gui) {
        List<Target> targets = new ArrayList<>();
        for (Slot slot : gui.getMenu().slots)   // 0.1.11.253: the ore list may be shown instead
            if (slot instanceof PhantomSlot && slot.isActive()) targets.add(new Target(slot, gui.getGuiLeft() + slot.x, gui.getGuiTop() + slot.y));
        return targets;
    }

    /** Sets {@code stack} (one of it) as the filter of {@code target}, on the screen and on the server. */
    public static void set(AdvancedMinerScreen gui, Target target, ItemStack stack) {
        if (stack.isEmpty()) return;
        MarksPacket.send(gui.getMenu(), target.slot().index, List.of(stack.copyWithCount(1)));
        UiSound.play(mio_icif_sounds.UI_SLOT);   // 0.1.11.451
    }
}
