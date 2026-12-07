// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.util.StackNbt;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.263: what a Replicator makes for an item network (AE2), apart from the player's queue and balance: the settings, the
 * copies it has taken on with the UU-matter the network paid for them, the rest of that UU-matter, and how many of the items
 * in the output slots belong to the network.
 */
public final class NetworkCopies {
    public static final int DEFAULT_PRIORITY = -10, MAX_PRIORITY = 999, MAX_EXCLUDED = 512;

    /** Some copies of an item at a fixed price, paid in advance: a later price does not change it. */
    public static final class Job {
        private final ItemStack item;
        private final int count;
        private final double price, paid;
        private int ticks, undelivered;

        private Job(ItemStack item, int count, double price, double paid, int ticks, int undelivered) {
            this.item = item.copyWithCount(1);
            this.count = count;
            this.price = price;
            this.paid = paid;
            this.ticks = ticks;
            this.undelivered = undelivered;
        }

        public ItemStack item() { return item.copy(); }
        public int count() { return count; }
        /** Of all {@link #count()} copies, in buckets. */
        public double price() { return price; }
        /** What the network paid: the price, rounded up to whole mB. */
        public double paid() { return paid; }
        /** At most one copy a tick: the ticks that are still missing. */
        public int ticksLeft() { return Math.max(0, count - ticks); }
        public void tick() { if (ticks < count) ticks++; }
        public int undelivered() { return undelivered; }
        public void delivered(int amount) { undelivered = Math.max(0, undelivered - amount); }

        private CompoundTag save(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.put("item", StackNbt.save(item, registries));
            tag.putInt("count", count);
            tag.putDouble("price", price);
            tag.putDouble("paid", paid);
            tag.putInt("ticks", ticks);
            tag.putInt("undelivered", undelivered);
            return tag;
        }

        private static @Nullable Job load(CompoundTag tag, HolderLookup.Provider registries) {
            ItemStack item = StackNbt.parseOptional(registries, tag.getCompoundOrEmpty("item"));
            int count = tag.getIntOr("count", 0), ticks = tag.getIntOr("ticks", 0), undelivered = tag.getIntOr("undelivered", 0);
            double price = tag.getDoubleOr("price", 0.0D), paid = tag.getDoubleOr("paid", 0.0D);
            return item.isEmpty() || count < 1 || count > ReplicationQueue.MAX_BATCH || !Double.isFinite(price) || price <= 0 || !Double.isFinite(paid)
                || paid < price || ticks < 0 || undelivered < 1 || undelivered > count ? null : new Job(item, count, price, paid, ticks, undelivered);
        }
    }

    private static final class Owed {
        final ItemStack item;
        int count;

        Owed(ItemStack item, int count) {
            this.item = item.copyWithCount(1);
            this.count = count;
        }
    }

    private boolean enabled;
    private int priority = DEFAULT_PRIORITY;
    private final List<ItemStack> excluded = new ArrayList<>();
    private final List<Owed> owed = new ArrayList<>();
    private @Nullable Job current, waiting;
    private double credit;

    public boolean enabled() { return enabled; }
    public void setEnabled(boolean value) { enabled = value; }
    public int priority() { return priority; }
    public void setPriority(int value) { priority = Math.clamp(value, -MAX_PRIORITY, MAX_PRIORITY); }

    public boolean excluded(ItemStack item) {
        for (ItemStack other : excluded) if (ItemStack.isSameItemSameComponents(other, item)) return true;
        return false;
    }

    /** False when too many items are excluded already. */
    public boolean setExcluded(ItemStack item, boolean value) {
        if (value == excluded(item)) return true;
        if (!value) return excluded.removeIf(other -> ItemStack.isSameItemSameComponents(other, item));
        return excluded.size() < MAX_EXCLUDED && excluded.add(item.copyWithCount(1));
    }

    /** How many copies are made at once: the price of all reaches 1 mB when it can, as the network pays whole mB. */
    public static int batch(ItemStack item, double price) {
        int count = 1, most = Math.min(ReplicationQueue.MAX_BATCH, item.getMaxStackSize());
        while (price * count < 0.001 && count * 2 <= most) count *= 2;
        return count;
    }

    /** Whole mB for an amount in buckets, rounded up. */
    public static long wholeMb(double buckets) { return (long) Math.ceil(buckets * 1000 - 1e-9); }

