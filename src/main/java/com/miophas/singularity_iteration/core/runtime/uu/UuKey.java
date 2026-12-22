// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.uu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a UU price is for: one form of an item (the item and its components, not the count), or something that is not an item,
 * by its name (a fluid). A named key never matches the key of an item.
 */
public final class UuKey {
    private final String id;
    private final ItemStack item;
    private final int hash;

    private UuKey(String id, ItemStack item, int hash) {
        this.id = id;
        this.item = item;
        this.hash = hash;
    }

    /** The key of this form of the item. */
    public static UuKey of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) throw new IllegalArgumentException("item stack");
        ItemStack one = stack.copyWithCount(1);
        return new UuKey(BuiltInRegistries.ITEM.getKey(one.getItem()).toString(), one, ItemStack.hashItemAndComponents(one));
    }

    /** The key of the item without any components of its own: what recipes and price lists name. */
    public static UuKey of(Item item) { return of(new ItemStack(item)); }

    /** The key of something that is not an item. */
    public static UuKey named(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name");
        return new UuKey(name, ItemStack.EMPTY, name.hashCode());
    }

    /** The id of the item, or the name. */
    public String id() { return id; }

    /** A copy of the stack; empty for a named key. */
    public ItemStack stack() { return item.copy(); }

    /** The item; air for a named key. */
    public Item item() { return item.getItem(); }

    /** Whether this is the item without any components of its own. */
    public boolean plain() { return !item.isEmpty() && item.isComponentsPatchEmpty(); }

    @Override public int hashCode() { return hash; }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof UuKey key && hash == key.hash && id.equals(key.id) && ItemStack.isSameItemSameComponents(item, key.item);
    }

    @Override public String toString() { return id; }
}
