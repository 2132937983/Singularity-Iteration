package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.259: the Scanner prices what the machines make, with the EU (6 mB for each million), the fluids and all inputs for
 * each output; no item is worth more as an amplifier than it costs; written material prices are minimums.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111259GameTests {
    private Round111259GameTests() {}

    private static final double EU_MB = 6 / 1e6, MACHINE = 0.14;

    private static ItemStack si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return item.getDefaultInstance();
    }

    /** The price in mB of the published table, else of the Scanner. */
    private static double mb(MinecraftServer server, ItemStack stack) {
        var published = UuQuoteBook.publishedQuote(server, stack);
        if (published != null) return 1000 * published.buckets();
        Object price = call(common("processing.scanner.ScannerPricing"), "price", server, stack);
        if (price == null) throw new AssertionError(stack + " has no price");
        return 1000 * ((Number) call(price, "buckets")).doubleValue();
    }

    private static void near(GameTestHelper h, String what, double value, double expected) {
        h.assertTrue(Math.abs(value - expected) <= 0.001 * expected, what + ": " + value + " mB, expected " + expected);
    }

    @GameTest(template = "empty", batch = "round111259_prices", timeoutTicks = 100)
    public static void theProtonRodsCostWhatTheyAreMadeOf(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        double shard = mb(server, si("reactor/item_proton_shard")), simple = mb(server, si("reactor/item_reactor_proton_simple")),
            dual = mb(server, si("reactor/item_reactor_proton_dual")), quad = mb(server, si("reactor/item_reactor_proton_quad")),
            casing = mb(server, si("reactor/item_proton_octuple_casing")), octuple = mb(server, si("reactor/item_reactor_proton_octuple"));
        near(h, "shard", shard, mb(server, si("resource/item_plutonium")) + MACHINE + 15.5e6 * EU_MB);
        near(h, "rod", simple, shard + mb(server, si("normal/item_fuel_rod")) + MACHINE);
        h.assertTrue(dual > 2 * simple && quad > 4 * simple && casing > 2 * quad, "rods cost less than their parts: " + simple + " " + dual + " " + quad + " " + casing);
        near(h, "octuple rod", octuple, casing + MACHINE + 2.108e9 * EU_MB);
        com.mojang.logging.LogUtils.getLogger().info("[UU Scanner] proton shard {}, rods {} {} {} {} mB", shard, simple, dual, quad, octuple);
        h.succeed();
    }

    /** The late materials keep their prices, so what is made of them does too. */
    @GameTest(template = "empty", batch = "round111259_prices", timeoutTicks = 100)
    public static void writtenPricesAreMinimums(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Object policy = call(common("processing.scanner.ScannerPolicy"), "load", server.getResourceManager());
        for (Map.Entry<?, ?> row : ((Map<?, ?>) call(policy, "materials")).entrySet()) {
            ItemStack stack = ((Item) row.getKey()).getDefaultInstance();
            Object price = call(common("processing.scanner.ScannerPricing"), "price", server, stack);
            double least = (Double) row.getValue();
            h.assertTrue(price == null || ((Number) call(price, "buckets")).doubleValue() >= least * (1 - 1e-9), stack + " costs " + price + ", at least " + least);
        }
        Object[][] kept = {{"resource/item_niobium_titanium_ingot", 100.0}, {"resource/item_thorium_dust_small", 100.0}, {"resource/item_sunnarium", 963.0},
            {"normal/item_super_circuit", 1824.0}, {"wiring/cable/block_superconducting_cable", 317.6}};
        for (Object[] row : kept) near(h, (String) row[0], mb(server, si((String) row[0])), (Double) row[1]);
        h.assertTrue(mb(server, si("wiring/block_eesu")) > 80_000 && mb(server, si("wiring/block_gesu_core")) > 500_000, "the EESU or the GESU core got cheap");
        h.assertTrue(mb(server, si("producer/block_trade_box_advanced")) > 1000, "the UU-matter in a recipe's cell does not count");
        h.assertTrue(mb(server, si("reactor/item_reactor_heatpack")) > 100, "the lava in a recipe's bucket does not count");
        h.succeed();
    }

    /** An item used as an amplifier must not give more UU-matter than it costs, in either fabricator. */
    @GameTest(template = "empty", batch = "round111259_prices", timeoutTicks = 200)
    public static void noAmplifierGivesMoreThanItCosts(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Class<?> fabricator = common("blockentity.producer.mio_icif_matter_elc"), large = common("blockentity.producer.mio_icif_large_fabricator_scrap_entity");
        List<String> wrong = new ArrayList<>(), seen = new ArrayList<>();
        try {
            var credit = fabricator.getMethod("amplifierCredit", Level.class, ItemStack.class);
            var value = large.getMethod("scrapValueOf", Level.class, ItemStack.class);
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack stack = item.getDefaultInstance();
                if (stack.isEmpty() || ((Number) credit.invoke(null, h.getLevel(), stack)).intValue() <= 0) continue;
                Object scanned = UuQuoteBook.publishedQuote(server, stack) != null ? stack : call(common("processing.scanner.ScannerPricing"), "price", server, stack);
                if (scanned == null) continue;   // cannot be copied
                double price = mb(server, stack), small = ((Number) credit.invoke(null, h.getLevel(), stack)).longValue() * 5 / 1e6,
                    big = ((Number) value.invoke(null, h.getLevel(), stack)).longValue() / 8e5;
                seen.add(BuiltInRegistries.ITEM.getKey(item) + " " + price + " mB, worth " + Math.max(small, big));
                if (Math.max(small, big) >= price) wrong.add(seen.getLast());
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.assertTrue(seen.size() >= 3, "amplifiers: " + seen);
        h.assertTrue(wrong.isEmpty(), "worth more than they cost: " + wrong);
        h.succeed();
    }

    /** Plain scrap saves 100,000 EU of a millibucket at most (the module's buffer), so scrap alone makes no UU-matter. */
    @GameTest(template = "reactor_loop", batch = "round111259_scrap", timeoutTicks = 200)
    public static void scrapAloneMakesNoUuMatter(GameTestHelper h) {
        BlockPos core = new BlockPos(5, 4, 5);
        for (Direction side : Direction.Plane.HORIZONTAL) h.setBlock(core.relative(side), block("producer/block_large_fabricator_input_iv"));
        h.setBlock(core.above(), block("producer/block_large_fabricator_tank"));
        h.setBlock(core.below(), block("producer/block_large_fabricator_scrap"));
        h.setBlock(core, block("producer/block_large_fabricator_core"));
        BlockEntity coreBlock = h.getBlockEntity(core), scrap = h.getBlockEntity(core.below()), tank = h.getBlockEntity(core.above());
        var slot = (net.neoforged.neoforge.items.IItemHandler) call(scrap, "getItemHandler");
        h.assertTrue(slot.insertItem(0, si("normal/item_scrap").copyWithCount(16), false).isEmpty(), "the module did not take the scrap");
        h.runAfterDelay(120, () -> {
            h.assertTrue((Boolean) call(coreBlock, "isStructureComplete"), "the structure did not form");
            h.assertTrue(((Number) call(scrap, "getScrapValue")).longValue() == 100_000 && slot.getStackInSlot(0).getCount() == 14, "buffered " + call(scrap, "getScrapValue"));
            h.assertTrue(((FluidTank) call(coreBlock, "getUuMatterTank")).isEmpty() && ((FluidTank) call(tank, "getUuMatterTank")).isEmpty(), "UU-matter without any power");
            h.succeed();
        });
    }

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static Object read(GameTestHelper h, Collection<?> recipes) {
        try {
            return common("processing.UuMachineRecipes").getMethod("read", Collection.class, HolderLookup.Provider.class, Set.class, double.class)
                .invoke(null, recipes, h.getLevel().registryAccess(), Set.of(), 6e-9);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static IndependentUuValueIndex.Key fluid(Fluid fluid) {
        return (IndependentUuValueIndex.Key) call(common("processing.UuMachineRecipes"), "fluid", fluid);
    }

    /** Every recipe type of this mod's data is read, except those with a reason not to be. */
    @GameTest(template = "empty", batch = "round111259_reader", timeoutTicks = 100)
    public static void allMachineRecipesAreRead(GameTestHelper h) {
        Object catalog = read(h, h.getLevel().getRecipeManager().getRecipes());
        // vanilla: the same as smelting, or without readable parts; own: only fluids and a by-product, any food, not made of anything
        Set<String> known = Set.of("minecraft:campfire_cooking", "minecraft:smithing_transform", "minecraft:smithing_trim", "mio_icif:fermenter",
            "mio_icif:dynamic_canning", "mio_icif:recycler", "mio_icif:mass_fabricator", "mio_icif:replicator", "mio_icif:scanner");
        Set<String> unread = new TreeSet<>(((Map<String, Integer>) call(catalog, "unread")).keySet());
        unread.removeIf(type -> known.contains(type) || !type.startsWith("mio_icif:") && !type.startsWith("minecraft:"));
        h.assertTrue(unread.isEmpty(), "not read: " + unread);
        Set<String> ids = (Set<String>) call(catalog, "read");
        for (String id : List.of("canning/proton_fuel_rod", "molecular_transformer/plutonium_to_proton_shard", "neutron_polymerizer/iron_to_niobium_titanium",
                "centrifuge/quartz_to_lithium_dust", "washer/gold_ore_crushed_to_purified", "blast_furnace/iron_ingot_to_adviron",
                "block_cutter/obsidian_to_plate", "mix/water_lapis_to_coolant", "compressor/empty_cell_to_air_cell", "fusion/deuterium_fuel_rod"))
            h.assertTrue(ids.contains("mio_icif:" + id), id + " is not read");
        h.succeed();
    }

    /** Fluids count up to whole buckets as inputs and down as outputs; by-products cost all inputs too. */
    @GameTest(template = "empty", batch = "round111259_reader", timeoutTicks = 100)
    @SuppressWarnings("unchecked")
    public static void fluidsAndByProductsAreCounted(GameTestHelper h) throws ReflectiveOperationException {
        Fluid oil = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "crudeoil"));
        Recipe<?> mix = (Recipe<?>) common("recipe.canner.mix.MixRecipe").getConstructors()[0].newInstance("", new FluidStack(oil, 1500),
            Ingredient.of(Items.DIAMOND), 2, new FluidStack(Fluids.LAVA, 400), ItemStack.EMPTY, 100, 10);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("si_core_example", "uu_mix"), washer = ResourceLocation.fromNamespaceAndPath("mio_icif", "washer/gold_ore_crushed_to_purified");
        Object catalog = read(h, List.of(new RecipeHolder<>(id, mix), h.getLevel().getRecipeManager().byKey(washer).orElseThrow()));
        var rules = (List<UuRecipeSolver.Rule<IndependentUuValueIndex.Key>>) call(catalog, "rules");
        // 3 runs make 1200 mB, that is one bucket; they take 6 diamonds and 4500 mB (5 buckets)
        var made = rules.stream().filter(rule -> rule.id().equals(id.toString())).toList();
        h.assertTrue(made.size() == 1 && made.getFirst().output().equals(fluid(Fluids.LAVA)) && made.getFirst().outputCount() == 1, "rules: " + made);
        long oils = made.getFirst().slots().stream().filter(slot -> slot.getFirst().consumed().equals(fluid(oil))).count();
        h.assertTrue(oils == 5 && made.getFirst().slots().size() == 11, oils + " buckets of oil in " + made.getFirst().slots().size() + " slots");
        h.assertTrue(Math.abs(made.getFirst().overhead() - (MACHINE + 3000 * EU_MB) / 1000) < 1e-12, "EU: " + made.getFirst().overhead());
        // without a price for the oil there is none for what it makes
        var diamond = IndependentUuValueIndex.keyOf(new ItemStack(Items.DIAMOND));
        var solver = new UuRecipeSolver<IndependentUuValueIndex.Key>(64, 10_000);
        h.assertTrue(!solver.solve(Map.of(diamond, 1.0), Set.of(), made).values().containsKey(fluid(Fluids.LAVA)), "a fluid without a price was free");
        h.assertTrue(solver.solve(Map.of(diamond, 1.0, fluid(oil), 2.0), Set.of(), made).values().get(fluid(Fluids.LAVA)) > 16, "6 diamonds and 5 buckets of oil cost less");
        var washed = rules.stream().filter(rule -> rule.id().equals(washer.toString())).toList();
        h.assertTrue(washed.size() == 3 && washed.stream().allMatch(rule -> rule.slots().equals(washed.getFirst().slots())
            && rule.slots().stream().anyMatch(slot -> slot.getFirst().consumed().equals(fluid(Fluids.WATER)))), "the washer's outputs or its water: " + washed);
        h.succeed();
    }

    /** An own item with set components may cost its plain form, another mod's must be priced in exactly that form. */
    @GameTest(template = "empty", batch = "round111259_reader", timeoutTicks = 100)
    public static void itemsWithComponentsAreNotTakenForPlainOnes(GameTestHelper h) throws ReflectiveOperationException {
        var items = common("processing.UuCraftingRecipes").getDeclaredMethod("scannerItems", Ingredient.class);
        items.setAccessible(true);
        for (ItemStack plain : List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(si("normal/item_scrap").getItem()))) {
            boolean own = BuiltInRegistries.ITEM.getKey(plain.getItem()).getNamespace().equals("mio_icif");
            List<?> read = (List<?>) items.invoke(null, DataComponentIngredient.of(false, DataComponents.REPAIR_COST, 7, plain.getItem()));
            boolean asPlain = read.stream().anyMatch(stack -> ItemStack.isSameItemSameComponents((ItemStack) stack, plain));
            h.assertTrue(!read.isEmpty() && asPlain == own, plain + " read as " + read);
        }
        h.succeed();
    }
}
