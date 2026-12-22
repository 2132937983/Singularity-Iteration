package com.miophas.singularity_iteration.core.prefab.inventory;

import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.ApiStatus;

/**
 * An inventory with a fixed number of slots that never loses a saved item (0.1.11.388). The handler of NeoForge takes its size
 * from the save: an old or damaged save makes it too small or too large, and an entry without a slot is dropped. Here the
 * size comes from the machine; entries without a slot, or whose item is missing now, stay in the save as they are.
 */
public class StoredItems extends ItemStackHandler {
    private ListTag overflow = new ListTag();
    /** Items that belong to a slot but found it taken ({@link #keep}); they are saved, and fall out with the block. */
    private final List<Kept> kept = new ArrayList<>(0);
    private boolean emptied;

    private record Kept(int slot, ItemStack stack) {}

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

    /** Takes up to {@code amount} items out of a slot and tells nobody yet: {@link #giveBack} or {@link #changed} follows. */
    @ApiStatus.Internal
    public final ItemStack take(int slot, int amount) {
        if (amount <= 0) return ItemStack.EMPTY;
        ItemStack held = stacks.get(slot);
        if (amount < held.getCount()) return held.split(amount);
        stacks.set(slot, ItemStack.EMPTY);
        return held;
    }

    /** Puts what is left of a {@link #take} into its slot again; what no longer fits there is kept for the slot. */
    @ApiStatus.Internal
    public final void giveBack(int slot, ItemStack rest) {
        if (rest.isEmpty()) return;
        ItemStack held = stacks.get(slot);
        if (held.isEmpty()) stacks.set(slot, rest);
        else if (ItemMoves.same(held, rest)
                && held.getCount() + rest.getCount() <= held.getMaxStackSize()) held.grow(rest.getCount());
        else kept.add(new Kept(slot, rest));
    }

    /** Tells the owner that a slot changed, after a {@link #take} that moved something. */
    @ApiStatus.Internal
    public final void changed(int slot) { onContentsChanged(slot); }

    /** Holds an item that belongs into a slot with no room for it now; {@link #settle} puts it there later. */
    @ApiStatus.Internal
    public final void keep(int slot, ItemStack stack) {
        if (!stack.isEmpty()) kept.add(new Kept(slot, stack.copy()));
    }

    /** True once the block was removed and gave its items away: what comes back now goes into the world. */
    @ApiStatus.Internal
    public final boolean emptied() { return emptied; }

    /** True while items wait for room in their slot. */
    @ApiStatus.Internal
    public final boolean keeps() { return !kept.isEmpty(); }

    /** Puts the kept items into their slots as far as there is room. */
    @ApiStatus.Internal
    public final void settle() {
        if (kept.isEmpty()) return;
        List<Kept> waiting = List.copyOf(kept);
        kept.clear();
        for (Kept entry : waiting) {
            int before = kept.size();
            giveBack(entry.slot, entry.stack);
            if (kept.size() == before) onContentsChanged(entry.slot);
        }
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
        for (Kept waiting : kept) {
            CompoundTag entry = entry(waiting.stack, provider);
            entry.putInt("Slot", waiting.slot);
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
        kept.clear();
        emptied = false;
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getInt("Slot");
            ItemStack stack = parse(provider, entry);
            if (stack.isEmpty() || slot < 0 || slot >= stacks.size()) overflow.add(entry.copy());
            else if (stacks.get(slot).isEmpty()) restore(slot, stack);
            else kept.add(new Kept(slot, stack));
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

    /** Takes out the items that were saved but have no slot here, or no room in it; they fall out with the machine. */
    public List<ItemStack> takeOverflow(HolderLookup.Provider provider) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < overflow.size(); i++) {
            ItemStack stack = parse(provider, overflow.getCompound(i));
            if (!stack.isEmpty()) items.add(stack);
        }
        overflow = new ListTag();
        for (Kept waiting : kept) items.add(waiting.stack);
        kept.clear();
        emptied = true;
        return items;
    }
}
