// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.util.StackNbt;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.262: what a Replicator is to make, in order: rows of an item and how many (or endless), at most {@link #SIZE}. */
public final class ReplicationQueue {
    public static final int SIZE = 8, MAX_COUNT = 9999, ENDLESS = 0;
    /** The most copies of one crafting step of an item network. */
    public static final int MAX_BATCH = 64;
    /** Why a row is left out for now. */
    public static final int READY = 0, NO_PATTERN = 1, NO_PRICE = 2;

    /** A row. Its item is never changed. */
    public static final class Row {
        private final int id;
        private final ItemStack item;
        private final boolean builder;
        private int total, made;
        /** Worked out by the machine, not saved. */
        private int issue;

        private Row(int id, ItemStack item, int total, int made, boolean builder) {
            this.id = id;
            this.item = item.copyWithCount(1);
            this.total = total;
            this.made = made;
            this.builder = builder;
        }

        public int id() { return id; }
        public ItemStack item() { return item.copy(); }
        public boolean is(ItemStack other) { return ItemStack.isSameItemSameComponents(item, other); }
        /** How many to make, {@link #ENDLESS} for no end. */
        public int total() { return total; }
        public int made() { return made; }
        public boolean endless() { return total == ENDLESS; }
        /** How many are left; 0 for an endless row. */
        public int left() { return endless() ? 0 : total - made; }
        /** An order of a Blueprint Builder. */
        public boolean builder() { return builder; }
        public int issue() { return issue; }
        public void setIssue(int issue) { this.issue = issue; }
    }

    private final List<Row> rows = new ArrayList<>();
    private int lastId;

    public List<Row> rows() { return List.copyOf(rows); }
    public boolean isEmpty() { return rows.isEmpty(); }
    public boolean isFull() { return rows.size() >= SIZE; }

    public @Nullable Row get(int id) {
        for (Row row : rows) if (row.id == id) return row;
        return null;
    }

    public @Nullable Row builderRow() {
        for (Row row : rows) if (row.builder) return row;
        return null;
    }

    /** Adds a row at the end; null when the queue is full or the numbers are not valid. */
    public @Nullable Row add(ItemStack item, int count, boolean builder) {
        if (item.isEmpty() || count < 0 || count > MAX_COUNT || builder && count == ENDLESS || isFull()) return null;
        do lastId = lastId == Integer.MAX_VALUE ? 1 : lastId + 1; while (get(lastId) != null);
        Row row = new Row(lastId, item, count, 0, builder);
        rows.add(row);
        return row;
    }

    /** Raises an order by {@code more}, so that at most {@code most} are left. */
    public void raise(Row row, int more, int most) {
        if (!row.endless() && more > 0) row.total = Math.min(MAX_COUNT, row.made + Math.min(most, row.left() + more));
    }

    public boolean remove(int id) { return rows.removeIf(row -> row.id == id); }

    /** Moves a player's row up ({@code by} -1) or down (1). */
    public boolean move(int id, int by) {
        Row row = get(id);
        if (row == null || row.builder || by != 1 && by != -1) return false;
        int from = rows.indexOf(row), to = from + by;
        if (to < 0 || to >= rows.size()) return false;
        rows.set(from, rows.get(to));
        rows.set(to, row);
        return true;
    }

    /** Counts a copy of the row; a finished row is gone. */
    public void made(int id) {
        Row row = get(id);
        if (row == null) return;
        row.made = row.endless() && row.made == Integer.MAX_VALUE ? row.made : row.made + 1;
        if (!row.endless() && row.made >= row.total) rows.remove(row);
    }

    public void clear() { rows.clear(); }

    public ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Row row : rows) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("id", row.id);
            tag.put("item", StackNbt.save(row.item, registries));
            tag.putInt("total", row.total);
            tag.putInt("made", row.made);
            if (row.builder) tag.putBoolean("builder", true);
            list.add(tag);
        }
        return list;
    }

    /** Reads saved rows and leaves out those that cannot be read (the item of an absent mod). */
    public void load(ListTag list, HolderLookup.Provider registries) {
        rows.clear();
        lastId = 0;
        Set<Integer> ids = new HashSet<>();
        for (Tag value : list) {
            if (!(value instanceof CompoundTag tag) || isFull()) continue;
            ItemStack item = StackNbt.parseOptional(registries, tag.getCompoundOrEmpty("item"));
            int id = tag.getIntOr("id", 0), total = tag.getIntOr("total", 0), made = tag.getIntOr("made", 0);
            boolean builder = tag.getBooleanOr("builder", false);
            if (item.isEmpty() || id <= 0 || total < 0 || total > MAX_COUNT || made < 0 || total != ENDLESS && made >= total
                || builder && (total == ENDLESS || builderRow() != null) || !ids.add(id)) continue;
            rows.add(new Row(id, item, total, made, builder));
            lastId = Math.max(lastId, id);
        }
    }
}
