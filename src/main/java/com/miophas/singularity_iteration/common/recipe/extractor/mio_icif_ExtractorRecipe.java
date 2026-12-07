package com.miophas.singularity_iteration.common.recipe.extractor;

import com.miophas.singularity_iteration.common.recipe.MachineRecipe;

import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;

@SuppressWarnings("null")
public class mio_icif_ExtractorRecipe implements MachineRecipe<mio_icif_ExtractorRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient ingredient;
    private final ItemStackTemplate result;
    private final int processingTime;
    private final int energyPerTick;

    public mio_icif_ExtractorRecipe(String group, Ingredient ingredient, ItemStack result, int processingTime, int energyPerTick) {
        this(group, ingredient, ItemStackTemplate.fromNonEmptyStack(result), processingTime, energyPerTick);
    }

    mio_icif_ExtractorRecipe(String group, Ingredient ingredient, ItemStackTemplate result, int processingTime, int energyPerTick) {
        this.group = group;
        this.ingredient = ingredient;
        this.result = result;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
    }

    @Override
    public boolean matches(mio_icif_ExtractorRecipeInput input, Level level) {
        return this.ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(mio_icif_ExtractorRecipeInput input) {
        return getResult();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return getResult();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(this.ingredient);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<? extends Recipe<mio_icif_ExtractorRecipeInput>> getSerializer() {
        return mio_icif_ModRecipes.EXTRACTOR_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<mio_icif_ExtractorRecipeInput>> getType() {
        return mio_icif_ModRecipes.EXTRACTOR_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.PISTON);
    }

    @Override
    public int getProcessingTime() {
        return processingTime < 0 ? mio_icif_ExtractorRecipeSerializer.DEFAULT_PROCESSING_TIME : processingTime;
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick < 0 ? mio_icif_ExtractorRecipeSerializer.DEFAULT_ENERGY_PER_TICK : energyPerTick;
    }

    /** 0.1.11.116: the time as written, -1 when the recipe gives none (what the serializer writes). */
    public int getProcessingTimeRaw() { return processingTime; }

    /** 0.1.11.116: the EU/t as written, -1 when the recipe gives none. */
    public int getEnergyPerTickRaw() { return energyPerTick; }

    /** 0.1.11.116 (processing overhaul M9): the time the recipe sets, if any. */
    public java.util.OptionalInt processingTimeOverride() {
        return processingTime > 0 ? java.util.OptionalInt.of(processingTime) : java.util.OptionalInt.empty();
    }

    /** 0.1.11.116 (processing overhaul M9): the EU/t the recipe sets, if any. */
    public java.util.OptionalInt energyPerTickOverride() {
        return energyPerTick > 0 ? java.util.OptionalInt.of(energyPerTick) : java.util.OptionalInt.empty();
    }

    /**
     * 获取输入原料
     */
    public Ingredient getIngredient() {
        return ingredient;
    }

    /**
     * 获取输出结果
     */
    public ItemStack getResult() {
        return new ItemStack(result.item(), result.count(), result.components());
    }

    ItemStackTemplate resultTemplate() {
        return result;
    }
}