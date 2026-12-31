package sitest.content;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_scrap_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.future.CommodityCategory;
import com.miophas.singularity_iteration.common.future.FutureCommodityManager;
import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.UuNeverReplicated;
import com.miophas.singularity_iteration.common.processing.UuPricing;
import com.miophas.singularity_iteration.common.processing.UuRecipes;
import com.miophas.singularity_iteration.common.processing.UuReplicationOverrides;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Kind;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetails;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerEstimates;
import com.miophas.singularity_iteration.core.api.item.BatteryEnergy;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreDataComponents;
import com.miophas.singularity_iteration.core.runtime.uu.UuKey;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.441: what a copy costs. A raw material has a written price, all else costs its cheapest recipe, and only what a list
 * names cannot be copied. The tests of 0.1.11.218, 258 and 259 about prices moved here.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class UuPriceGameTests {
    private UuPriceGameTests() {}

    private static final double CRAFT = 0.01, MACHINE = 0.14, EU = 6 / 1e6;

    private static Item si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return item;
    }

    private static String id(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    /** The price of a copy in mB, or null when the item cannot be copied. */
    private static Double price(GameTestHelper h, Item item) {
        var quote = UuQuoteBook.quote(server(h), item.getDefaultInstance());
        return quote == null ? null : (Double) (1000 * quote.buckets());
    }

    private static double mb(GameTestHelper h, Item item) {
        Double price = price(h, item);
        if (price == null) throw new AssertionError(id(item) + " cannot be copied: " + ScannerDetails.of(server(h), item.getDefaultInstance()).detail().kind());
        return price;
    }

    private static double mb(GameTestHelper h, String path) { return mb(h, si(path)); }

    private static void near(GameTestHelper h, String what, double value, double expected) {
        h.assertTrue(Math.abs(value - expected) <= 1e-4 * expected, what + ": " + value + " mB, expected " + expected);
    }

    /** What is written is the price, whatever the recipes say. */
    @GameTest(template = "empty")
    public static void aWrittenPriceIsThePrice(GameTestHelper h) {
        var graph = UuPricing.graph(server(h));
        var lists = UuReplicationOverrides.load(server(h).getResourceManager(), h.getLevel().registryAccess());
        h.assertTrue(graph.policy().materials().size() > 200 && lists.prices().size() > 90, "written prices: " + graph.policy().materials().size() + ", " + lists.prices().size());
        List<String> wrong = new ArrayList<>();
        graph.policy().materials().forEach((item, buckets) -> {
            double expected = lists.prices().getOrDefault(UuKey.of(item), buckets);
            if (price(h, item) == null || Math.abs(mb(h, item) - 1000 * expected) > 1e-9 * expected) wrong.add(id(item) + " " + price(h, item) + ", written " + 1000 * expected);
        });
        lists.prices().forEach((key, buckets) -> {
            if (Math.abs(graph.prices().get(key) - buckets) > 1e-12 * buckets) wrong.add(key + " " + graph.prices().get(key) + " B, listed " + buckets);
        });
        h.assertTrue(wrong.isEmpty(), "not at their written price: " + wrong);
        near(h, "iridium", mb(h, "resource/item_iridium"), 120.0);
        h.succeed();
    }

    /** No recipe that can be read makes an item for less than its price, and each price comes from such a recipe or is written. */
    @GameTest(template = "empty")
    public static void allElseCostsItsCheapestRecipe(GameTestHelper h) {
        var graph = UuPricing.graph(server(h));
        List<String> dear = new ArrayList<>(), unexplained = new ArrayList<>();
        graph.producers().forEach((made, rules) -> {
            if (graph.written().contains(made) || graph.estimated().contains(made)) return;
            for (var rule : rules) {
                double total = rule.overhead();
                for (var slot : rule.slots()) total += slot.stream().filter(choice -> graph.prices().containsKey(choice.consumed()))
                    .mapToDouble(choice -> Math.max(0, graph.prices().get(choice.consumed()) - (choice.returned() == null ? 0 : graph.prices().getOrDefault(choice.returned(), 0.0))))
                    .min().orElse(Double.POSITIVE_INFINITY);
                double each = total / rule.outputCount();
                Double price = graph.prices().get(made);
                if (each < Double.POSITIVE_INFINITY && (price == null || price > each * (1 + 1e-9))) dear.add(made + " " + price + " B, " + each + " B by " + rule.id());
            }
        });
        graph.prices().keySet().forEach(key -> {
            if (!graph.written().contains(key) && !graph.routes().containsKey(key) && !graph.peers().contains(key)) unexplained.add(key.id());
        });
        h.assertTrue(dear.isEmpty(), dear.size() + " cost more than a recipe: " + dear.subList(0, Math.min(8, dear.size())));
        h.assertTrue(unexplained.isEmpty(), "without a source: " + unexplained);
        h.succeed();
    }

    /** The IC2 table forbade a bucket (and 335 more) or asked 43 B for it: what a player can make has the price of its parts. */
    @GameTest(template = "empty")
    public static void everydayItemsCostWhatTheyAreMadeOf(GameTestHelper h) {
        double iron = mb(h, Items.IRON_INGOT), planks = mb(h, Items.OAK_PLANKS);
        // eight from the cutting machine, four from the crafting table
        h.assertTrue(planks < (mb(h, Items.OAK_LOG) + CRAFT) / 4 && planks > mb(h, Items.OAK_LOG) / 8, "planks: " + planks);
        near(h, "bucket", mb(h, Items.BUCKET), 3 * iron + CRAFT);
        h.assertTrue(mb(h, Items.CHEST) <= 8 * planks + CRAFT + 1e-6 && mb(h, Items.CHEST) > 7 * mb(h, Items.STICK), "chest: " + mb(h, Items.CHEST));
        near(h, "hopper", mb(h, Items.HOPPER), 5 * iron + mb(h, Items.CHEST) + CRAFT);
        near(h, "machine casing", mb(h, "producer/block_machine_hull_basic"), 8 * mb(h, "resource/item_iron_plate") + CRAFT);
        h.assertTrue(mb(h, "wiring/block_mfsu") > 8 * mb(h, "normal/item_lapotron_crystal_lev0") * 0.5 && mb(h, "wiring/block_mfsu") < 20_000, "MFSU: " + mb(h, "wiring/block_mfsu"));
        h.assertTrue(mb(h, "wiring/block_eesu") > 6 * mb(h, "normal/item_super_lapotron_crystal") + mb(h, "wiring/block_mfsu"), "EESU: " + mb(h, "wiring/block_eesu"));
        h.assertTrue(mb(h, "wiring/block_tesu_cell") > 2 * mb(h, "wiring/block_eesu"), "TESU cell: " + mb(h, "wiring/block_tesu_cell"));
        com.mojang.logging.LogUtils.getLogger().info("[UU] bucket {}, chest {}, hopper {}, casing {}, MFSU {}, EESU {}, TESU cell {} mB", mb(h, Items.BUCKET), mb(h, Items.CHEST),
            mb(h, Items.HOPPER), mb(h, "producer/block_machine_hull_basic"), mb(h, "wiring/block_mfsu"), mb(h, "wiring/block_eesu"), mb(h, "wiring/block_tesu_cell"));
        h.succeed();
    }

    /** What is found in the world and what is made of it can be copied. */
    @GameTest(template = "empty")
    public static void commonThingsOfTheWorldHaveAPrice(GameTestHelper h) {
        List<Item> common = new ArrayList<>(List.of(Items.PUMPKIN, Items.CARVED_PUMPKIN, Items.JACK_O_LANTERN, Items.MELON, Items.SHORT_GRASS, Items.FERN, Items.VINE,
            Items.LILY_PAD, Items.SEA_PICKLE, Items.TUBE_CORAL, Items.BRAIN_CORAL_BLOCK, Items.HORN_CORAL_FAN, Items.PODZOL, Items.MYCELIUM, Items.CRIMSON_NYLIUM,
            Items.SOUL_SOIL, Items.SCULK, Items.SCULK_SENSOR, Items.CALIBRATED_SCULK_SENSOR, Items.AMETHYST_CLUSTER, Items.PEARLESCENT_FROGLIGHT, Items.CORNFLOWER,
            Items.RED_MUSHROOM_BLOCK, Items.CRYING_OBSIDIAN, Items.GILDED_BLACKSTONE, Items.BELL, Items.TURTLE_EGG, Items.HONEY_BOTTLE, Items.MILK_BUCKET,
            Items.STRIPPED_OAK_LOG, Items.WEATHERED_COPPER, Items.SHULKER_BOX, si("block_rub_leaves"), si("block_ore_silver")));
        for (String wood : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "azalea")) common.add(vanilla(wood + "_leaves"));
        for (DyeColor colour : DyeColor.values()) for (String kind : List.of("wool", "concrete", "concrete_powder", "terracotta", "glazed_terracotta", "stained_glass", "bed", "candle", "shulker_box"))
            common.add(vanilla(colour.getName() + "_" + kind));
        List<String> without = new ArrayList<>();
        for (Item item : common) if (price(h, item) == null) without.add(id(item) + " " + ScannerDetails.of(server(h), item.getDefaultInstance()).detail().kind());
        h.assertTrue(without.isEmpty(), "cannot be copied: " + without);
        near(h, "concrete", mb(h, Items.RED_CONCRETE), mb(h, Items.RED_CONCRETE_POWDER) + CRAFT + 1000 * UuPricing.graph(server(h)).prices().get(UuRecipes.fluid(net.minecraft.world.level.material.Fluids.WATER)));
        h.assertTrue(mb(h, Items.CALIBRATED_SCULK_SENSOR) > mb(h, Items.SCULK_SENSOR), "a calibrated sculk sensor costs less than the sensor in it");
        h.assertTrue(price(h, Items.PIG_SPAWN_EGG) == null, "a spawn egg can be copied");
        h.succeed();
    }

    /** 0.1.11.443: plants kept the IC2 table's numbers, 144 B for a beetroot and 0.02 B for bamboo. Only rare ones cost more than 200 mB. */
    @GameTest(template = "empty")
    public static void aCropCostsLikeOtherPlants(GameTestHelper h) {
        // the propagule is a sapling
        Set<Item> other = Set.of(Items.MANGROVE_PROPAGULE, Items.WITHER_ROSE, Items.TORCHFLOWER, Items.TORCHFLOWER_SEEDS, Items.PITCHER_PLANT, Items.PITCHER_POD, Items.SPORE_BLOSSOM, Items.CHORUS_FLOWER);
        Set<Item> plants = new HashSet<>(List.of(Items.WHEAT, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.SUGAR_CANE, Items.CACTUS, Items.MELON_SLICE, Items.PUMPKIN,
            Items.COCOA_BEANS, Items.BAMBOO, Items.KELP, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.NETHER_WART, Items.LILY_PAD, Items.POISONOUS_POTATO, si("normal/item_hops"),
            si("resource/item_coffee_bean"), si("resource/item_milk_wart"), si("resource/item_oil_berry"), si("resource/item_bobs_yer_uncle_ranks_berry")));
        for (var tag : List.of(Tags.Items.CROPS, Tags.Items.SEEDS, Tags.Items.MUSHROOMS, ItemTags.FLOWERS))
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag))
                if (BuiltInRegistries.ITEM.getKey(holder.value()).getNamespace().equals("minecraft")) plants.add(holder.value());
        plants.removeAll(other);
        List<String> wrong = new ArrayList<>();
        for (Item plant : plants) if (price(h, plant) == null || mb(h, plant) < 10 || mb(h, plant) > 200) wrong.add(id(plant) + " " + price(h, plant));
        h.assertTrue(plants.size() > 40 && wrong.isEmpty(), plants.size() + " plants, not between 10 and 200 mB: " + wrong);
        h.assertTrue(mb(h, Items.WHEAT_SEEDS) <= mb(h, Items.WHEAT) && mb(h, Items.BEETROOT_SEEDS) <= mb(h, Items.BEETROOT) && mb(h, Items.PUMPKIN_SEEDS) < mb(h, Items.PUMPKIN),
            "a seed costs more than its crop");
        // nine of the berries make the dust of one emerald
        h.assertTrue(Math.abs(mb(h, "resource/item_emerald_dust") - mb(h, Items.EMERALD)) < 0.1 * mb(h, Items.EMERALD), "emerald dust: " + mb(h, "resource/item_emerald_dust"));
        h.succeed();
    }

    /** Bread was cheaper than one of its three wheat, because it had a price of its own. */
    @GameTest(template = "empty")
    public static void foodCostsWhatGoesIn(GameTestHelper h) {
        double wheat = mb(h, Items.WHEAT);
        near(h, "bread", mb(h, Items.BREAD), 3 * wheat + CRAFT);
        near(h, "hay", mb(h, Items.HAY_BLOCK), 9 * wheat + CRAFT);
        near(h, "melon", mb(h, Items.MELON), 9 * mb(h, Items.MELON_SLICE) + CRAFT);
        near(h, "paper", mb(h, Items.PAPER), mb(h, Items.SUGAR_CANE) + CRAFT / 3);
        near(h, "cookie", mb(h, Items.COOKIE), (2 * wheat + mb(h, Items.COCOA_BEANS) + CRAFT) / 8);
        near(h, "beetroot soup", mb(h, Items.BEETROOT_SOUP), 6 * mb(h, Items.BEETROOT) + mb(h, Items.BOWL) + CRAFT);
        h.assertTrue(mb(h, Items.CAKE) > 3 * wheat + mb(h, Items.EGG) + 2 * mb(h, Items.SUGAR), "cake: " + mb(h, Items.CAKE));
        h.succeed();
    }

    /** Cheap crops must not turn UU-matter into money or energy: metals stay the best copy to sell, and burning a copy gives less than it took. */
    @GameTest(template = "empty")
    public static void cropsAreNoWayToMakeMoneyOrEnergy(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        int farm = 0;
        for (var goods : FutureCommodityManager.getCommodities()) {
            if (goods.getCategory() != CommodityCategory.AGRICULTURE) continue;
            farm++;
            double cost = mb(h, goods.getItem()), value = cost * ExchangeService.coinsPerBucket(server(h)) / 1000;
            if (goods.getBidPrice() / cost > 2) wrong.add(id(goods.getItem()) + " sells for " + goods.getBidPrice() + " coins and costs " + cost + " mB");
            // the market shows this value beside its price; it was 50,000 coins for a carrot that sells for 20
            if (value > 10 * goods.getBasePrice()) wrong.add(id(goods.getItem()) + " is worth " + value + " coins by its copy price and sells for " + goods.getBasePrice());
        }
        h.assertTrue(farm > 10 && wrong.isEmpty(), farm + " farm goods: " + wrong);
        // one biochaff: 1,000 mB of biomass, 20,000 mB of biogas at 60 EU (0.1.11.455, the advanced generator; 32 before); the best Matter Generator takes 1,000,000 EU for 6 mB
        double chaff = mb(h, "normal/item_biochaff") / 6 * 1e6;
        h.assertTrue(chaff > 10 * 20_000 * 60, "biochaff of copies took only " + chaff + " EU");
        h.succeed();
    }

    private static Item vanilla(String name) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(name));
        if (item == Items.AIR) throw new AssertionError("no item " + name);
        return item;
    }

    /** An item without a price tells why, and "forbidden" is only for what a rule names. */
    @GameTest(template = "empty")
    public static void onlyWhatIsNamedIsForbidden(GameTestHelper h) {
        var graph = UuPricing.graph(server(h));
        TreeMap<Kind, List<String>> without = new TreeMap<>();
        List<String> wrong = new ArrayList<>();
        int filled = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            if (stack.isEmpty()) continue;
            boolean never = UuNeverReplicated.test(stack), written = graph.written().contains(UuKey.of(item));
            if (FluidUtil.getFluidContained(stack).isPresent()) {
                filled++;
                if (!never) wrong.add(id(item) + " holds a fluid but may be copied");
            }
            var detail = ScannerDetails.of(server(h), stack).detail();
            if ((price(h, item) == null) == detail.kind().priced()) wrong.add(id(item) + " " + detail.kind() + " " + price(h, item));
            if (never && !written && price(h, item) != null) wrong.add(id(item) + " may not be copied, but has a price");
            if (detail.kind() == Kind.ESTIMATE) wrong.add(id(item) + " is priced by a formula");
            if (!detail.kind().priced()) without.computeIfAbsent(detail.kind(), ignored -> new ArrayList<>()).add(id(item));
        }
        h.assertTrue(filled > 30, "only " + filled + " filled containers were found");
        h.assertTrue(wrong.isEmpty(), wrong.toString());
        h.assertTrue(without.getOrDefault(Kind.DENIED, List.of()).equals(List.of("minecraft:dragon_egg")), "denied: " + without.get(Kind.DENIED));
        com.mojang.logging.LogUtils.getLogger().info("[UU] without a price: {}", without);
        for (String path : List.of("cell/item_cell_uumatter", "uumatter_bucket", "normal/item_coin", "producer/block_infinite_material_interface",
                "generator/block_creative_generator", "normal/item_debug", "reactor/item_reactor_blackbox", "cell/item_cell_water", "crudeoil_bucket"))
            h.assertTrue(price(h, si(path)) == null && ScannerDetails.forbidden(graph, si(path).getDefaultInstance()) != null, path + " can be copied");
        for (Item item : List.of(Items.HEAVY_CORE, Items.DRAGON_HEAD, Items.TRIAL_SPAWNER, Items.SPAWNER, Items.ELYTRA, Items.MACE, Items.COMMAND_BLOCK))
            h.assertTrue(price(h, item) == null, item + " can be copied");
        h.succeed();
    }

    /** A battery is copied empty: its plain stack counts as a full one. */
    @GameTest(template = "empty")
    public static void aCopyIsNeverCharged(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        int copied = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack form = item.getDefaultInstance(), plain = new ItemStack(item);
            if (energy(plain) < 0 && energy(form) < 0) continue;
            if (UuQuoteBook.quote(server(h), form) != null) {
                copied++;
                if (energy(form) > 0) wrong.add(id(item) + " is copied with " + energy(form) + " EU");
            }
            if (energy(plain) > 0 && UuQuoteBook.quote(server(h), plain) != null) wrong.add(id(item) + " can be copied full");
        }
        h.assertTrue(copied > 20, "only " + copied + " items with energy can be copied");
        h.assertTrue(wrong.isEmpty(), wrong.toString());
        h.succeed();
    }

    /** The EU in an item, or -1 when it holds none at all. */
    private static long energy(ItemStack stack) {
        BatteryEnergy data = stack.isEmpty() ? null : stack.get(CoreDataComponents.BATTERY_ENERGY.get());
        return data == null ? -1 : data.energy();
    }

    /** The late machines cost their EU, 6 mB for each million, on top of what goes in. */
    @GameTest(template = "empty")
    public static void theProtonRodsCostWhatTheyAreMadeOf(GameTestHelper h) {
        double shard = mb(h, "reactor/item_proton_shard"), simple = mb(h, "reactor/item_reactor_proton_simple"), dual = mb(h, "reactor/item_reactor_proton_dual"),
            quad = mb(h, "reactor/item_reactor_proton_quad"), casing = mb(h, "reactor/item_proton_octuple_casing"), octuple = mb(h, "reactor/item_reactor_proton_octuple");
        near(h, "shard", shard, mb(h, "resource/item_plutonium") + MACHINE + 10.85e6 * EU);
        near(h, "rod", simple, shard + mb(h, "normal/item_fuel_rod") + MACHINE);
        h.assertTrue(dual > 2 * simple && quad > 4 * simple && casing > 2 * quad, "rods cost less than their parts: " + simple + " " + dual + " " + quad + " " + casing);
        near(h, "octuple rod", octuple, casing + MACHINE + 1.4756e9 * EU);
        h.succeed();
    }

    /** An item used as an amplifier must not give more UU-matter than it costs, in either fabricator. */
    @GameTest(template = "empty")
    public static void noAmplifierGivesMoreThanItCosts(GameTestHelper h) {
        List<String> wrong = new ArrayList<>(), seen = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            long credit = stack.isEmpty() ? 0 : mio_icif_matter_elc.amplifierCredit(h.getLevel(), stack);
            if (credit <= 0 || price(h, item) == null) continue;
            double worth = Math.max(credit * 5 / 1e6, mio_icif_large_fabricator_scrap_entity.scrapValueOf(h.getLevel(), stack) / 8e5);
            seen.add(id(item) + " " + mb(h, item) + " mB, worth " + worth);
            if (worth >= mb(h, item)) wrong.add(seen.getLast());
        }
        h.assertTrue(seen.size() >= 3, "amplifiers: " + seen);
        h.assertTrue(wrong.isEmpty(), "worth more than they cost: " + wrong);
        // scrap from copies: one of eight items gives one, which saves at most 0.025 mB in the Matter Generator
        // (the EU of a copy, 5,120 for each mB, counts too), and in the Large Matter Fabricator needs more EU than no scrap at all
        double cheapest = UuPricing.graph(server(h)).prices().entrySet().stream().filter(row -> row.getKey().plain() && UuQuoteBook.quote(server(h), row.getKey().stack()) != null)
            .mapToDouble(row -> 1000 * row.getValue()).min().orElseThrow();
        long scrap = mio_icif_large_fabricator_scrap_entity.scrapValueOf(h.getLevel(), si("normal/item_scrap").getDefaultInstance());
        double made = scrap / 8e5, net = made - 8 * cheapest;
        h.assertTrue(8 * cheapest > 0.025 && (net <= 0 || made * 2e5 / net > 1e6), "scrap of copies at " + cheapest + " mB each is worth more than they cost");
        com.mojang.logging.LogUtils.getLogger().info("[UU] the cheapest copy costs {} mB; amplifiers {}", cheapest, seen);
        h.succeed();
    }

    /** The config estimates other mods' items only, and the market does not use such a price. */
    @GameTest(template = "empty", batch = "uu_price_config")
    public static void theConfigIsForOtherModsOnly(GameTestHelper h) {
        var option = Singularity_Iteration_Config.SCANNER_ESTIMATE_OTHER_MODS;
        h.assertTrue(!option.getDefault() && !option.get(), "estimates are on by default");
        UuPricing.rebuild(server(h));   // other tests change recipes without a /reload
        var before = UuPricing.graph(server(h));
        Item other = null;
        for (Item item : BuiltInRegistries.ITEM)
            if (!Set.of("minecraft", Singularity_Iteration.MOD_ID).contains(BuiltInRegistries.ITEM.getKey(item).getNamespace()) && price(h, item) == null
                && ScannerDetails.forbidden(before, item.getDefaultInstance()) == null) { other = item; break; }
        try {
            option.set(true);
            UuPricing.rebuild(server(h));
            if (other != null) h.assertTrue(price(h, other) != null && UuQuoteBook.publishedQuote(server(h), other.getDefaultInstance()) == null
                && ScannerDetails.of(server(h), other.getDefaultInstance()).detail().kind() == Kind.ESTIMATE, id(other) + " with the option on: " + price(h, other));
            for (Item item : List.of(si("producer/block_quantum_modification_station"), si("cell/item_cell_uumatter"), Items.HEAVY_CORE))
                h.assertTrue(price(h, item) == null && ScannerEstimates.formula(item, before.policy(), false) == null, id(item) + " is priced with the option on");
            var now = UuPricing.graph(server(h));
            before.prices().forEach((key, price) -> h.assertTrue(price.equals(now.prices().get(key)), key + " has another price with the option on"));
        } finally {
            option.set(false);
            UuPricing.rebuild(server(h));
        }
        h.assertTrue(UuPricing.graph(server(h)).prices().equals(before.prices()), "the prices are not the same after the option was turned off");
        com.mojang.logging.LogUtils.getLogger().info("[UU] the option was tested with {}", other);
        h.succeed();
    }

    /** What a copy takes in EU grows with the price; the standard rate is 5,120 EU for each mB. */
    @GameTest(template = "empty")
    public static void theEuOfACopyFollowsThePrice(GameTestHelper h) {
        ItemStack bucket = new ItemStack(Items.BUCKET);
        var detail = ScannerDetails.of(server(h), bucket).detail();
        h.assertTrue(detail.copyable() && detail.copyEu() == UuCopyCost.eu(detail.price(), -1) && detail.copyEu() == (long) Math.ceil(detail.price() / 1e-4 - 1e-9) * 512, "bucket: " + detail);
        h.succeed();
    }
}
