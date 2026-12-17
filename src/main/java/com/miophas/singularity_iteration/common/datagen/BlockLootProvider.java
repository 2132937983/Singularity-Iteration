package com.miophas.singularity_iteration.common.datagen;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * 0.1.11.381: the loot tables of the blocks that drop themselves. A block gets one when it has an item and no hand-written
 * table in {@code src/main/resources} (ores, crops, leaves, slabs, pipes and others with a drop of their own keep theirs);
 * so a new block needs no file. A door drops from its lower half only, as vanilla's.
 *
 * <p>Machines and cables decide their drop in code (wrench, hull) and do not read their table; they have one all the same,
 * for other mods that look at it.
 */
final class BlockLootProvider extends LootTableProvider {
    BlockLootProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, ExistingFileHelper existing) {
        super(output, Set.of(), List.of(new SubProviderEntry(lookup -> new SelfDrops(lookup, existing), LootContextParamSets.BLOCK)), registries);
    }

    private static final class SelfDrops extends BlockLootSubProvider {
        private final List<Block> blocks;

        SelfDrops(HolderLookup.Provider registries, ExistingFileHelper existing) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
            blocks = BuiltInRegistries.BLOCK.stream().filter(block -> {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
                return id.getNamespace().equals(Singularity_Iteration.MOD_ID) && block.asItem() != Items.AIR
                    && block.getLootTable().location().equals(id.withPrefix("blocks/"))   // not noLootTable() or another block's
                    && !existing.exists(id.withPrefix("blocks/"), PackType.SERVER_DATA, ".json", "loot_table");
            }).toList();
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return blocks;
        }

        @Override
        protected void generate() {
            for (Block block : blocks) add(block, block instanceof DoorBlock ? createDoorTable(block) : createSingleItemTable(block));
        }
    }
}
