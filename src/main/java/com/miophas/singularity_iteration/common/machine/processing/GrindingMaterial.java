// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.processing.SiMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 0.1.11.448: what a mill grinds, as far as one hears it. The order is that of the sounds in {@code acoustics/machines.json}. */
public enum GrindingMaterial {
    STONE, COAL("ores/coal", "storage_blocks/coal"), IRON("ores/iron", "raw_materials/iron"), COPPER("ores/copper", "raw_materials/copper"),
    CRYSTAL("ores/quartz", "gems/quartz", "glass_blocks", "storage_blocks/quartz"), DENSE("ores/diamond", "obsidians"),
    /** 0.1.11.452: nobody recorded these two; they are worked out while they play. */
    METAL("ingots", "plates", "nuggets"), SOFT("bones", "crops", "seeds", "foods", "rods/blaze", "leathers");

    /** Bond work index (kWh/t) from which on a material sounds dense whatever it is. */
    private static final double DENSE_WORK = 16;

    private final TagKey<Item>[] tags;

    @SuppressWarnings("unchecked")
    GrindingMaterial(String... paths) {
        tags = new TagKey[paths.length];
        for (int i = 0; i < paths.length; i++) tags[i] = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", paths[i]));
    }

    public static GrindingMaterial of(ItemStack input) {
        if (input.isEmpty()) return STONE;
        for (GrindingMaterial material : values())
            for (TagKey<Item> tag : material.tags) if (input.is(tag)) return material;
        return SiMaterials.workIndexOrDefault(input) >= DENSE_WORK ? DENSE : STONE;
    }
}
