package com.miophas.singularity_iteration.core.prefab.inventory;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * An inventory with a fixed number of slots that never loses a saved item (0.1.11.388). The handler of NeoForge takes its size
 * from the save: an old or damaged save makes it too small or too large, and an entry without a slot is dropped. Here the
 * size comes from the machine; entries without a slot, or whose item is missing now, stay in the save as they are.
 */
public class StoredItems extends ItemStackHandler {
    private ListTag overflow = new ListTag();

    public StoredItems(int slots) {
        super(slots);
    }

    /** One entry of the save; its slot number is added by the caller. */
    protected CompoundTag entry(ItemStack stack, HolderLookup.Provider provider) {
        return (CompoundTag) stack.save(provider, new CompoundTag());
    }

    /** Puts a loaded stack into its slot; listeners do not hear of it, as with the handler of NeoForge. */
    protected void restore(int slot, ItemStack stack) {
        stacks.set(slot, stack);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (int i = 0; i < stacks.size(); i++) {
            if (stacks.get(i).isEmpty()) continue;
            CompoundTag entry = entry(stacks.get(i), provider);
            entry.putInt("Slot", i);
            list.add(entry);
        }
        list.addAll(overflow.copy());
        CompoundTag tag = new CompoundTag();
        tag.put("Items", list);
        tag.putInt("Size", stacks.size());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        for (int i = 0; i < stacks.size(); i++) restore(i, ItemStack.EMPTY);
        overflow = new ListTag();
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getInt("Slot");
            ItemStack stack = parse(provider, entry);
            if (!stack.isEmpty() && slot >= 0 && slot < stacks.size() && stacks.get(slot).isEmpty()) restore(slot, stack);
            else overflow.add(entry.copy());
        }
        onLoad();
    }

    /** {@link MachineItemHandler} saves the item under "Item"; the handler of NeoForge in the entry itself. Both are read. */
    private static ItemStack parse(HolderLookup.Provider provider, CompoundTag entry) {
        return ItemStack.parse(provider, entry.contains("Item") ? entry.getCompound("Item") : entry).orElse(ItemStack.EMPTY);
    }

    /** Takes out everything, for a block that is removed: the items in the slots and those without one. */
    public List<ItemStack> takeAll(HolderLookup.Provider provider) {
        List<ItemStack> items = takeOverflow(provider);
        for (int i = 0; i < stacks.size(); i++) {
            if (!stacks.get(i).isEmpty()) items.add(stacks.get(i));
            stacks.set(i, ItemStack.EMPTY);
        }
        return items;
    }

    /** Takes out the items that were saved but have no slot here; they fall out with the machine. */
    public List<ItemStack> takeOverflow(HolderLookup.Provider provider) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < overflow.size(); i++) {
            ItemStack stack = parse(provider, overflow.getCompound(i));
            if (!stack.isEmpty()) items.add(stack);
        }
        overflow = new ListTag();
        return items;
    }
}
