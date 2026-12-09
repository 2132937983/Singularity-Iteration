package com.miophas.singularity_iteration.common.menu.slot;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * 0.1.11.362: a machine slot the player can only take from (outputs, display slots). It replaces nine copies of a
 * {@code LargeSlot} class (whose width and height were never read) and 35 anonymous slots with the same one override.
 */
public class OutputSlot extends SlotItemHandler {
    public OutputSlot(IItemHandler handler, int index, int x, int y) {
        super(handler, index, x, y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }
}
