package com.miophas.singularity_iteration.common.recipe.canner.mix;

import com.miophas.singularity_iteration.common.recipe.MachineRecipe;

import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class MixRecipe implements MachineRecipe<MixRecipeInput>, IRecipeProcessingInfo {

    private final String group;
    private final @Nullable FluidStackTemplate inputFluid;           // 输入流体
    private final Ingredient materialIngredient;   // 材料物品
    private final int materialCount;               // 材料数量
    private final @Nullable FluidStackTemplate resultFluid;          // 结果流体
    private final @Nullable ItemStackTemplate resultCell;            // Result cell, output when an empty cell is present
    private final int processingTime;
    private final int energyPerTick;

    public MixRecipe(String group, FluidStack inputFluid, Ingredient materialIngredient, int materialCount,
                     FluidStack resultFluid, ItemStack resultCell, int processingTime, int energyPerTick) {
        this(group, templateOf(inputFluid), materialIngredient, materialCount, templateOf(resultFluid),
            resultCell.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(resultCell), processingTime, energyPerTick);
    }

    MixRecipe(String group, @Nullable FluidStackTemplate inputFluid, Ingredient materialIngredient, int materialCount,
              @Nullable FluidStackTemplate resultFluid, @Nullable ItemStackTemplate resultCell,
              int processingTime, int energyPerTick) {
        this.group = group;
        this.inputFluid = inputFluid;
        this.materialIngredient = materialIngredient;
        this.materialCount = materialCount;
        this.resultFluid = resultFluid;
        this.resultCell = resultCell;
        this.processingTime = processingTime;
        this.energyPerTick = energyPerTick;
    }

    @Override
    public boolean matches(MixRecipeInput input, Level level) {
        // Check that the material matches.
    if (!this.materialIngredient.test(input.material())) {
            return false;
        }

        // 检查材料数据
    if (input.material().getCount() < this.materialCount) {
            return false;
        }

        // Check that the input fluid matches.
    FluidStack tankFluid = input.inputFluid();
        if (tankFluid.isEmpty()) {
            return false;
        }

        return inputFluid != null && tankFluid.getFluid() == inputFluid.fluid().value()
            && tankFluid.getAmount() >= inputFluid.amount();
    }

    @Override
    public ItemStack assemble(MixRecipeInput input) {
        // 混合模式主要输出流体，这里返回空物品栈
    return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return getResultCell();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(this.materialIngredient);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<? extends Recipe<MixRecipeInput>> getSerializer() {
        return MixRecipes.MIX_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MixRecipeInput>> getType() {
        return MixRecipes.MIX_TYPE.get();
    }

    public ItemStack getToastSymbol() {
        return new ItemStack(net.minecraft.world.level.block.Blocks.CAULDRON);
    }

    // Getters
    public FluidStack getInputFluid() {
        return inputFluid == null ? FluidStack.EMPTY : inputFluid.create();
    }

    public Ingredient getMaterialIngredient() {
        return materialIngredient;
    }

    public int getMaterialCount() {
        return materialCount;
    }

    public FluidStack getResultFluid() {
        return resultFluid == null ? FluidStack.EMPTY : resultFluid.create();
    }

    public ItemStack getResultCell() {
        return resultCell == null ? ItemStack.EMPTY : resultCell.create();
    }

    public ItemStack getDynamicResultCell() {
        if (resultFluid != null) {
            return mio_icif_cells.createDynamicFilledCell(resultFluid.fluid().value(), resultFluid.amount());
        }
        return getResultCell();
    }

    @Nullable FluidStackTemplate inputFluidTemplate() { return inputFluid; }

    @Nullable FluidStackTemplate resultFluidTemplate() { return resultFluid; }

    @Nullable ItemStackTemplate resultCellTemplate() { return resultCell; }

    private static @Nullable FluidStackTemplate templateOf(FluidStack stack) {
        return stack.isEmpty() ? null : FluidStackTemplate.fromNonEmptyStack(stack);
    }

    @Override
    public int getProcessingTime() {
        return processingTime;
    }

    @Override
    public int getEnergyPerTick() {
        return energyPerTick;
    }

    @Override
    public int getIngredientCount() {
        return materialCount;
    }
}