package com.miophas.singularity_iteration.common.recipe.canner.canning;

import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;
import net.minecraft.world.level.block.Blocks;

@SuppressWarnings("null")
public class CanningRecipe implements Recipe<CanningRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient canIngredient;      // Empty tin can
private final Ingredient foodIngredient;     // 食物
    private final ItemStack result;              // 结果：装满的锡罐
    private final int processingTime;
    private final int energyPerTick;

    public CanningRecipe(String group, Ingredient canIngredient, Ingredient foodIngredient, 
                         ItemStack result, int processingTime, int energyPerTick) {
        this.group = group;
        this.canIngredient = canIngredient;
        this.foodIngredient = foodIngredient;
        this.result = result;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
    }

    @Override
    public boolean matches(CanningRecipeInput input, Level level) {
        return this.canIngredient.test(input.inputCan()) && this.foodIngredient.test(input.material());
    }

    @Override
    public ItemStack assemble(CanningRecipeInput input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(this.canIngredient);
        list.add(this.foodIngredient);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return mio_icif_ModRecipes.CANNING.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return mio_icif_ModRecipes.CANNING.type();
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(Blocks.CAULDRON);
    }

    // Getters
    public Ingredient getCanIngredient() {
        return canIngredient;
    }

    public Ingredient getFoodIngredient() {
        return foodIngredient;
    }

    public ItemStack getResult() {
        return result;
    }

    @Override
    public int getProcessingTime() {
        return processingTime;
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick;
    }
}