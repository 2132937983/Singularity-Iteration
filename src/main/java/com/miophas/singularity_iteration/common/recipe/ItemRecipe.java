// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.recipe;

import com.miophas.singularity_iteration.core.prefab.recipe.AbstractSingleInputRecipe;
import java.util.OptionalInt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.413: one item in, one item out, for every machine of that sort (macerator, compressor, extractor, metal former and
 * the types only add-ons and data packs use). They were 18 copies of one class; what differs between them is in their
 * {@link ItemRecipeKind}, and {@link ItemRecipes} lists them all.
 */
public class ItemRecipe extends AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> {
    /**
     * What a recipe file writes. {@code time} (ticks) and {@code power} (EU/t) are -1 when it leaves them out, {@code count}
     * is the number of items one operation takes, {@code extra} the number of the kind's own field
     * ({@link ItemRecipeKind#withExtra}), 0 for a kind without one.
     */
    public record Written(String group, Ingredient ingredient, ItemStack result, int time, int power, int count, float extra) {}

    private final ItemRecipeKind<?> kind;
    private final int count;
    private final float extra;

    protected ItemRecipe(ItemRecipeKind<?> kind, Written written) {
        super(written.group, written.ingredient, written.result, written.time, written.power);
        this.kind = kind;
        this.count = written.count;
        this.extra = written.extra;
    }

    public final ItemRecipeKind<?> kind() { return kind; }

    public final Written written() { return new Written(group, ingredient, result, processingTime, energyPerTick, count, extra); }

    @Override
    public boolean matches(mio_icif_SingleItemRecipeInput input, Level level) {
        return ingredient.test(input.item()) && input.item().getCount() >= count;
    }

    /** The time (ticks), the kind's default when the recipe gives none. */
    @Override
    public final int getProcessingTime() { return processingTime < 0 ? kind.defaultTime() : processingTime; }

    /** The power (EU/t), the kind's default when the recipe gives none. */
    @Override
    public final int getEnergyPerTick() { return energyPerTick < 0 ? kind.defaultPower() : energyPerTick; }

    /** The time the recipe itself sets, if any: a machine with its own stock time asks here. */
    public final OptionalInt processingTimeOverride() { return processingTime > 0 ? OptionalInt.of(processingTime) : OptionalInt.empty(); }

    /** The EU/t the recipe itself sets, if any. */
    public final OptionalInt energyPerTickOverride() { return energyPerTick > 0 ? OptionalInt.of(energyPerTick) : OptionalInt.empty(); }

    @Override
    public final int getIngredientCount() { return count; }

    /** The kind's own number: the experience of the electric furnace, the chance of the recycler. */
    public final float extra() { return extra; }

    @Override
    public final RecipeSerializer<?> getSerializer() { return kind; }

    @Override
    public final RecipeType<?> getType() { return kind.type(); }

    @Override
    public final ItemStack getToastSymbol() { return new ItemStack(kind.icon()); }
}
