// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import com.miophas.singularity_iteration.common.recipe.block_cutter.BlockCutterRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.NeutronPolymerizerRecipe;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipe;
import com.miophas.singularity_iteration.common.recipe.molecular_transformer.mio_icif_MolecularTransformerRecipe;
import com.miophas.singularity_iteration.core.prefab.recipe.AbstractSingleInputRecipe;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex.Key;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Choice;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
import java.util.Collections;
import java.util.HashSet;

/**
 * 0.1.11.259: what the machines make, for the Scanner's prices only (the published generation does not read it): canner,
 * mixing, molecular transformer, neutron polymerizer, thermal centrifuge, ore washer, blast furnace, block cutter, oil
 * refinery, stonecutter, blast furnace and smoker of the base game, the single input recipes of the recipe API, and those
 * recipes {@link UuProcessingRecipes} leaves out because of a custom ingredient or a container.
 *
 * <ul>
 *   <li>The EU of the recipe as its machine runs it counts at the given rate, on top of the 14 raw units of a machine.</li>
 *   <li>Each output of a recipe costs all of its inputs, divided by its own count. By-products give no credit: with one, a
 *       wrong price of the by-product would make the main product too cheap.</li>
 *   <li>Fluids are keys of their own ({@link #fluid}), one for each 1000 mB, rounded up as an input and down as an output.
 *       A fluid without a price keeps the recipe without one.</li>
 *   <li>Machines give no container back.</li>
 * </ul>
 */
public final class UuMachineRecipes {
    private static final String FLUID = "fluid:";
    /** 0.1.11.260: starts the id of the rule that fills a cell or bucket (no recipe has this id). */
    public static final String FILL = "fill:";
    private static final int MAX_SLOTS = 81, MAX_CHOICES = 256, MAX_RECIPES = 32768;
    private static final double OVERHEAD = UuProcessingRecipes.OBSERVED_SAND_SMELTING_OVERHEAD_BUCKETS;

    /** {@code read}: the ids of the recipes; {@code unread}: how many recipes of each type were not, by the type's name. */
    public record Catalog(List<Rule<Key>> rules, Set<String> read, TreeMap<String, Integer> unread) {}

    private UuMachineRecipes() {}

    /** The key of 1000 mB of a fluid. It never matches the key of an item. */
    public static Key fluid(Fluid fluid) { return new Key(FLUID + BuiltInRegistries.FLUID.getKey(fluid), 0); }

    /** The fluid of a key of {@link #fluid}, else the empty one. */
    public static Fluid fluidOf(Key key) {
        ResourceLocation id = isFluid(key) ? ResourceLocation.tryParse(key.itemId().substring(FLUID.length())) : null;
        return id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
    }

    public static boolean isFluid(Key key) { return key.itemId().startsWith(FLUID); }

    /** @param known the ids of the recipes that other readers have read */
    public static Catalog read(Collection<? extends RecipeHolder<?>> recipes, HolderLookup.Provider registries, Set<String> known, double bucketsPerEu) {
        if (recipes.size() > MAX_RECIPES) throw new IllegalArgumentException("Too many recipes");
        Reader reader = new Reader(registries, bucketsPerEu);
        Set<String> read = new HashSet<>();
        TreeMap<String, Integer> unread = new TreeMap<>();
        for (RecipeHolder<?> holder : recipes.stream().sorted(Comparator.comparing(row -> row.id().toString())).toList()) {
            String id = holder.id().toString();
            if (known.contains(id) || holder.value() instanceof CraftingRecipe) continue;
            int before = reader.rules.size();
            try {
                reader.id = id;
                reader.recipe(holder.value());
            } catch (RuntimeException broken) {
                // a recipe of another mod that cannot be asked for its parts
                while (reader.rules.size() > before) reader.rules.removeLast();
            }
            if (reader.rules.size() > before) read.add(id);
            else unread.merge(String.valueOf(BuiltInRegistries.RECIPE_SERIALIZER.getKey(holder.value().getSerializer())), 1, Integer::sum);
        }
        reader.containers();
        return new Catalog(List.copyOf(reader.rules), Set.copyOf(read), unread);
    }

    private static final class Reader {
        final HolderLookup.Provider registries;
        final double bucketsPerEu;
        final List<Rule<Key>> rules = new ArrayList<>();
        String id = "";

