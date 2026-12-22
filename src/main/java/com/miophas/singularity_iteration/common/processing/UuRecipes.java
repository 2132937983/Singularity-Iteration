// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.recipe.ElectricIngredient;
import com.miophas.singularity_iteration.common.recipe.FluidCellIngredient;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.LatheStateIngredient;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipe;
import com.miophas.singularity_iteration.common.recipe.block_cutter.BlockCutterRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingShapelessRecipe;
import com.miophas.singularity_iteration.common.recipe.fluid_refining.FluidRefiningRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.NeutronPolymerizerRecipe;
import com.miophas.singularity_iteration.common.recipe.molecular_transformer.mio_icif_MolecularTransformerRecipe;
import com.miophas.singularity_iteration.core.prefab.recipe.AbstractSingleInputRecipe;
import com.miophas.singularity_iteration.core.runtime.uu.UuKey;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Choice;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.ShulkerBoxColoring;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.jetbrains.annotations.Nullable;

/**
 * Everything that makes something, as rules for the price solver: the crafting table, the machines of this mod and of the base
 * game, the single input recipes of the recipe API, a cell or bucket that is filled, concrete that hardens.
 *
 * <ul>
 *   <li>An operation costs its inputs and a small fixed fee, in the crafting table {@link #CRAFT_FEE}, in a machine
 *       {@link #MACHINE_FEE} (both measured in IC2). The six simple machines and the furnaces have no other cost, as in IC2; the
 *       others pay the EU of the recipe at the given rate.</li>
 *   <li>Each output of a recipe costs all of its inputs, divided by its own count. By-products give no credit: with one, a
 *       wrong price of the by-product would make the main product too cheap.</li>
 *   <li>Fluids are keys of their own ({@link #fluid}), one for each 1000 mB, rounded up as an input and down as an output.</li>
 *   <li>The crafting table gives an empty bucket back, machines give no container back. A tool that comes back worn costs a new one.</li>
 *   <li>What cannot be read makes no rule, so it can only make an item too dear or leave it without a price: recipe classes that
 *       work out their result, ingredients that look at more than the item.</li>
 * </ul>
 */
public final class UuRecipes {
    public static final double CRAFT_FEE = 1.0 / 100_000, MACHINE_FEE = 14.0 / 100_000;
    /** Starts the id of the rule that fills a cell or bucket, and of the one that hardens concrete (no recipe has such an id). */
    public static final String FILL = "fill:", HARDEN = "harden:";
    private static final String FLUID = "fluid:";
    private static final int MAX_SLOTS = 81;
    /** The machines that cost the same for everything, as in IC2. */
    private static final Set<ItemRecipeKind<?>> SIMPLE = Set.of(ItemRecipes.POWDER, ItemRecipes.COMPRESSOR, ItemRecipes.EXTRACTOR,
        ItemRecipes.ROLLING, ItemRecipes.CUTTING, ItemRecipes.EXTRUDING);
    /** The recycler destroys, the replicator and the scanner make and read UU-matter: none of them sets a price. */
    private static final Set<ItemRecipeKind<?>> NO_PRICE = Set.of(ItemRecipes.RECYCLER, ItemRecipes.REPLICATOR, ItemRecipes.SCANNER);

    /** {@code unread}: how many recipes of each type make no rule, by the type's name. */
    public record Catalog(List<Rule<UuKey>> rules, TreeMap<String, Integer> unread) {}

    private UuRecipes() {}

    /** The key of 1000 mB of a fluid. */
    public static UuKey fluid(Fluid fluid) { return UuKey.named(FLUID + BuiltInRegistries.FLUID.getKey(fluid)); }

    /** The fluid of a key of {@link #fluid}, else the empty one. */
    public static Fluid fluidOf(UuKey key) {
        ResourceLocation id = isFluid(key) ? ResourceLocation.tryParse(key.id().substring(FLUID.length())) : null;
        return id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
    }

    public static boolean isFluid(UuKey key) { return key.id().startsWith(FLUID); }

    /**
     * The key of a stack in the rules. The plain stack of an item and its default form (an empty battery, whose plain stack
     * counts as a full one) are the same item to a recipe: both are the plain key.
     */
    public static UuKey key(ItemStack stack) {
        return !stack.isComponentsPatchEmpty() && ItemStack.isSameItemSameComponents(stack, stack.getItem().getDefaultInstance())
            ? UuKey.of(stack.getItem()) : UuKey.of(stack);
    }

    /** @param bucketsPerEu what an EU of a recipe costs */
    public static Catalog read(Collection<? extends RecipeHolder<?>> recipes, HolderLookup.Provider registries, double bucketsPerEu) {
        Reader reader = new Reader(registries, bucketsPerEu);
        TreeMap<String, Integer> unread = new TreeMap<>();
        for (RecipeHolder<?> holder : recipes.stream().sorted(Comparator.comparing(row -> row.id().toString())).toList()) {
            int before = reader.rules.size();
            reader.id = holder.id().toString();
            try {
                reader.recipe(holder.value());
            } catch (RuntimeException broken) {
                // a recipe of another mod that cannot be asked for its parts
                while (reader.rules.size() > before) reader.rules.removeLast();
            }
            if (reader.rules.size() == before)
                unread.merge(String.valueOf(BuiltInRegistries.RECIPE_SERIALIZER.getKey(holder.value().getSerializer())), 1, Integer::sum);
        }
        reader.containers();
        reader.concrete();
        return new Catalog(List.copyOf(reader.rules), unread);
    }

