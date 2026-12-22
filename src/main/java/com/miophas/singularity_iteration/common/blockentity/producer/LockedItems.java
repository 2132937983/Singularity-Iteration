package com.miophas.singularity_iteration.common.blockentity.producer;

import java.util.function.IntPredicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The slots of a machine as the outside may use them: a locked slot shows its item and refuses every change; into a free one goes
 * only what belongs there. 0.1.11.440: the Scanner and the Replicator had a copy each.
 */
record LockedItems(IItemHandlerModifiable items, IntPredicate locked) implements IItemHandlerModifiable {
    @Override public int getSlots() { return items.getSlots(); }
    @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot).copy(); }
    @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
    @Override public boolean isItemValid(int slot, ItemStack stack) { return !locked.test(slot) && items.isItemValid(slot, stack); }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return locked.test(slot) ? stack : items.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return locked.test(slot) ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
    }

    /** Taking out is always fine in a free slot; anything else must belong there and fit. */
    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (locked.test(slot)) return;
        ItemStack held = items.getStackInSlot(slot);
        boolean taking = stack.isEmpty() || ItemStack.isSameItemSameComponents(held, stack) && stack.getCount() <= held.getCount();
        if (taking || isItemValid(slot, stack) && stack.getCount() <= Math.min(getSlotLimit(slot), stack.getMaxStackSize()))
            items.setStackInSlot(slot, stack.copy());
    }
}
