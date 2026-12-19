package com.miophas.singularity_iteration.core.runtime.machine;

import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.423: the item moves of the public API, once for {@code IMachineAPI} and {@code IUpgradeAPI}. A stack goes in whole
 * or not at all: the caller gets only true or false, so a part that stayed behind was lost without a word.
 */
public final class MachineSlots {
    private MachineSlots() {}

    /** True when {@code slot} takes all of {@code stack}. */
    static boolean fits(IItemHandler items, int slot, ItemStack stack) {
        return !stack.isEmpty() && items.insertItem(slot, stack, true).isEmpty();
    }

    /** Puts all of {@code stack} into {@code slot}, or changes nothing. */
    static boolean insert(IItemHandler items, int slot, ItemStack stack) {
        return slot >= 0 && slot < items.getSlots() && fits(items, slot, stack) && items.insertItem(slot, stack, false).isEmpty();
    }

    /** Replaces what is in {@code slot} with {@code stack} (empty: clears it); the old items are gone. Or changes nothing. */
    static boolean replace(IItemHandler items, int slot, ItemStack stack) {
        if (slot < 0 || slot >= items.getSlots() || !stack.isEmpty() && !items.isItemValid(slot, stack)) return false;
        int count = items.getStackInSlot(slot).getCount();
        if (count > 0 && items.extractItem(slot, count, true).getCount() != count) return false;
        ItemStack old = items.extractItem(slot, count, false);
        if (stack.isEmpty() || insert(items, slot, stack)) return true;
        items.insertItem(slot, old, false);
        return false;
    }

    /** The filled upgrade slots. */
    public static List<ItemStack> upgrades(IProducerBlock machine) {
        List<ItemStack> found = new ArrayList<>();
        IItemHandler items = machine.getItemHandler();
        for (int i = 0, start = machine.getUpgradeSlotStart(); i < machine.getUpgradeSlotCount(); i++) {
            ItemStack stack = items.getStackInSlot(start + i);
            if (!stack.isEmpty()) found.add(stack);
        }
        return found;
    }

    /** An empty upgrade slot that takes all of {@code upgrade}, or -1. */
    public static int upgradeSlotFor(IProducerBlock machine, ItemStack upgrade) {
        IItemHandler items = machine.getItemHandler();
        int start = machine.getUpgradeSlotStart();
        for (int slot = start; slot < start + machine.getUpgradeSlotCount(); slot++)
            if (items.getStackInSlot(slot).isEmpty() && fits(items, slot, upgrade)) return slot;
        return -1;
    }

    public static boolean install(IProducerBlock machine, ItemStack upgrade) {
        return insert(machine.getItemHandler(), upgradeSlotFor(machine, upgrade), upgrade);
    }

    /** Takes the upgrade out of upgrade slot {@code index} (0 = the first one). */
    public static ItemStack remove(IProducerBlock machine, int index) {
        if (index < 0 || index >= machine.getUpgradeSlotCount()) return ItemStack.EMPTY;
        int slot = machine.getUpgradeSlotStart() + index;
        IItemHandler items = machine.getItemHandler();
        return items.extractItem(slot, items.getStackInSlot(slot).getCount(), false);
    }
}
