package com.miophas.singularity_iteration.common.recipe.washer;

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
public class mio_icif_WasherRecipe implements MachineRecipe<mio_icif_WasherRecipeInput>, IRecipeProcessingInfo {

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
    private final int waterAmount;

    public mio_icif_WasherRecipe(String group, Ingredient ingredient,
            ItemStack primaryResult, int primaryCount,
            ItemStack secondaryResult, int secondaryCount,
            ItemStack tertiaryResult, int tertiaryCount,
            int processingTime, int energyPerTick, int waterAmount) {
        this(group, ingredient,
                ItemStackTemplate.fromNonEmptyStack(primaryResult), primaryCount,
                optionalOutput(secondaryResult), secondaryCount,
                optionalOutput(tertiaryResult), tertiaryCount,
                processingTime, energyPerTick, waterAmount);
    }

    mio_icif_WasherRecipe(String group, Ingredient ingredient,
            ItemStackTemplate primaryResult, int primaryCount,
            Optional<ItemStackTemplate> secondaryResult, int secondaryCount,
            Optional<ItemStackTemplate> tertiaryResult, int tertiaryCount,
            int processingTime, int energyPerTick, int waterAmount) {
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
        this.waterAmount = waterAmount;
    }

    private static Optional<ItemStackTemplate> optionalOutput(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.of(ItemStackTemplate.fromNonEmptyStack(stack));
    }

    private static ItemStack materialize(ItemStackTemplate template, int count) {
        return new ItemStack(template.item(), count, template.components());
    }

    @Override
    public boolean matches(mio_icif_WasherRecipeInput input, Level level) {
        return this.ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(mio_icif_WasherRecipeInput input) {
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
    public RecipeSerializer<? extends Recipe<mio_icif_WasherRecipeInput>> getSerializer() {
        return mio_icif_WasherRecipes.WASHER_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<mio_icif_WasherRecipeInput>> getType() {
        return mio_icif_WasherRecipes.WASHER_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.WATER);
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
        return processingTime < 0 ? mio_icif_WasherRecipeSerializer.DEFAULT_PROCESSING_TIME : processingTime;
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick < 0 ? mio_icif_WasherRecipeSerializer.DEFAULT_ENERGY_PER_TICK : energyPerTick;
    }

    /** 0.1.11.117: the time as written, -1 when the recipe gives none (what the serializer writes). */
    public int getProcessingTimeRaw() { return processingTime; }

    /** 0.1.11.117: the EU/t as written, -1 when the recipe gives none. */
    public int getEnergyPerTickRaw() { return energyPerTick; }

    /** 0.1.11.117: the time the recipe sets, if any. */
    public java.util.OptionalInt processingTimeOverride() {
        return processingTime > 0 ? java.util.OptionalInt.of(processingTime) : java.util.OptionalInt.empty();
    }

    /** 0.1.11.117: the EU/t the recipe sets, if any. */
    public java.util.OptionalInt energyPerTickOverride() {
        return energyPerTick > 0 ? java.util.OptionalInt.of(energyPerTick) : java.util.OptionalInt.empty();
    }

    /**
     * Returns the water that the recipe consumes, in mB.
 */
    public int getWaterAmount() {
        return waterAmount;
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
     * Returns the secondary output (output slot 2).
     */
    public ItemStack getSecondaryResult() {
        return secondaryResult.map(template -> materialize(template, template.count())).orElse(ItemStack.EMPTY);
    }

    Optional<ItemStackTemplate> secondaryResultTemplate() {
        return secondaryResult;
    }

    /**
     * Returns the item count of the secondary output.
     */
    public int getSecondaryCount() {
        return secondaryCount;
    }

    /**
     * Returns the tertiary output (output slot 3).
     */
    public ItemStack getTertiaryResult() {
        return tertiaryResult.map(template -> materialize(template, template.count())).orElse(ItemStack.EMPTY);
    }

    Optional<ItemStackTemplate> tertiaryResultTemplate() {
        return tertiaryResult;
    }

    /**
     * Returns the item count of the tertiary output.
     */
    public int getTertiaryCount() {
        return tertiaryCount;
    }
}