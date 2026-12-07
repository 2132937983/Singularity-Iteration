// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.exchange.ItemMatch;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import java.util.Map;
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
 * 0.1.10.36: the Scanner's estimate of an item that no recipe prices, in buckets of UU-matter. Set on the high side on
 * purpose: an estimate too low would let the Replicator copy an item for less than it is worth.
 * 0.1.11.258: the formulas (2 and 3) are too low for what many recipes make, so they are for other mods' items only, and
 * off by default ({@code ScannerPricing.estimateOtherMods} in the config). A written base material or one with a priced
 * item of the same material still has a price.
 * <ol>
 *   <li>the same material: the lowest published price of an item sharing a {@code c:} material tag ({@link ItemMatch#FAMILIES});</li>
 *   <li>a block found in the world: the price of the tool tier it needs (none / stone / iron / diamond / netherite) times
 *       its hardness / 3 (clamped), an ore times {@code ore_factor};</li>
 *   <li>another item, and a block that recipes make: {@code item_base} times its rarity, its stack size and, for a tool or
 *       armor, its durability.</li>
 * </ol>
 * 0.1.11.218: the block formula is calibrated on stone, ores and logs. Until 0.1.11.217 it also priced machines whose
 * recipes the Scanner could not follow, so 79 SI machine and storage blocks (EESU, TESU Energy Cell, generators) cost less
 * than 1 mB, less than an iron ingot (0.75 mB). A block that any recipe makes now takes the item formula.
 */
public final class ScannerEstimates {
    private ScannerEstimates() {}

    /** @param crafted whether any recipe makes the item (a machine block), so it is no block found in the world */
    public static @Nullable Double estimate(Item item, ScannerPolicy policy, Map<IndependentUuValueIndex.Key, Double> published, boolean crafted) {
        if (policy.excluded(item)) return null;
        Double material = policy.materials().get(item);
        if (material != null) return material;
        Double peer = materialPeer(item, published);
        if (peer != null) return peer;
        if (!formulas(item)) return null;
        if (item instanceof BlockItem block && !crafted)
            return blockEstimate(block.getBlock().defaultBlockState(), block.getBlock().defaultDestroyTime(), policy);
        return itemEstimate(item, policy);
    }

    /**
     * The seed of an item that recipes make but that no recipe could price (a cycle with no outside source, as amethyst shard
     * and block): the higher of its estimate and the item formula, since a raw-block estimate would make a crafted block too cheap.
     */
    public static @Nullable Double conservative(Item item, ScannerPolicy policy, Map<IndependentUuValueIndex.Key, Double> published, boolean crafted) {
        Double estimate = estimate(item, policy, published, crafted);
        if (estimate == null || !formulas(item)) return estimate;
        return Math.max(estimate, itemEstimate(item, policy));
    }

    /** Whether the formulas may price the item: another mod's, when the config allows it. */
    static boolean formulas(Item item) {
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return !namespace.equals("minecraft") && !namespace.equals(Singularity_Iteration.MOD_ID) && allowed();
    }

    /** The config: whether other mods' items without a price from recipes are estimated. */
    static boolean allowed() { return Singularity_Iteration_Config.SCANNER_ESTIMATE_OTHER_MODS.get(); }

    /** {@code item_base} times rarity, stack size, durability and fire resistance. */
    static double itemEstimate(Item item, ScannerPolicy policy) {
        ItemStack stack = item.getDefaultInstance();
        double value = policy.itemBase() * policy.rarity()[Math.min(policy.rarity().length - 1, stack.getRarity().ordinal())];
        int max = stack.getMaxStackSize();
        value *= max >= 64 ? policy.stack64() : max >= 16 ? policy.stack16() : policy.stack1();
        Integer durability = stack.get(DataComponents.MAX_DAMAGE);
        if (durability != null && durability > 0) value *= 1 + durability / 500.0;
        if (stack.has(DataComponents.DAMAGE_RESISTANT)) value *= 2;
        return value;
    }

    /** The lowest published price of another item in one of this item's material tags, or null. */
    static @Nullable Double materialPeer(Item item, Map<IndependentUuValueIndex.Key, Double> published) {
        Double best = null;
        for (var tag : ItemMatch.materialTags(item)) {
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                if (holder.value() == item) continue;
                Double price = published.get(IndependentUuValueIndex.keyOf(holder.value().getDefaultInstance()));
                if (price != null && price > 0 && (best == null || price < best)) best = price;
            }
        }
        return best;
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
