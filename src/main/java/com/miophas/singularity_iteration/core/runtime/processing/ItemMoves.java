// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.processing;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Moves of items between a machine and a neighbour within one call. The machine's own slots are the side that is trusted:
 * it gives up exactly what a neighbour took and takes exactly what a neighbour gave. {@link ItemTransferBuffer} is for
 * machines that also save a move in progress.
 */
public final class ItemMoves {
    private ItemMoves() { }

    /** Up to {@code max} items from the machine's slot into {@code to}, existing stacks first; returns how many went. */
    public static int push(IItemHandler own, int slot, IItemHandler to, int max) {
        ItemStack offer = own.extractItem(slot, max, true).copy();
        if (offer.isEmpty()) return 0;
        int moved = taken(offer, ItemHandlerHelper.insertItemStacked(to, offer.copy(), false));
        if (moved > 0) own.extractItem(slot, moved, false);
        return moved;
    }

    /** Up to {@code max} items from the first slot of {@code from} that fits into the machine's slot; returns how many came. */
    public static int pull(IItemHandler from, IItemHandler own, int slot, int max) {
        ItemStack held = own.getStackInSlot(slot);
        for (int i = 0; i < from.getSlots(); i++) {
            ItemStack there = from.getStackInSlot(i);
            if (there.isEmpty() || !held.isEmpty() && !ItemStack.isSameItemSameComponents(held, there)) continue;
            ItemStack offer = from.extractItem(i, max, true).copy();
            if (offer.isEmpty()) continue;
            int fits = Math.min(max, taken(offer, own.insertItem(slot, offer.copy(), true)));
            if (fits <= 0) continue;
            ItemStack got = from.extractItem(i, fits, false);
            if (!got.isEmpty()) return taken(got, own.insertItem(slot, got.copy(), false));
        }
        return 0;
    }

    /** A remainder that makes no sense (none, another item, more than was offered) counts as all taken: never sent twice. */
    private static int taken(ItemStack offer, ItemStack rest) {
        if (rest == null || rest.isEmpty() || rest.getCount() > offer.getCount() || !ItemStack.isSameItemSameComponents(offer, rest))
            return offer.getCount();
        return offer.getCount() - rest.getCount();
    }
}
