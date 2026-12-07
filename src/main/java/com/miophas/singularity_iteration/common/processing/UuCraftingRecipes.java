// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.util.RecipeResults;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.recipe.ElectricIngredient;
import com.miophas.singularity_iteration.common.recipe.FluidCellIngredient;
import com.miophas.singularity_iteration.common.recipe.LatheStateIngredient;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingShapelessRecipe;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.jetbrains.annotations.Nullable;

/** Fixed-output vanilla crafting only; unsupported dynamic/third-party recipes stay unquoted. */
public final class UuCraftingRecipes {
    public record Catalog(List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>> rules, int unsupported) { }
    // R93 public output: iron/diamond blocks, gold nuggets and table each add one raw unit per craft.
    public static final double CRAFT_OVERHEAD_BUCKETS = 1.0 / 100000.0;
    /** The most choices one ingredient slot may offer the solver. */
    private static final int MAX_CHOICES = 256;
    private UuCraftingRecipes() { }

    /** The recipes of the published generation: plain shaped and shapeless recipes with plain ingredients. */
    public static Catalog read(RecipeManager manager, HolderLookup.Provider registries) {
        return read(manager, registries, false);
    }

    /**
     * 0.1.11.218: the recipes the Scanner prices from: those of {@link #read}, plus SI's charge-carrying recipes (shaped and
     * shapeless; they consume their ingredients as the plain ones do and only pass the charge on) and SI's electric
     * ingredient ({@code siteration:electric}: the item whatever its charge), keyed as the item's plain stack, the form the
     * catalogs and the recipe results use (its empty stack would be a key nothing makes, which the solver would seed with an
     * estimate), and array ingredients (NeoForge reads {@code [a, b]} as a compound ingredient) made of those. Until 0.1.11.217
     * these 186 SI recipes were skipped; the array one is the Raw Carbon Fibre (coal or charcoal dust), so no carbon plate,
     * advanced machine casing, MFSU or EESU could be priced, and the Scanner priced an EESU or a TESU Energy Cell with the
     * formula for a natural block (0.33 mB, less than an iron ingot). The published generation keeps reading {@link #read}.
     */
    public static Catalog readForScanner(RecipeManager manager, HolderLookup.Provider registries) {
        return read(manager, registries, true);
    }

    private static Catalog read(RecipeManager manager, HolderLookup.Provider registries, boolean scanner) {
        var recipes = manager.recipeMap().byType(RecipeType.CRAFTING).stream()
                .sorted(Comparator.comparing(row -> row.id().identifier().toString())).toList();
        if (recipes.size() > 32768) throw new IllegalArgumentException("Too many crafting recipes");
        List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>> rules = new ArrayList<>();
        int unsupported = 0;
        for (RecipeHolder<?> holder : recipes) {
            var recipe = holder.value();
            if (!readable(recipe, scanner)) {
                unsupported++; continue;
            }
            ItemStack output = RecipeResults.of(recipe, registries);
            if (output.isEmpty() || output.getCount() > 64) { unsupported++; continue; }
            var slots = new ArrayList<List<UuRecipeSolver.Choice<IndependentUuValueIndex.Key>>>();
            boolean supported = true;
            for (var ingredient : RecipeResults.ingredients(recipe)) {
                if (ingredient.isEmpty()) continue;
                List<ItemStack> items = scanner ? scannerItems(ingredient) : plainItems(ingredient);
                if (items == null || items.isEmpty() || items.size() > MAX_CHOICES) {
                    supported = false; break;
                }
                var choices = new ArrayList<UuRecipeSolver.Choice<IndependentUuValueIndex.Key>>();
                for (var item : items) {
                    supported = addChoice(choices, item);
                    if (!supported) break;
                }
                if (!supported) break;
                slots.add(List.copyOf(choices));
            }
            if (!supported || slots.isEmpty()) { unsupported++; continue; }
            rules.add(new UuRecipeSolver.Rule<>(holder.id().toString(), IndependentUuValueIndex.keyOf(output),
                    output.getCount(), slots, CRAFT_OVERHEAD_BUCKETS));
        }
        return new Catalog(List.copyOf(rules), unsupported);
    }