        Reader(HolderLookup.Provider registries, double bucketsPerEu) { this.registries = registries; this.bucketsPerEu = bucketsPerEu; }

        void recipe(Recipe<?> recipe) {
            switch (recipe) {
                case CanningRecipe r -> items(eu(r.getProcessingTime(), r.getEnergyPerTick()), List.of(r.getResult()),
                    slots(r.getCanIngredient(), 1), slots(r.getFoodIngredient(), 1));
                case mio_icif_MolecularTransformerRecipe r -> items(r.getEuCost(), List.of(r.getResult()), slots(r.getIngredients().getFirst(), 1));
                case NeutronPolymerizerRecipe r -> items(eu(mio_icif_neutron_polymerizer.DEFAULT_WORK_TIME, mio_icif_neutron_polymerizer.DEFAULT_ENERGY_PER_TICK),
                    List.of(r.getResult()), slots(r.getIngredient(), 1));
                case SeparationRecipe r when r.kind() == ItemRecipes.CENTRIFUGE -> items(eu(Math.max(mio_icif_centrifuge_elc.DEFAULT_WORK_TIME,
                    r.getProcessingTime()), mio_icif_centrifuge_elc.DEFAULT_ENERGY_PER_TICK), r.getAllResults(), slots(r.getIngredient(), 1));
                case SeparationRecipe r -> items(eu(mio_icif_washer_elc.ticksOf(r), mio_icif_washer_elc.powerOf(r)), r.getAllResults(),
                    slots(r.getIngredient(), 1), fluids(List.of(Fluids.WATER), r.need()));
                // a hot furnace loses 1 HU a tick, counted as 1 EU
                case mio_icif_BlastFurnaceRecipe r -> items(r.getDuration(), List.of(r.getResult(), r.getSecondaryResult()),
                    slots(r.getIngredient(), r.getIngredientCount()), fluids(List.of(mio_icif_fluids.AIR.get()), (long) r.getAirCostPerTick() * r.getDuration()));
                case BlockCutterRecipe r -> items(eu(r.processingTimeOverride().orElse((int) mio_icif_block_cutter.MAX_PROGRESS),
                    r.energyPerTickOverride().isPresent() ? r.energyPerTickOverride().getAsInt() : mio_icif_block_cutter.ENERGY_PER_TICK),
                    List.of(r.getResult()), slots(r.getIngredient(), r.getIngredientCount()));
                case MixRecipe r -> fluidOut(eu(r.getProcessingTime(), r.getEnergyPerTick()), r.getResultFluid().getFluid(), r.getResultFluid().getAmount(),
                    r.getMaterialIngredient(), r.getMaterialCount(), List.of(r.getInputFluid().getFluid()), r.getInputFluid().getAmount());
                // each mB in gives the amount of the product; a cycle takes 1 mB at least
                case FluidRefiningRecipe r -> fluidOut(eu(r.getProcessingTime(), r.getEnergyPerTick()), r.getOutputFluid().getFluid(), r.getOutputFluid().getAmount(),
                    Ingredient.EMPTY, 0, sources(r), 1);
                // the recycler destroys, the replicator and the scanner make and read UU-matter: none of them sets a price
                case ItemRecipe r when r.kind() == ItemRecipes.RECYCLER || r.kind() == ItemRecipes.REPLICATOR || r.kind() == ItemRecipes.SCANNER -> { }
                case ItemRecipe r when UuProcessingRecipes.familyOf(r) != null ->
                    items(0, List.of(r.getResult()), slots(r.getIngredient(), r.getIngredientCount()));
                case AbstractSingleInputRecipe<?> r -> items(eu(r.getProcessingTime(), r.getEnergyPerTick()), List.of(r.getResult()), slots(r.getIngredient(), 1));
                case StonecutterRecipe r -> rule(r.getResultItem(registries), UuCraftingRecipes.CRAFT_OVERHEAD_BUCKETS, 0, slots(r.getIngredients().getFirst(), 1));
                case BlastingRecipe r -> items(0, List.of(r.getResultItem(registries)), slots(r.getIngredients().getFirst(), 1));
                case SmokingRecipe r -> items(0, List.of(r.getResultItem(registries)), slots(r.getIngredients().getFirst(), 1));
                case SmeltingRecipe r when UuProcessingRecipes.familyOf(r) != null -> items(0, List.of(r.getResultItem(registries)), slots(r.getIngredients().getFirst(), 1));
                default -> { }
            }
        }

