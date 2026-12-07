package com.miophas.singularity_iteration.common.recipe.canner.canning;

import com.miophas.singularity_iteration.common.recipe.MachineRecipe;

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
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class CanningRecipe implements MachineRecipe<CanningRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient canIngredient;      // Empty tin can
    private final Ingredient foodIngredient;     // 食物
    private final @Nullable ItemStackTemplate result;              // 结果：装满的锡罐
    private final int processingTime;
    private final int energyPerTick;

    public CanningRecipe(String group, Ingredient canIngredient, Ingredient foodIngredient, 
                         ItemStack result, int processingTime, int energyPerTick) {
        this(group, canIngredient, foodIngredient, result.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(result),
            processingTime, energyPerTick);
    }

    CanningRecipe(String group, Ingredient canIngredient, Ingredient foodIngredient, @Nullable ItemStackTemplate result,
                  int processingTime, int energyPerTick) {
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
    public ItemStack assemble(CanningRecipeInput input) {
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
        list.add(this.canIngredient);
        list.add(this.foodIngredient);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<? extends Recipe<CanningRecipeInput>> getSerializer() {
        return CanningRecipes.CANNING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<CanningRecipeInput>> getType() {
        return CanningRecipes.CANNING_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.CAULDRON);
    }

    // Getters
    public Ingredient getCanIngredient() {
        return canIngredient;
    }

    public Ingredient getFoodIngredient() {
        return foodIngredient;
    }

    public ItemStack getResult() {
        return result == null ? ItemStack.EMPTY : result.create();
    }

    @Nullable ItemStackTemplate resultTemplate() { return result; }

    @Override
    public int getProcessingTime() {
        return processingTime;
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick;
    }
}