    /** The items of a plain ingredient, one each; null for a custom ingredient or none (the published generation). */
    private static @Nullable List<ItemStack> plainItems(Ingredient ingredient) {
        if (ingredient.isCustom() || ingredient.items().findAny().isEmpty()) return null;
        ItemStack[] items = ingredient.items().map(ItemStack::new).toArray(ItemStack[]::new);
        if (items.length > MAX_CHOICES) return null;
        return Arrays.stream(items).map(stack -> stack.copyWithCount(1)).toList();
    }

    /**
     * The items the Scanner reads from an ingredient: a plain one as {@link #plainItems}; SI's electric ingredient as the
     * plain stacks of its items (it shows the empty item, the catalogs and recipe results key the plain stack); a compound
     * ingredient (an array in the recipe file) as the items of its parts. Null for any other custom ingredient.
     */
    static @Nullable List<ItemStack> scannerItems(Ingredient ingredient) {
        if (!ingredient.isCustom()) return plainItems(ingredient);
        var custom = ingredient.getCustomIngredient();
        // 0.1.11.258: also a lathe workpiece, which costs at least the blank it is turned from
        if (custom instanceof ElectricIngredient || custom instanceof LatheStateIngredient) {
            return Arrays.stream(ingredient.items().map(ItemStack::new).toArray(ItemStack[]::new)).map(stack -> stack.getItem()).distinct().map(ItemStack::new).toList();
        }
        // 0.1.11.259: a cell of a fluid, as the item that holds it
        if (custom instanceof FluidCellIngredient cell) {
            if (cell.getFluid() == Fluids.EMPTY) return List.of(new ItemStack(mio_icif_cells.CELL_EMPTY.get()));
            Item filled = mio_icif_cells.getFilledCellForFluid(cell.getFluid());
            return filled == null ? null : List.of(new ItemStack(filled));
        }
        // 0.1.11.259: items with set components: the priced form must be the same, but an own item (a fresh fuel rod) may
        // also be its plain form; another mod's may be worth more with the components (an enchantment, contents)
        if (custom instanceof DataComponentIngredient component) {
            List<ItemStack> out = new ArrayList<>(component.items().map(ItemStack::new).toList());
            for (ItemStack stack : List.copyOf(out))
                if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Singularity_Iteration.MOD_ID)) out.add(new ItemStack(stack.getItem()));
            return out;
        }
        if (custom instanceof CompoundIngredient compound) {
            List<ItemStack> out = new ArrayList<>();
            for (Ingredient child : compound.children()) {
                List<ItemStack> items = scannerItems(child);
                if (items == null) return null;
                out.addAll(items);
            }
            return out;
        }
        return null;
    }

    /** Plain shaped and shapeless recipes; for the Scanner also SI's charge-carrying ones (same ingredients, same use). */
    private static boolean readable(Recipe<?> recipe, boolean scanner) {
        if (recipe.getClass() == ShapedRecipe.class || recipe.getClass() == ShapelessRecipe.class) return true;
        return scanner && (recipe.getClass() == ChargeCarryingRecipe.class || recipe.getClass() == ChargeCarryingShapelessRecipe.class);
    }

    /** One choice: the item consumed and what the grid gives back (a bucket); false when that is not a single item. */
    private static boolean addChoice(List<UuRecipeSolver.Choice<IndependentUuValueIndex.Key>> choices, ItemStack item) {
        var returned = RecipeResults.remainder(item);
        if (!returned.isEmpty() && returned.getCount() != 1) return false;
        choices.add(new UuRecipeSolver.Choice<>(IndependentUuValueIndex.keyOf(item),
                returned.isEmpty() ? null : IndependentUuValueIndex.keyOf(returned)));
        return true;
    }
}
