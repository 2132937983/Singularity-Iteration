package com.miophas.singularity_iteration.common.recipe.generic;

import com.miophas.singularity_iteration.core.prefab.recipe.AbstractSingleInputRecipe;

import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * 激光雕刻机配方
 */
public class LaserEngraverRecipe extends AbstractSingleInputRecipe<mio_icif_SingleItemRecipeInput> {

    public LaserEngraverRecipe(String group, Ingredient ingredient, ItemStack result, int processingTime, int energyPerTick, float experience) {
        super(group, ingredient, result, processingTime, energyPerTick);
    }

    @Override
    public boolean matches(mio_icif_SingleItemRecipeInput input, Level level) {
        return this.ingredient.test(input.item());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return LaserEngraverRecipes.LASER_ENGRAVER_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return LaserEngraverRecipes.LASER_ENGRAVER_TYPE.get();
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(Blocks.REDSTONE_LAMP);
    }
}
