package com.miophas.singularity_iteration.core.prefab.recipe;

import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import org.jspecify.annotations.Nullable;


/**
 * Base class for generic recipes with one input and one output.
 * Machines such as the electric furnace, the recycler and the fermenter use it.
 */
@SuppressWarnings("null")
public abstract class AbstractSingleInputRecipe<T extends net.minecraft.world.item.crafting.RecipeInput> implements Recipe<T>, IRecipeProcessingInfo {

    protected final String group;
    protected final Ingredient ingredient;
    private final @Nullable ItemStackTemplate result;
    protected final int processingTime;
    protected final int energyPerTick;

    public AbstractSingleInputRecipe(String group, Ingredient ingredient, ItemStack result, int processingTime, int energyPerTick) {
        this(group, ingredient, result.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(result), processingTime, energyPerTick);
    }

    protected AbstractSingleInputRecipe(String group, Ingredient ingredient, @Nullable ItemStackTemplate result, int processingTime, int energyPerTick) {
        this.group = group;
        this.ingredient = ingredient;
        this.result = result;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
    }

    @Override
    public ItemStack assemble(T input) {
        return getResult();
    }

    public ItemStack assemble(T input, HolderLookup.Provider registries) {
        return assemble(input);
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return group;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredient);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.FURNACE_MISC;
    }

    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return getResult();
    }

    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(this.ingredient);
        return list;
    }

    public String getGroup() {
        return this.group;
    }

    public Ingredient getIngredient() {
        return ingredient;
    }

    public ItemStack getResult() {
        return result == null ? ItemStack.EMPTY : result.create();
    }

    public ItemStackTemplate getResultTemplate() {
        return java.util.Objects.requireNonNull(result, "A serialized recipe must have a result");
    }

    public int getProcessingTime() {
        return processingTime;
    }

    public int getEnergyPerTick() {
        return energyPerTick;
    }
}
