package com.miophas.singularity_iteration.common.recipe.centrifuge;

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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@SuppressWarnings("null")
public class mio_icif_CentrifugeRecipe implements MachineRecipe<mio_icif_CentrifugeRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final Ingredient ingredient;
    // Primary output (output slot 1).
    private final ItemStackTemplate primaryResult;
    private final int primaryCount;
    // Secondary output (output slot 2).
    private final Optional<ItemStackTemplate> secondaryResult;
    private final int secondaryCount;
    // Tertiary output (output slot 3).
    private final Optional<ItemStackTemplate> tertiaryResult;
    private final int tertiaryCount;
    
    private final int processingTime;
    private final int energyPerTick;
    private final int minHeatRequired;

    public mio_icif_CentrifugeRecipe(String group, Ingredient ingredient,
            ItemStack primaryResult, int primaryCount,
            ItemStack secondaryResult, int secondaryCount,
            ItemStack tertiaryResult, int tertiaryCount,
            int processingTime, int energyPerTick, int minHeatRequired) {
        this(group, ingredient,
                ItemStackTemplate.fromNonEmptyStack(primaryResult), primaryCount,
                optionalOutput(secondaryResult), secondaryCount,
                optionalOutput(tertiaryResult), tertiaryCount,
                processingTime, energyPerTick, minHeatRequired);
    }

    mio_icif_CentrifugeRecipe(String group, Ingredient ingredient,
            ItemStackTemplate primaryResult, int primaryCount,
            Optional<ItemStackTemplate> secondaryResult, int secondaryCount,
            Optional<ItemStackTemplate> tertiaryResult, int tertiaryCount,
            int processingTime, int energyPerTick, int minHeatRequired) {
        this.group = group;
        this.ingredient = ingredient;
        this.primaryResult = primaryResult;
        this.primaryCount = primaryCount;
        this.secondaryResult = secondaryResult;
        this.secondaryCount = secondaryCount;
        this.tertiaryResult = tertiaryResult;
        this.tertiaryCount = tertiaryCount;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
        this.minHeatRequired = minHeatRequired;
    }

    private static Optional<ItemStackTemplate> optionalOutput(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.of(ItemStackTemplate.fromNonEmptyStack(stack));
    }

    private static ItemStack materialize(ItemStackTemplate template, int count) {
        return new ItemStack(template.item(), count, template.components());
    }

    @Override
    public boolean matches(mio_icif_CentrifugeRecipeInput input, Level level) {
        return this.ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(mio_icif_CentrifugeRecipeInput input) {
        // 返回主输出作为默认结果
        return materialize(primaryResult, primaryCount);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return materialize(primaryResult, primaryCount);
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
    public RecipeSerializer<? extends Recipe<mio_icif_CentrifugeRecipeInput>> getSerializer() {
        return mio_icif_CentrifugeRecipes.CENTRIFUGE_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<mio_icif_CentrifugeRecipeInput>> getType() {
        return mio_icif_CentrifugeRecipes.CENTRIFUGE_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.FURNACE);
    }

    /**
     * 获取所有输出结果
 * @return 包含3个输出的列表
     */
    public List<ItemStack> getAllResults() {
        List<ItemStack> results = new ArrayList<>();
        if (primaryCount > 0) {
            results.add(materialize(primaryResult, primaryCount));
        }
        if (secondaryCount > 0) {
            secondaryResult.ifPresent(template -> results.add(materialize(template, secondaryCount)));
        }
        if (tertiaryCount > 0) {
            tertiaryResult.ifPresent(template -> results.add(materialize(template, tertiaryCount)));
        }
        return results;
    }

    @Override
    public int getProcessingTime() {
        return processingTime;
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick;
    }

    /**
     * Gets the minimum heat that the recipe needs, in HU.
     */
    public int getMinHeatRequired() {
        return minHeatRequired;
    }

    /**
     * 获取输入原料
     */
    public Ingredient getIngredient() {
        return ingredient;
    }

    /**
     * 获取主输出结果
 */
    public ItemStack getPrimaryResult() {
        return materialize(primaryResult, primaryResult.count());
    }

    ItemStackTemplate primaryResultTemplate() {
        return primaryResult;
    }

    /**
     * 获取主输出数据
 */
    public int getPrimaryCount() {
        return primaryCount;
    }

    /**
     * Gets the secondary output item.
     */
    public ItemStack getSecondaryResult() {
        return secondaryResult.map(template -> materialize(template, template.count())).orElse(ItemStack.EMPTY);
    }

    Optional<ItemStackTemplate> secondaryResultTemplate() {
        return secondaryResult;
    }

    /**
     * Gets the secondary output count.
     */
    public int getSecondaryCount() {
        return secondaryCount;
    }

    /**
     * Gets the tertiary output item.
     */
    public ItemStack getTertiaryResult() {
        return tertiaryResult.map(template -> materialize(template, template.count())).orElse(ItemStack.EMPTY);
    }

    Optional<ItemStackTemplate> tertiaryResultTemplate() {
        return tertiaryResult;
    }

    /**
     * Gets the tertiary output count.
     */
    public int getTertiaryCount() {
        return tertiaryCount;
    }
}