        private static long eu(long ticks, long power) { return Math.max(0, ticks) * Math.max(0, power); }

        private static List<Fluid> sources(FluidRefiningRecipe recipe) {
            return recipe.getInputFluidTag() == null ? List.of(recipe.getInputFluid())
                : BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState()) && recipe.matchesFluid(fluid)).toList();
        }

        /** {@code count} slots of an ingredient; null when it cannot be read. */
        private static @Nullable List<List<Choice<Key>>> slots(Ingredient ingredient, int count) {
            List<ItemStack> items = ingredient.isEmpty() || count < 1 || count > MAX_SLOTS ? null : UuCraftingRecipes.scannerItems(ingredient);
            if (items == null || items.isEmpty() || items.size() > MAX_CHOICES) return null;
            List<Choice<Key>> choices = items.stream().map(IndependentUuValueIndex::keyOf).distinct().map(key -> new Choice<>(key, (Key) null)).toList();
            return Collections.nCopies(count, choices);
        }

        /** The slots of an amount of one of the fluids, rounded up to 1000 mB; null when there are too many. */
        private static @Nullable List<List<Choice<Key>>> fluids(List<Fluid> fluids, long mb) {
            if (mb <= 0) return List.of();
            long count = (mb + 999) / 1000;
            if (count > MAX_SLOTS || fluids.isEmpty() || fluids.size() > MAX_CHOICES || fluids.contains(Fluids.EMPTY)) return null;
            return Collections.nCopies((int) count, fluids.stream().map(fluid -> new Choice<>(fluid(fluid), (Key) null)).toList());
        }

        @SafeVarargs
        private void items(long eu, List<ItemStack> outputs, List<List<Choice<Key>>>... parts) {
            for (ItemStack output : outputs) rule(output, OVERHEAD + eu * bucketsPerEu, eu, parts);
        }

        @SafeVarargs
        private void rule(ItemStack output, double overhead, long eu, List<List<Choice<Key>>>... parts) {
            if (!output.isEmpty()) rule(IndependentUuValueIndex.keyOf(output.copyWithCount(1)), output.getCount(), overhead, eu, parts);
        }

        @SafeVarargs
        private void rule(Key output, int count, double overhead, long eu, List<List<Choice<Key>>>... parts) {
            List<List<Choice<Key>>> all = new ArrayList<>();
            for (var part : parts) {
                if (part == null) return;
                all.addAll(part);
            }
            if (all.isEmpty() || all.size() > MAX_SLOTS || count < 1 || count > 64) return;
            rules.add(new Rule<>(id, output, count, all, overhead, eu));
        }

        /** As many runs as make 1000 mB at least. */
        private void fluidOut(long eu, Fluid output, int made, Ingredient material, int materials, List<Fluid> inputs, int taken) {
            if (output == Fluids.EMPTY || made <= 0) return;
            long runs = (1000 + made - 1) / made;
            if (runs * Math.max(1, materials) > (materials > 0 ? MAX_SLOTS : 1000)) return;
            rule(fluid(output), (int) (runs * made / 1000), OVERHEAD + runs * eu * bucketsPerEu, runs * eu,
                materials > 0 ? slots(material, (int) runs * materials) : List.of(), fluids(inputs, runs * taken));
        }

        /** A filled cell or bucket costs the empty one and its fluid (a bucket of fish costs more, so it has no such price). */
        void containers() {
            for (var cell : mio_icif_cells.staticCellDefinitions())
                fill(cell.item().get(), mio_icif_cells.CELL_EMPTY.get(), cell.fluid());
            for (Item item : BuiltInRegistries.ITEM)
                if (item instanceof BucketItem bucket && !(item instanceof MobBucketItem) && bucket.content != Fluids.EMPTY) fill(item, Items.BUCKET, bucket.content);
        }

        private void fill(Item filled, Item empty, Fluid fluid) {
            id = FILL + BuiltInRegistries.ITEM.getKey(filled);
            rule(new ItemStack(filled), UuCraftingRecipes.CRAFT_OVERHEAD_BUCKETS, 0,
                List.of(List.of(new Choice<>(IndependentUuValueIndex.keyOf(new ItemStack(empty)), null))), fluids(List.of(fluid), 1000));
        }
    }
}
