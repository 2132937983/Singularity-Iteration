package com.miophas.singularity_iteration.common.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Converts the names supplied by deferred registers to item and block property IDs. */
public final class PortRegistryKeys {
    private PortRegistryKeys() {
    }

    public static ResourceKey<Item> item(Identifier id) {
        return ResourceKey.create(Registries.ITEM, id);
    }

    public static ResourceKey<Block> block(Identifier id) {
        return ResourceKey.create(Registries.BLOCK, id);
    }
}
