// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.util;

import com.miophas.singularity_iteration.common.recipe.MachineRecipe;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

/** Reads fixed recipe previews and ingredient lists from vanilla and modded recipes. */
public final class RecipeResults {
    private RecipeResults() {
    }

    public static ItemStack of(@Nullable Recipe<?> recipe, HolderLookup.@Nullable Provider registries) {
        if (recipe == null) return ItemStack.EMPTY;
        try {
            if (recipe instanceof MachineRecipe<?> machine) {
                ItemStack fixed = machine.getResultItem(registries);
                return fixed == null ? ItemStack.EMPTY : fixed;
            }
            var context = new ContextMap.Builder().withOptionalParameter(SlotDisplayContext.REGISTRIES, registries)
                .create(SlotDisplayContext.CONTEXT);
            return recipe.display().stream()
                .flatMap(display -> display.result().resolveForStacks(context).stream())
                .filter(stack -> !stack.isEmpty())
                .findFirst().orElse(ItemStack.EMPTY);
        } catch (RuntimeException ignored) {
            return ItemStack.EMPTY;
        }
    }

    public static List<Ingredient> ingredients(Recipe<?> recipe) {
        if (recipe instanceof MachineRecipe<?> machine) return machine.getIngredients();
        return recipe.placementInfo().ingredients();
    }

    public static ItemStack remainder(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var template = stack.getItem().getCraftingRemainder(stack);
        return template == null ? ItemStack.EMPTY : template.create();
    }
}