    public @Nullable Job current() { return current; }
    public @Nullable Job waiting() { return waiting; }

    /** Takes copies on; the caller has checked the price. */
    public void accept(ItemStack item, int count, double price, double paid) { waiting = new Job(item, count, price, Math.max(price, paid), 0, count); }

    /** The waiting copies become the current ones. */
    public @Nullable Job start() {
        current = waiting;
        waiting = null;
        return current;
    }

    /** The current copies are delivered; what was paid beyond the price is kept for the network. */
    public void finish() {
        if (current != null) credit += current.paid - current.price;
        current = null;
    }

    /** Forgets the current copies. */
    public void drop() { current = null; }

    /** UU-matter of the network, in buckets: less than 1 mB unless the network could not take it. */
    public double credit() { return credit; }
    public void addCredit(double buckets) { credit = Math.max(0, credit + buckets); }

    // ---- items of the network in the output slots

    public boolean owes() { return !owed.isEmpty(); }

    /** The items, one each. */
    public List<ItemStack> owedItems() { return owed.stream().map(row -> row.item.copy()).toList(); }

    public int owed(ItemStack item) {
        for (Owed row : owed) if (ItemStack.isSameItemSameComponents(row.item, item)) return row.count;
        return 0;
    }

    /** Counts more (or, with a negative {@code amount}, fewer) of the items in the output slots for the network. */
    public void owe(ItemStack item, int amount) {
        Owed found = null;
        for (Owed row : owed) if (ItemStack.isSameItemSameComponents(row.item, item)) found = row;
        if (found == null) owed.add(found = new Owed(item, 0));
        found.count += amount;
        if (found.count <= 0) owed.remove(found);
    }

    /** Items that someone took out are not owed any more; {@code present}: how many of an item the output slots hold. */
    public void clampOwed(ToIntFunction<ItemStack> present) {
        owed.removeIf(row -> (row.count = Math.min(row.count, present.applyAsInt(row.item))) <= 0);
    }

    // ---- saving

    /** Null when everything is as in a new machine. */
    public @Nullable CompoundTag save(HolderLookup.Provider registries) {
        if (!enabled && priority == DEFAULT_PRIORITY && excluded.isEmpty() && owed.isEmpty() && current == null && waiting == null && credit <= 0) return null;
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("enabled", enabled);
        tag.putInt("priority", priority);
        tag.putDouble("credit", credit);
        ListTag out = new ListTag();
        for (ItemStack item : excluded) out.add(StackNbt.save(item, registries));
        tag.put("excluded", out);
        ListTag rows = new ListTag();
        for (Owed row : owed) {
            CompoundTag saved = new CompoundTag();
            saved.put("item", StackNbt.save(row.item, registries));
            saved.putInt("count", row.count);
            rows.add(saved);
        }
        tag.put("owed", rows);
        if (current != null) tag.put("current", current.save(registries));
        if (waiting != null) tag.put("waiting", waiting.save(registries));
        return tag;
    }

    /** Reads a saved state, an empty tag for a new one. What cannot be read is left out. */
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        enabled = tag.getBooleanOr("enabled", false);
        setPriority(com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "priority", Tag.TAG_INT) ? tag.getIntOr("priority", 0) : DEFAULT_PRIORITY);
        double saved = tag.getDoubleOr("credit", 0.0D);
        credit = Double.isFinite(saved) && saved > 0 ? saved : 0;
        excluded.clear();
        for (Tag value : tag.getListOrEmpty("excluded")) {
            ItemStack item = StackNbt.parseOptional(registries, (CompoundTag) value);
            if (!item.isEmpty()) setExcluded(item, true);
        }
        owed.clear();
        for (Tag value : tag.getListOrEmpty("owed")) {
            CompoundTag row = (CompoundTag) value;
            ItemStack item = StackNbt.parseOptional(registries, row.getCompoundOrEmpty("item"));
            if (!item.isEmpty() && row.getIntOr("count", 0) > 0) owe(item, row.getIntOr("count", 0));
        }
        current = Job.load(tag.getCompoundOrEmpty("current"), registries);
        waiting = Job.load(tag.getCompoundOrEmpty("waiting"), registries);
    }
}
