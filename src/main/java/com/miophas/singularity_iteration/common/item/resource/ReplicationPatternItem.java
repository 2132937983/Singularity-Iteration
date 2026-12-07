// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.resource;

import com.miophas.singularity_iteration.common.util.StackNbt;

import com.miophas.singularity_iteration.common.processing.ReplicationQueue;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.263: names one pattern of a Replicator to AE2: "this many mB of UU-matter make this many of an item". AE2 saves a
 * running crafting job by such items and reads them after a restart. Players never get one: it is in no list and no recipe.
 */
public final class ReplicationPatternItem extends Item {
    /** @param mb the whole mB of UU-matter for {@code count} items */
    public record Pattern(ItemStack item, int count, long mb) {}

    public ReplicationPatternItem(Properties properties) { super(properties); }

    public ItemStack encode(Pattern pattern, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("item", StackNbt.save(pattern.item.copyWithCount(1), registries));
        tag.putInt("count", pattern.count);
        tag.putLong("mb", pattern.mb);
        ItemStack stack = new ItemStack(this);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    /** Null for another item, and for one that cannot be read (the item of an absent mod). */
    public static @Nullable Pattern decode(ItemStack stack, HolderLookup.Provider registries) {
        CustomData data = stack.getItem() instanceof ReplicationPatternItem ? stack.get(DataComponents.CUSTOM_DATA) : null;
        if (data == null) return null;
        CompoundTag tag = data.copyTag();
        ItemStack item = StackNbt.parseOptional(registries, tag.getCompoundOrEmpty("item"));
        int count = tag.getIntOr("count", 0);
        long mb = tag.getLongOr("mb", 0L);
        return item.isEmpty() || count < 1 || count > ReplicationQueue.MAX_BATCH || mb < 1 ? null : new Pattern(item.copyWithCount(1), count, mb);
    }
}
