// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.10.36: an estimate for another mod's item that has no other price, in buckets of UU-matter. It knows only how hard, rare or
 * stackable the item is, which is often far too low, so it is off by default ({@code ScannerPricing.estimateOtherMods}).
 * <ul>
 *   <li>A block found in the world: the price of the tool tier it needs (none / stone / iron / diamond / netherite) times its
 *       hardness / 3 (clamped), an ore times {@code ore_factor}.</li>
 *   <li>Another item, and a block that a recipe makes: {@code item_base} times its rarity, its stack size and, for a tool or armor,
 *       its durability.</li>
 * </ul>
 */
public final class ScannerEstimates {
    private ScannerEstimates() {}

    /** The config: whether other mods' items without a price are estimated. */
    public static boolean allowed() { return Singularity_Iteration_Config.SCANNER_ESTIMATE_OTHER_MODS.get(); }

    /**
     * The estimate, or null for an item of this mod or the base game and for an unbreakable block.
     *
     * @param made whether any recipe makes the item, so that it is no block found in the world
     */
    public static @Nullable Double formula(Item item, ScannerPolicy policy, boolean made) {
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        if (namespace.equals("minecraft") || namespace.equals(Singularity_Iteration.MOD_ID)) return null;
        return item instanceof BlockItem block && !made ? blockEstimate(block.getBlock().defaultBlockState(), block.getBlock().defaultDestroyTime(), policy)
            : (Double) itemEstimate(item, policy);
    }

    /** {@code item_base} times rarity, stack size, durability and fire resistance. */
    static double itemEstimate(Item item, ScannerPolicy policy) {
        ItemStack stack = item.getDefaultInstance();
        double value = policy.itemBase() * policy.rarity()[Math.min(policy.rarity().length - 1, stack.getRarity().ordinal())];
        int max = stack.getMaxStackSize();
        value *= max >= 64 ? policy.stack64() : max >= 16 ? policy.stack16() : policy.stack1();
        Integer durability = stack.get(DataComponents.MAX_DAMAGE);
        if (durability != null && durability > 0) value *= 1 + durability / 500.0;
        if (stack.has(DataComponents.FIRE_RESISTANT)) value *= 2;
        return value;
    }

    /** A block by the tool tier it needs and its hardness; null for an unbreakable block. */
    static @Nullable Double blockEstimate(BlockState state, float hardness, ScannerPolicy policy) {
        if (hardness < 0) return null;
        int tier = state.is(Tags.Blocks.NEEDS_NETHERITE_TOOL) ? 4 : state.is(BlockTags.NEEDS_DIAMOND_TOOL) ? 3
            : state.is(BlockTags.NEEDS_IRON_TOOL) ? 2 : state.is(BlockTags.NEEDS_STONE_TOOL) ? 1 : 0;
        double value = policy.blockTiers()[tier] * Math.clamp(hardness / 3.0, policy.hardnessMin(), policy.hardnessMax());
        if (state.is(Tags.Blocks.ORES)) value *= policy.oreFactor();
        return value;
    }
}
