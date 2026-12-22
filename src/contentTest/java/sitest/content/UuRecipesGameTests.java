package sitest.content;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.processing.UuRecipes;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.core.runtime.uu.UuKey;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Choice;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.common.crafting.DifferenceIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The recipes as rules for the UU prices, and the solver. From the tests of 0.1.11.259. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class UuRecipesGameTests {
    private UuRecipesGameTests() {}

    private static final double EU = 6e-9;

    private static ResourceLocation si(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }

    private static UuRecipes.Catalog read(GameTestHelper h, Collection<RecipeHolder<?>> recipes) { return UuRecipes.read(recipes, h.getLevel().registryAccess(), EU); }

    /** Every recipe type of this mod's data is read, except those with a reason not to be. */
    @GameTest(template = "empty")
    public static void allMachineRecipesAreRead(GameTestHelper h) {
        var catalog = read(h, h.getLevel().getRecipeManager().getRecipes());
        Set<String> unread = new TreeSet<>(catalog.unread().keySet());
        // vanilla: recipes that work out their result, and smithing, whose parts are private; own: only fluids and a by-product,
        // any food, not made of anything, repairs and old items
        Set<String> known = Set.of("mio_icif:fermenter", "mio_icif:dynamic_canning", "mio_icif:recycler", "mio_icif:mass_fabricator", "mio_icif:replicator", "mio_icif:scanner",
            "mio_icif:condensator_repair", "mio_icif:legacy_armor_conversion");
        unread.removeIf(type -> known.contains(type) || type.startsWith("minecraft:crafting_special_") || type.startsWith("minecraft:smithing_")
            || type.equals("minecraft:crafting_decorated_pot") || !type.startsWith("mio_icif:") && !type.startsWith("minecraft:"));
        h.assertTrue(unread.isEmpty(), "not read: " + unread + " of " + catalog.unread());
        Set<String> ids = catalog.rules().stream().map(Rule::id).collect(Collectors.toSet());
        for (String id : List.of("canning/proton_fuel_rod", "molecular_transformer/plutonium_to_proton_shard", "neutron_polymerizer/iron_to_niobium_titanium",
                "centrifuge/quartz_to_lithium_dust", "washer/gold_ore_crushed_to_purified", "blast_furnace/iron_ingot_to_adviron",
                "block_cutter/obsidian_to_plate", "mix/water_lapis_to_coolant", "compressor/empty_cell_to_air_cell", "fusion/deuterium_fuel_rod"))
            h.assertTrue(ids.contains("mio_icif:" + id), id + " is not read");
        h.succeed();
    }

    /** Fluids count up to whole buckets as inputs and down as outputs; by-products cost all inputs too. */
    @GameTest(template = "empty")
    public static void fluidsAndByProductsAreCounted(GameTestHelper h) {
        Fluid oil = BuiltInRegistries.FLUID.get(si("crudeoil"));
        var mix = new MixRecipe("", new FluidStack(oil, 1500), Ingredient.of(Items.DIAMOND), 2, new FluidStack(Fluids.LAVA, 400), ItemStack.EMPTY, 100, 10);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ContentTestMod.ID, "uu_mix"), washer = si("washer/gold_ore_crushed_to_purified");
        var rules = read(h, List.of(new RecipeHolder<>(id, mix), h.getLevel().getRecipeManager().byKey(washer).orElseThrow())).rules();
        // 3 runs make 1200 mB, that is one bucket; they take 6 diamonds and 4500 mB (5 buckets)
        var made = rules.stream().filter(rule -> rule.id().equals(id.toString())).toList();
        h.assertTrue(made.size() == 1 && made.getFirst().output().equals(UuRecipes.fluid(Fluids.LAVA)) && made.getFirst().outputCount() == 1, "rules: " + made);
        long oils = made.getFirst().slots().stream().filter(slot -> slot.getFirst().consumed().equals(UuRecipes.fluid(oil))).count();
        h.assertTrue(oils == 5 && made.getFirst().slots().size() == 11, oils + " buckets of oil in " + made.getFirst().slots().size() + " slots");
        h.assertTrue(Math.abs(made.getFirst().overhead() - UuRecipes.MACHINE_FEE - 3000 * EU) < 1e-12, "EU: " + made.getFirst().overhead());
        // without a price for the oil there is none for what it makes
        var solver = new UuRecipeSolver<UuKey>(10_000);
        UuKey diamond = UuKey.of(Items.DIAMOND), lava = UuRecipes.fluid(Fluids.LAVA);
        h.assertTrue(!solver.solve(Map.of(diamond, 1.0), made).values().containsKey(lava), "a fluid without a price was free");
        h.assertTrue(solver.solve(Map.of(diamond, 1.0, UuRecipes.fluid(oil), 2.0), made).values().get(lava) > 16, "6 diamonds and 5 buckets of oil cost less");
        var washed = rules.stream().filter(rule -> rule.id().equals(washer.toString())).toList();
        h.assertTrue(washed.size() == 3 && washed.stream().allMatch(rule -> rule.slots().equals(washed.getFirst().slots())
            && rule.slots().stream().anyMatch(slot -> slot.getFirst().consumed().equals(UuRecipes.fluid(Fluids.WATER)))), "the washer's outputs or its water: " + washed);
        h.succeed();
    }

    /** An own item with set components may cost its plain form, another mod's must be priced in exactly that form. */
    @GameTest(template = "empty")
    public static void itemsWithComponentsAreNotTakenForPlainOnes(GameTestHelper h) {
        for (Item item : List.of(Items.DIAMOND_SWORD, BuiltInRegistries.ITEM.get(si("normal/item_scrap")))) {
            boolean own = BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("mio_icif");
            var read = UuRecipes.items(DataComponentIngredient.of(false, DataComponents.REPAIR_COST, 7, item));
            h.assertTrue(read != null && !read.isEmpty() && read.stream().anyMatch(stack -> UuKey.of(stack).plain()) == own, item + " read as " + read);
        }
        // an ingredient that names items only, whatever its class
        var some = UuRecipes.items(DifferenceIngredient.of(Ingredient.of(Items.OAK_LOG, Items.BIRCH_LOG), Ingredient.of(Items.OAK_LOG)));
        h.assertTrue(some != null && some.size() == 1 && some.getFirst().is(Items.BIRCH_LOG), "a difference: " + some);
        h.succeed();
    }

    /** A bucket comes back; a tool that comes back worn counts as used up, so that what it makes has a price. */
    @GameTest(template = "empty")
    public static void whatComesBackIsCounted(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        var rules = read(h, List.of(manager.byKey(ResourceLocation.withDefaultNamespace("cake")).orElseThrow(), manager.byKey(si("block_batch_crafter")).orElseThrow())).rules();
        var milk = rules.stream().filter(rule -> rule.id().equals("minecraft:cake")).flatMap(rule -> rule.slots().stream()).map(List::getFirst)
            .filter(choice -> choice.consumed().item() == Items.MILK_BUCKET).toList();
        h.assertTrue(milk.size() == 3 && milk.stream().allMatch(choice -> choice.returned().equals(UuKey.of(Items.BUCKET))), "the milk of a cake: " + milk);
        Item hammer = BuiltInRegistries.ITEM.get(si("item_tool_hammer"));
        var tools = rules.stream().filter(rule -> rule.id().equals("mio_icif:block_batch_crafter")).flatMap(rule -> rule.slots().stream()).map(List::getFirst)
            .filter(choice -> choice.consumed().item() == hammer).toList();
        h.assertTrue(tools.size() == 2 && tools.stream().allMatch(choice -> choice.returned() == null), "the hammers of a batch crafter: " + tools);
        h.succeed();
    }

    private static Rule<String> rule(String id, String out, int count, double fee, String... in) {
        return new Rule<>(id, out, count, java.util.Arrays.stream(in).map(part -> List.of(new Choice<>(part, (String) null))).toList(), fee);
    }

    /** Set prices stay, the cheapest recipe counts also when it is found late, and a circle makes nothing out of nothing. */
    @GameTest(template = "empty")
    public static void theSolverFindsTheCheapestRecipe(GameTestHelper h) {
        var solver = new UuRecipeSolver<String>(10_000);
        // ingot <-> block, nugget <-> ingot; the block is dearer to buy than to make
        var rules = List.of(rule("block", "block", 1, 1, "ingot", "ingot", "ingot"), rule("unblock", "ingot", 3, 1, "block"),
            rule("nugget", "nugget", 9, 1, "ingot"), rule("ingot", "ingot", 1, 1, "nugget", "nugget", "nugget", "nugget", "nugget", "nugget", "nugget", "nugget", "nugget"),
            rule("tool", "tool", 1, 1, "part"), rule("part_dear", "part", 1, 50, "ingot"), rule("part", "part", 1, 1, "plate"), rule("plate", "plate", 1, 1, "ingot"),
            rule("free", "gain", 4, 0.1, "gain"), rule("start", "gain", 1, 1, "ingot"), rule("set", "ore", 1, 0.1, "nugget"));
        var solution = solver.solve(Map.of("ingot", 10.0, "ore", 12.0), rules);
        var price = solution.values();
        h.assertTrue(solution.complete() && price.get("ingot") == 10 && price.get("ore") == 12, "a set price changed: " + price);
        h.assertTrue(price.get("block") == 31 && Math.abs(price.get("nugget") - 11.0 / 9) < 1e-12 && price.get("tool") == 13, "prices: " + price);
        // a recipe that gives back more of its own input does not make it cheaper for ever
        h.assertTrue(price.get("gain") == 11, "gain: " + price.get("gain"));
        h.assertTrue(solution.routes().get("part").rule().id().equals("part") && !solution.routes().containsKey("ingot"), "routes: " + solution.routes().keySet());
        // without a start there is no price at all
        h.assertTrue(solver.solve(Map.of(), rules).values().isEmpty(), "a price out of nothing");
        h.succeed();
    }
}
