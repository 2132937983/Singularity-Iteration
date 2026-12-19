// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.canner;

import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipeInput;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.api.item.IFluidCellItem;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * The recipes of the canner: which items its two slots take (static, also for the screen), and the recipe for what is in one
 * machine (an object per machine, which keeps the recipe lists and the last input). A match itself is never kept: recipes of
 * addons may depend on the world.
 */
public final class CannerRecipes {
    private static final Object CAN = new Object(), MIX_MATERIAL = new Object();

    // ------------------------------------------------------------------ what the slots take

    /** Whether the container slot takes {@code stack} in this mode. */
    public static boolean acceptsInput(@Nullable Level level, CannerMode mode, ItemStack stack) {
        if (stack.isEmpty()) return false;
        return switch (mode) {
            // 0.1.11.300: the answer is shared until the recipes change (pipes ask for many items in a row)
            case CANNING -> level == null || RecipeProbe.test(level, CAN, stack, CannerRecipes::isCan);
            case EMPTY_TO_TANK -> mio_icif_cells.isFluidCell(stack) && !mio_icif_cells.isEmptyCell(stack)
                || stack.getItem() instanceof BucketItem || !FluidContainerSlots.peek(stack).isEmpty();
            case FILL_FROM_TANK -> mio_icif_cells.isEmptyCell(stack) || stack.is(Items.BUCKET);
            // as in IC2: only a container that can still take some of the product
            case MIX -> stack.is(Items.BUCKET) || stack.getItem() instanceof IFluidCellItem cell && !cell.isFull(stack);
        };
    }

    /** Whether the material slot takes {@code stack} in this mode, with {@code can} in the container slot. The tank may be empty (IC2). */
    public static boolean acceptsMaterial(@Nullable Level level, CannerMode mode, ItemStack can, ItemStack stack) {
        if (stack.isEmpty()) return false;
        return switch (mode) {
            case CANNING -> level == null || isFood(level, can, stack);
            case EMPTY_TO_TANK, FILL_FROM_TANK -> false;
            case MIX -> stack.getItem() instanceof CFSprayerItem || level == null || RecipeProbe.test(level, MIX_MATERIAL, stack, CannerRecipes::isMixMaterial);
        };
    }

    private static boolean isCan(Level level, ItemStack can) {
        var recipes = level.getRecipeManager();
        for (var r : recipes.getAllRecipesFor(mio_icif_ModRecipes.CANNING.type())) if (r.value().getCanIngredient().test(can)) return true;
        for (var r : recipes.getAllRecipesFor(mio_icif_ModRecipes.DYNAMIC_CANNING.type())) if (r.value().getCanIngredient().test(can)) return true;
        return false;
    }

    private static boolean isFood(Level level, ItemStack can, ItemStack food) {
        var recipes = level.getRecipeManager();
        for (var r : recipes.getAllRecipesFor(mio_icif_ModRecipes.CANNING.type()))
            if (r.value().getFoodIngredient().test(food) && (can.isEmpty() || r.value().getCanIngredient().test(can))) return true;
        for (var r : recipes.getAllRecipesFor(mio_icif_ModRecipes.DYNAMIC_CANNING.type()))   // any edible item, not only the tag
            if (r.value().acceptsFood(food) && (can.isEmpty() || r.value().getCanIngredient().test(can))) return true;
        return false;
    }

    private static boolean isMixMaterial(Level level, ItemStack material) {
        for (var r : level.getRecipeManager().getAllRecipesFor(mio_icif_ModRecipes.MIX.type()))
            if (matches(r.value().getMaterialIngredient(), material)) return true;
        return false;
    }

    private static boolean matches(Ingredient ingredient, ItemStack stack) {
        if (ingredient.test(stack)) return true;
        for (ItemStack any : ingredient.getItems()) if (stack.is(any.getItem())) return true;
        return false;
    }

    // ------------------------------------------------------------------ the recipe for one machine

    private Collection<RecipeHolder<?>> generation = List.of();
    private final Map<RecipeType<?>, List<?>> byType = new IdentityHashMap<>();
    private CanningRecipeInput input = new CanningRecipeInput(ItemStack.EMPTY, ItemStack.EMPTY);

    /** The recipe input of a can and its food; a new one only when the items, their counts or their data changed. */
    CanningRecipeInput input(ItemStack can, ItemStack food) {
        if (!ItemStack.matches(input.inputCan(), can) || !ItemStack.matches(input.material(), food)) input = new CanningRecipeInput(can.copy(), food.copy());
        return input;
    }

    /** The canning recipe for these two items; those that count the food's nutrition come first. */
    @Nullable RecipeHolder<?> canning(Level level, ItemStack can, ItemStack food) {
        if (can.isEmpty() || food.isEmpty()) return null;
        RecipeHolder<?> counted = find(level, mio_icif_ModRecipes.DYNAMIC_CANNING.type(), input(can, food));
        return counted != null ? counted : find(level, mio_icif_ModRecipes.CANNING.type(), input(can, food));
    }

    /** The mixing recipe that has enough of both. */
    @Nullable RecipeHolder<MixRecipe> mixing(Level level, FluidStack fluid, ItemStack material) {
        if (fluid.isEmpty() || material.isEmpty()) return null;
        for (RecipeHolder<MixRecipe> holder : list(level, mio_icif_ModRecipes.MIX.type())) {
            MixRecipe recipe = holder.value();
            FluidStack needed = recipe.getInputFluid();
            if (material.getCount() >= recipe.getMaterialCount() && fluid.getFluid() == needed.getFluid() && fluid.getAmount() >= needed.getAmount()
                && matches(recipe.getMaterialIngredient(), material)) return holder;
        }
        return null;
    }

    private <I extends RecipeInput, R extends Recipe<I>> @Nullable RecipeHolder<R> find(Level level, RecipeType<R> type, I input) {
        for (RecipeHolder<R> holder : list(level, type)) if (holder.value().matches(input, level)) return holder;
        return null;
    }

    /** The recipe manager replaces its collection at each reload, so that tells when the lists are old. */
    @SuppressWarnings("unchecked")
    private <I extends RecipeInput, R extends Recipe<I>> List<RecipeHolder<R>> list(Level level, RecipeType<R> type) {
        var recipes = level.getRecipeManager();
        if (generation != recipes.getRecipes()) {
            byType.clear();
            generation = recipes.getRecipes();
        }
        return (List<RecipeHolder<R>>) (List<?>) byType.computeIfAbsent(type, t -> recipes.getAllRecipesFor(type));
    }
}