    /**
     * The items that fit an ingredient, one each, or null when it looks at something that no item can stand for.
     *
     * <ul>
     *   <li>An ingredient that looks at the item only: its items.</li>
     *   <li>This mod's electric ingredient (the item whatever its charge) and its lathe workpiece (which costs at least the blank
     *       it is turned from): the plain items. A cell of a fluid: the item that holds it.</li>
     *   <li>Items with set components: that form. One of this mod (a fresh fuel rod) may also be its plain form; another mod's
     *       may be worth more with the components (an enchantment, contents).</li>
     *   <li>Several ingredients (an array in the recipe file): the items of all of them.</li>
     * </ul>
     */
    public static @Nullable List<ItemStack> items(Ingredient ingredient) {
        var custom = ingredient.getCustomIngredient();
        switch (custom) {
            case null -> { return Arrays.stream(ingredient.getItems()).map(stack -> stack.copyWithCount(1)).toList(); }
            case FluidCellIngredient cell -> {
                Item filled = cell.getFluid() == Fluids.EMPTY ? mio_icif_cells.CELL_EMPTY.get() : mio_icif_cells.getFilledCellForFluid(cell.getFluid());
                return filled == null ? null : List.of(new ItemStack(filled));
            }
            case DataComponentIngredient component -> {
                List<ItemStack> out = new ArrayList<>(component.getItems().toList());
                for (ItemStack stack : List.copyOf(out))
                    if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Singularity_Iteration.MOD_ID)) out.add(new ItemStack(stack.getItem()));
                return out;
            }
            case CompoundIngredient compound -> {
                List<ItemStack> out = new ArrayList<>();
                for (Ingredient child : compound.children()) {
                    List<ItemStack> items = items(child);
                    if (items == null) return null;
                    out.addAll(items);
                }
                return out;
            }
            default -> {
                boolean itemOnly = custom instanceof ElectricIngredient || custom instanceof LatheStateIngredient || custom.isSimple();
                return itemOnly ? Arrays.stream(ingredient.getItems()).map(ItemStack::getItem).distinct().map(ItemStack::new).toList() : null;
            }
        }
    }

    private static final class Reader {
        final HolderLookup.Provider registries;
        final double bucketsPerEu;
        final List<Rule<UuKey>> rules = new ArrayList<>();
        /** One list for the same choices, so that the solver looks at them once in a recipe. */
        final Map<List<Choice<UuKey>>, List<Choice<UuKey>>> known = new HashMap<>();
        String id = "";

        Reader(HolderLookup.Provider registries, double bucketsPerEu) { this.registries = registries; this.bucketsPerEu = bucketsPerEu; }

        void recipe(Recipe<?> recipe) {
            switch (recipe) {
                case CraftingRecipe r -> crafting(r);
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
                case ItemRecipe r when NO_PRICE.contains(r.kind()) -> { }
                case ItemRecipe r when SIMPLE.contains(r.kind()) -> items(0, List.of(r.getResult()), slots(r.getIngredient(), r.getIngredientCount()));
                case AbstractSingleInputRecipe<?> r -> items(eu(r.getProcessingTime(), r.getEnergyPerTick()), List.of(r.getResult()), slots(r.getIngredient(), 1));
                case StonecutterRecipe r -> rule(r.getResultItem(registries), CRAFT_FEE, 0, slots(r.getIngredients().getFirst(), 1));
                case AbstractCookingRecipe r -> items(0, List.of(r.getResultItem(registries)), slots(r.getIngredients().getFirst(), 1));
                default -> { }
            }
        }

        /** The plain recipes of the crafting table, this mod's that pass a charge on (they use up the same), and the dyeing of shulker boxes. */
        private void crafting(CraftingRecipe recipe) {
            Class<?> type = recipe.getClass();
            if (type == ShulkerBoxColoring.class) for (DyeColor colour : DyeColor.values())
                rule(new ItemStack(ShulkerBoxBlock.getBlockByColor(colour)), CRAFT_FEE, 0, List.of(plain(Items.SHULKER_BOX), plain(DyeItem.byColor(colour))));
            if (type != ShapedRecipe.class && type != ShapelessRecipe.class && type != ChargeCarryingRecipe.class && type != ChargeCarryingShapelessRecipe.class) return;
            List<List<Choice<UuKey>>> slots = new ArrayList<>();
            for (Ingredient ingredient : recipe.getIngredients()) {
                if (ingredient.isEmpty()) continue;
                List<ItemStack> items = UuRecipes.items(ingredient);
                List<Choice<UuKey>> choices = new ArrayList<>();
                if (items != null) for (ItemStack item : items) {
                    ItemStack returned = item.getCraftingRemainingItem();
                    if (returned.getCount() > 1) continue;
                    UuKey used = key(item), back = returned.isEmpty() ? null : key(returned);
                    // a worn tool that comes back counts as used up: nobody knows what it is still worth
                    choices.add(new Choice<>(used, back == null || returned.is(item.getItem()) && !back.equals(used) ? null : back));
                }
                slots.add(share(choices));
            }
            rule(recipe.getResultItem(registries), CRAFT_FEE, 0, slots);
        }

        /** A slot for one item. */
        private List<Choice<UuKey>> plain(Item item) { return share(List.of(new Choice<>(UuKey.of(item), (UuKey) null))); }

        private static long eu(long ticks, long power) { return Math.max(0, ticks) * Math.max(0, power); }

        private static List<Fluid> sources(FluidRefiningRecipe recipe) {
            return recipe.getInputFluidTag() == null ? List.of(recipe.getInputFluid())
                : BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState()) && recipe.matchesFluid(fluid)).toList();
        }

        private List<Choice<UuKey>> share(List<Choice<UuKey>> choices) { return known.computeIfAbsent(List.copyOf(choices), same -> same); }

        /** {@code count} slots of an ingredient; null when it cannot be read. */
        private @Nullable List<List<Choice<UuKey>>> slots(Ingredient ingredient, int count) {
            List<ItemStack> items = ingredient.isEmpty() || count < 1 || count > MAX_SLOTS ? null : UuRecipes.items(ingredient);
            return items == null ? null : Collections.nCopies(count, share(items.stream().map(UuRecipes::key).distinct().map(key -> new Choice<>(key, (UuKey) null)).toList()));
        }

        /** The slots of an amount of one of the fluids, rounded up to 1000 mB; null when there are too many. */
        private @Nullable List<List<Choice<UuKey>>> fluids(List<Fluid> fluids, long mb) {
            if (mb <= 0) return List.of();
            long count = (mb + 999) / 1000;
            if (count > MAX_SLOTS || fluids.contains(Fluids.EMPTY)) return null;
            return Collections.nCopies((int) count, share(fluids.stream().map(fluid -> new Choice<>(fluid(fluid), (UuKey) null)).toList()));
        }

        @SafeVarargs
        private void items(long eu, List<ItemStack> outputs, List<List<Choice<UuKey>>>... parts) {
            for (ItemStack output : outputs) rule(output, MACHINE_FEE + eu * bucketsPerEu, eu, parts);
        }

        @SafeVarargs
        private void rule(ItemStack output, double overhead, long eu, List<List<Choice<UuKey>>>... parts) {
            if (!output.isEmpty()) rule(key(output), output.getCount(), overhead, eu, parts);
        }

        /** No rule when a part cannot be read or has no choice. */
        @SafeVarargs
        private void rule(UuKey output, int count, double overhead, long eu, List<List<Choice<UuKey>>>... parts) {
            List<List<Choice<UuKey>>> all = new ArrayList<>();
            for (var part : parts) {
                if (part == null) return;
                all.addAll(part);
            }
            if (all.isEmpty() || all.size() > MAX_SLOTS || count < 1 || count > 64) return;
            for (var slot : all) if (slot.isEmpty() || slot.size() > Rule.MAX_CHOICES) return;
            rules.add(new Rule<>(id, output, count, all, overhead, eu));
        }

        /** As many runs as make 1000 mB at least. */
        private void fluidOut(long eu, Fluid output, int made, Ingredient material, int materials, List<Fluid> inputs, int taken) {
            if (output == Fluids.EMPTY || made <= 0) return;
            long runs = (1000 + made - 1) / made;
            if (runs * Math.max(1, materials) > (materials > 0 ? MAX_SLOTS : 1000)) return;
            rule(fluid(output), (int) (runs * made / 1000), MACHINE_FEE + runs * eu * bucketsPerEu, runs * eu,
                materials > 0 ? slots(material, (int) runs * materials) : List.of(), fluids(inputs, runs * taken));
        }

        /** A filled cell or bucket costs the empty one and its fluid (a bucket of fish costs more, so it has no such price). */
        void containers() {
            for (var cell : mio_icif_cells.staticCellDefinitions())
                with(FILL, cell.item().get(), mio_icif_cells.CELL_EMPTY.get(), cell.fluid());
            for (Item item : BuiltInRegistries.ITEM)
                if (item instanceof BucketItem bucket && !(item instanceof MobBucketItem) && bucket.content != Fluids.EMPTY) with(FILL, item, Items.BUCKET, bucket.content);
        }

        /** Concrete powder hardens in water. */
        void concrete() {
            for (DyeColor colour : DyeColor.values())
                with(HARDEN, vanilla(colour.getName() + "_concrete"), vanilla(colour.getName() + "_concrete_powder"), Fluids.WATER);
        }

        private static Item vanilla(String name) { return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(name)); }

        /** An item from another one and 1000 mB of a fluid. */
        private void with(String prefix, Item made, Item from, Fluid fluid) {
            id = prefix + BuiltInRegistries.ITEM.getKey(made);
            rule(new ItemStack(made), CRAFT_FEE, 0, List.of(plain(from)), fluids(List.of(fluid), 1000));
        }
    }
}
