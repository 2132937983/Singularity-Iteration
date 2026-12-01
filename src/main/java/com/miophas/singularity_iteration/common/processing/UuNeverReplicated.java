// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * 0.1.11.258: what never gets a UU price from recipes or from the Scanner: the items of the tag
 * {@code #mio_icif:never_replicated} (money, creative and debug items) and everything that holds a fluid, of any mod. The
 * price of a container knew nothing of what is in it: a cell of 1000 mB UU-matter cost 100 mB, so copying it made UU-matter
 * from nothing. Only a price that a data pack writes down for the item itself ({@code uu_replication}) is stronger.
 */
public final class UuNeverReplicated {
    public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("mio_icif", "never_replicated"));

    private UuNeverReplicated() {}

    public static boolean test(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(TAG) || holdsFluid(stack));
    }

    public static boolean holdsFluid(ItemStack stack) {
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) return true;
        try {
            IFluidHandlerItem tanks = stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
            for (int i = 0; tanks != null && i < tanks.getTanks(); i++) if (!tanks.getFluidInTank(i).isEmpty()) return true;
            return false;
        } catch (RuntimeException e) {
            return true;   // a container that cannot be looked into
        }
    }
}
