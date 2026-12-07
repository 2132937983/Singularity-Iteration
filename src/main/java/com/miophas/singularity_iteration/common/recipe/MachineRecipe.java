package com.miophas.singularity_iteration.common.recipe;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;

/** Recipe contract shared by machines whose recipes are displayed outside the vanilla recipe book. */
public interface MachineRecipe<T extends RecipeInput> extends Recipe<T> {
    @Override
    default RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    default PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    default boolean isSpecial() {
        return true;
    }

    @Override
    default boolean showNotification() {
        return false;
    }

    @Override
    default String group() {
        return getGroup();
    }

    default String getGroup() {
        return "";
    }

    default boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    default ItemStack assemble(T input, HolderLookup.Provider registries) {
        return assemble(input);
    }

    ItemStack getResultItem(HolderLookup.Provider registries);

    NonNullList<Ingredient> getIngredients();
}
