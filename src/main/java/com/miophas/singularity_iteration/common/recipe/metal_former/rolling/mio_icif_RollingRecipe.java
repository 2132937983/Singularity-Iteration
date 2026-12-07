package com.miophas.singularity_iteration.common.recipe.metal_former.rolling;

import com.miophas.singularity_iteration.common.recipe.MachineRecipe;

import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

@SuppressWarnings("null")
public class mio_icif_RollingRecipe implements MachineRecipe<mio_icif_RollingRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient ingredient;
    private final ItemStackTemplate result;
    private final int processingTime;
    private final int energyPerTick;
    private final int ingredientCount;

    public mio_icif_RollingRecipe(String group, Ingredient ingredient, ItemStack result, int processingTime, int energyPerTick, int ingredientCount) {
        this(group, ingredient, ItemStackTemplate.fromNonEmptyStack(result), processingTime, energyPerTick, ingredientCount);
    }

    mio_icif_RollingRecipe(String group, Ingredient ingredient, ItemStackTemplate result, int processingTime, int energyPerTick, int ingredientCount) {
        this.group = group;
        this.ingredient = ingredient;
        this.result = result;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
        this.ingredientCount = ingredientCount;
    }

    @Override
    public boolean matches(mio_icif_RollingRecipeInput input, Level level) {
        return this.ingredient.test(input.item()) && input.item().getCount() >= this.ingredientCount;
    }

    @Override
    public ItemStack assemble(mio_icif_RollingRecipeInput input) {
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
    public RecipeSerializer<? extends Recipe<mio_icif_RollingRecipeInput>> getSerializer() {
        return mio_icif_RollingRecipes.ROLLING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<mio_icif_RollingRecipeInput>> getType() {
        return mio_icif_RollingRecipes.ROLLING_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.IRON_BLOCK);
    }

    public int getProcessingTime() {
        return processingTime;
    }

    public int getEnergyPerTick() {
        return energyPerTick;
    }

    public Ingredient getIngredient() {
        return ingredient;
    }

    public ItemStack getResult() {
        return new ItemStack(result.item(), result.count(), result.components());
    }

    ItemStackTemplate resultTemplate() {
        return result;
    }

    public int getIngredientCount() {
        return ingredientCount;
    }
}