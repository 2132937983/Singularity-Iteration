package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex.Key;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Choice;
import com.miophas.singularity_iteration.core.runtime.uu.UuRecipeSolver.Rule;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import io.netty.buffer.Unpooled;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * 0.1.11.260: the Scanner tells what a price is made of, from the recipes the solver chose; the parts add up to the price.
 * The pattern storage and the crystals tell the price of the scan from the one the Replicator takes.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111260GameTests {
    private Round111260GameTests() {}

    private static ItemStack si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return item.getDefaultInstance();
    }

    private static Object view(MinecraftServer server, Object itemOrKey) { return call(common("processing.scanner.ScannerDetails"), "of", server, itemOrKey); }

    private static Object detail(Object view) { return call(view, "detail"); }

    private static String kind(Object detail) { return call(detail, "kind").toString(); }

    private static double number(Object detail, String name) { return ((Number) call(detail, name)).doubleValue(); }

    private static List<?> rows(Object detail) { return (List<?>) call(detail, "rows"); }

    @SuppressWarnings("unchecked")
    private static List<Key> keys(Object view) { return (List<Key>) call(view, "keys"); }

    private static String name(Object detail) { return ((Component) call(call(detail, "target"), "name")).getString(); }

    private static void near(GameTestHelper h, String what, double value, double expected) {
        h.assertTrue(Math.abs(value - expected) <= 1e-9 * Math.max(1e-9, Math.abs(expected)), what + ": " + value + ", expected " + expected);
    }

    /** All priced items and all that they are made of: the parts of each level add up, and each part is what its own level costs. */
    @GameTest(template = "empty", batch = "round111260_detail", timeoutTicks = 400)
    public static void thePartsAddUpToThePrice(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Set<Key> seen = new HashSet<>();
        ArrayDeque<Object> queue = new ArrayDeque<>();
        TreeMap<String, Integer> kinds = new TreeMap<>();
        List<String> wrong = new ArrayList<>(), stale = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            if (!stack.isEmpty()) queue.add(view(server, stack));
        }
        while (!queue.isEmpty()) {
            Object view = queue.remove(), detail = detail(view);
            kinds.merge(kind(detail), 1, Integer::sum);
            boolean priced = (Boolean) call(call(detail, "kind"), "priced");
            if (priced != number(detail, "price") > 0) wrong.add(name(detail) + " " + kind(detail) + " " + number(detail, "price"));
            if (rows(detail).size() != keys(view).size()) wrong.add(name(detail) + ": rows without a key");
            for (int i = 0; i < keys(view).size(); i++) {
                Key key = keys(view).get(i);
                Object row = rows(detail).get(i), next = view(server, key);
                if (priced && !(Boolean) call(row, "returns")) {
                    double each = number(row, "cost") / number(row, "count"), now = number(detail(next), "price");
                    if (Math.abs(each - now) > 1e-9 * now) stale.add(name(detail) + " <- " + name(detail(next)) + " " + each + " / " + now);
                }
                if (seen.add(key)) queue.add(next);
            }
            if (!priced || rows(detail).isEmpty()) continue;
            double each = number(detail, "total") / number(detail, "outputs"),
                expected = kind(detail).equals("MINIMUM") ? number(detail, "recipeCost") : number(detail, "calculated") > 0 ? number(detail, "calculated") : number(detail, "price");
            if (Math.abs(each - expected) > 1e-9 * expected || each > number(detail, "price") * (1 + 1e-9) && number(detail, "calculated") == 0)
                wrong.add(name(detail) + " " + kind(detail) + ": " + each + " of " + expected);
            if (number(detail, "fee") <= 0 || number(detail, "euCost") < 0) wrong.add(name(detail) + ": fee " + number(detail, "fee"));
        }
        com.mojang.logging.LogUtils.getLogger().info("[UU Scanner] details {}, {} levels below; parts of another price: {}", kinds, seen.size(), stale);
        h.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.subList(0, Math.min(8, wrong.size())));
        h.assertTrue(stale.isEmpty(), stale.size() + " parts cost something else than their own level: " + stale.subList(0, Math.min(8, stale.size())));
        h.assertTrue(kinds.getOrDefault("RECIPE", 0) > 300 && kinds.getOrDefault("FIXED", 0) > 300, "details: " + kinds);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111260_detail", timeoutTicks = 100)
    public static void theLevelsTellWhatIsInAPrice(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Object rod = view(server, si("reactor/item_reactor_proton_simple")), shard = view(server, keys(rod).get(1));
        h.assertTrue(kind(detail(rod)).equals("RECIPE") && rows(detail(rod)).size() == 2, "rod: " + detail(rod));
        if (!name(detail(shard)).equals(si("reactor/item_proton_shard").getHoverName().getString())) shard = view(server, keys(rod).getFirst());
        near(h, "shard EU", number(detail(shard), "eu"), 15_500_000);
        near(h, "shard EU cost", number(detail(shard), "euCost"), 0.093);
        near(h, "shard fee", number(detail(shard), "fee"), 0.00014);
        h.assertTrue(kind(detail(view(server, keys(shard).getFirst()))).equals("FIXED"), "plutonium: " + detail(view(server, keys(shard).getFirst())));
        double price = number(detail(rod), "price");
        near(h, "EU of a copy", number(detail(rod), "copyEu"), Math.ceil(price / 1e-4) * 512);
        // a minimum above the cost of the recipe
        Object circuit = detail(view(server, si("normal/item_super_circuit")));
        h.assertTrue(kind(circuit).equals("MINIMUM") && number(circuit, "recipeCost") > 0.8 && number(circuit, "recipeCost") < 0.9 && rows(circuit).size() == 1, "circuit: " + circuit);
        near(h, "circuit", number(circuit, "price"), 1.824);
        // several made at once
        h.assertTrue(number(detail(view(server, si("fusion/block_fusion_blanket"))), "outputs") == 8, "blanket: " + detail(view(server, si("fusion/block_fusion_blanket"))));
        // an input that cannot be copied
        Object eesu = view(server, si("wiring/block_eesu"));
        Object mfsu = keys(eesu).stream().filter(key -> key.itemId().endsWith("block_mfsu")).map(key -> detail(view(server, key))).findFirst().orElseThrow();
        h.assertTrue(kind(mfsu).equals("RECIPE") && !(Boolean) call(mfsu, "copyable") && number(mfsu, "copyEu") == 0, "MFSU: " + mfsu);
        // fluids
        Object lava = detail(view(server, call(common("processing.UuMachineRecipes"), "fluid", net.minecraft.world.level.material.Fluids.LAVA)));
        h.assertTrue(kind(lava).equals("FLUID") && (Boolean) call(call(lava, "target"), "isFluid"), "lava: " + lava);
        near(h, "lava", number(lava, "price"), 0.1);
        h.succeed();
    }

    /** An item without a price never looks free: it tells the reason. */
    @GameTest(template = "empty", batch = "round111260_detail", timeoutTicks = 100)
    public static void itemsWithoutAPriceTellWhy(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Object[][] expected = {{"generator/block_steam_turbine_rotor_netherite", "UNREADABLE"}, {"cell/item_cell_uumatter", "HOLDS_FLUID"},
            {"wiring/block_mfsu", "DENIED"}};
        for (Object[] row : expected) {
            Object detail = detail(view(server, si((String) row[0])));
            h.assertTrue(kind(detail).equals(row[1]) && number(detail, "price") == 0 && !(Boolean) call(detail, "copyable"), row[0] + ": " + detail);
        }
        Component maker = (Component) call(detail(view(server, si("generator/block_steam_turbine_rotor_netherite"))), "maker");
        h.assertTrue(maker.getContents() instanceof TranslatableContents text && text.getKey().equals("block.minecraft.smithing_table"), "maker: " + maker);
        h.assertTrue(kind(detail(view(server, new ItemStack(Items.COMMAND_BLOCK)))).equals("EXCLUDED"), "command block: " + detail(view(server, new ItemStack(Items.COMMAND_BLOCK))));
        h.succeed();
    }

    /** Raw titanium and its block are made from each other: that must not raise the written price. */
    @GameTest(template = "empty", batch = "round111260_detail", timeoutTicks = 100)
    public static void aMinimumDoesNotRaiseItself(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Object policy = call(common("processing.scanner.ScannerPolicy"), "load", server.getResourceManager());
        int checked = 0;
        for (Map.Entry<?, ?> row : ((Map<?, ?>) call(policy, "materials")).entrySet()) {
            Item item = (Item) row.getKey();
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            if (!id.contains("raw_titanium") && !id.contains("raw_niobium") && !id.contains("titanium_raw") && !id.contains("niobium_raw")) continue;
            checked++;
            Object detail = detail(view(server, item.getDefaultInstance()));
            if (kind(detail).equals("MINIMUM")) near(h, id, number(detail, "price"), (Double) row.getValue());
            else com.mojang.logging.LogUtils.getLogger().info("[UU Scanner] {} {}", id, detail);
        }
        h.assertTrue(checked > 0, "no raw titanium or niobium among the written prices");
        h.succeed();
    }

    /** The solver keeps the choices it made, also what a container gives back. */
    @GameTest(template = "empty", batch = "round111260_detail", timeoutTicks = 100)
    public static void theSolverKeepsItsRoutes(GameTestHelper h) {
        var dear = new Rule<>("dear", "out", 1, List.of(List.of(new Choice<>("a", (String) null))), 10);
        var cheap = new Rule<>("cheap", "out", 2, List.of(List.of(new Choice<>("a", (String) null), new Choice<>("b", (String) null)),
            List.of(new Choice<>("full", "empty"))), 1.5, 40);
        var solution = new UuRecipeSolver<String>(16, 1000).solve(Map.of("a", 5.0, "b", 3.0, "full", 7.0, "empty", 2.0), Set.of(), List.of(dear, cheap));
        var route = solution.routes().get("out");
        h.assertTrue(route != null && route.rule() == cheap && route.rule().eu() == 40 && solution.routes().size() == 1, "routes: " + solution.routes());
        h.assertTrue(route.parts().getFirst().choice().consumed().equals("b") && route.parts().getLast().choice().returned().equals("empty")
            && route.parts().getLast().amount() == 5, "parts: " + route.parts());
        h.assertTrue(route.cost() == solution.values().get("out") && route.cost() == 4.75, "cost: " + route.cost());
        h.succeed();
    }

    /** The open Scanner: the price is there at once and for nothing, rows open, late clicks do nothing, a saved price is named. */
    @GameTest(template = "empty", batch = "round111260_menu", timeoutTicks = 200)
    @SuppressWarnings("unchecked")
    public static void theScannerShowsAndOpensPrices(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_scanner_elc")));
        BlockEntity scanner = h.getBlockEntity(at);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.moveTo(h.absolutePos(at).getCenter().add(0, 1, 0));
        AbstractContainerMenu menu = ((MenuProvider) scanner).createMenu(7, player.getInventory(), player);
        player.containerMenu = menu;
        call(call(scanner, "getEnergyStorageInternal"), "setStored", 100_000L);
        var slots = (IItemHandlerModifiable) call(scanner, "getItemHandler");
        ItemStack eesu = si("wiring/block_eesu");
        menu.broadcastChanges();
        h.assertTrue(call(menu, "detail") == null, "a price without an item");
        h.assertTrue(slots.insertItem(0, eesu.copy(), false).isEmpty(), "the scanner did not take the item");
        menu.broadcastChanges();
        Object root = call(menu, "detail");
        h.assertTrue(root != null && number(root, "price") > 50 && rows(root).size() == 4, "at once: " + root);
        // what is sent comes back the same
        var codec = (StreamCodec<RegistryFriendlyByteBuf, Object>) field(common("processing.scanner.ScannerDetail"), "CODEC");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess(), ConnectionType.NEOFORGE);
        codec.encode(buf, root);
        int bytes = buf.readableBytes();
        Object read = codec.decode(buf);
        h.assertTrue(buf.readableBytes() == 0 && number(read, "price") == number(root, "price") && rows(read).size() == 4 && name(read).equals(name(root))
            && number(read, "total") == number(root, "total") && bytes < 1024, bytes + " bytes: " + read);
        h.runAfterDelay(20, () -> {
            menu.broadcastChanges();
            h.assertTrue(slots.getStackInSlot(0).is(eesu.getItem()) && ((Number) call(call(scanner, "getEnergyStorageInternal"), "getAmount")).longValue() == 100_000L
                && call(scanner, "getScanState").toString().equals("NO_STORAGE"), "looking was not free: " + call(scanner, "getScanState"));
            int old = (int) call(menu, "rowButton", 0);
            h.assertTrue(menu.clickMenuButton(player, old) && (int) call(menu, "depth") == 1, "the row did not open");
            Object first = call(menu, "detail");
            h.assertTrue(!name(first).equals(name(root)) && !menu.clickMenuButton(player, old) && call(menu, "detail") == first, "a late click opened a row");
            for (int bad : new int[]{3, 999, -1, Integer.MIN_VALUE, Integer.MAX_VALUE, (int) call(menu, "rowButton", rows(first).size())})
                h.assertTrue(!menu.clickMenuButton(player, bad), "button " + bad);
            menu.broadcastChanges();
            h.assertTrue((int) call(menu, "depth") == 1, "the level closed by itself");
            h.assertTrue(menu.clickMenuButton(player, 2) && (int) call(menu, "depth") == 0 && !menu.clickMenuButton(player, 2), "back");
            near(h, "back to the item", number(call(menu, "detail"), "price"), number(root, "price"));
            // another item closes the levels
            menu.clickMenuButton(player, (int) call(menu, "rowButton", 0));
            slots.setStackInSlot(0, ItemStack.EMPTY);
            slots.insertItem(0, si("cell/item_cell_uumatter"), false);
            menu.broadcastChanges();
            h.assertTrue((int) call(menu, "depth") == 0 && kind(call(menu, "detail")).equals("HOLDS_FLUID"), "the cell: " + call(menu, "detail"));
            slots.setStackInSlot(0, ItemStack.EMPTY);
            // a saved price that differs from the recipes: what the Replicator takes is the price
            ItemStack circuit = si("normal/item_super_circuit");
            h.assertTrue(UuQuoteBook.registerScanned(server, circuit, 0.1), "the old price was refused");
            try {
                slots.insertItem(0, circuit.copy(), false);
                menu.broadcastChanges();
                Object saved = call(menu, "detail");
                near(h, "the saved price", number(saved, "price"), 0.1);
                near(h, "the price now", number(saved, "calculated"), 1.824);
                near(h, "EU of a copy", number(saved, "copyEu"), 512_000);
            } finally {
                UuQuoteBook.forgetScanned(server, circuit);
                slots.setStackInSlot(0, ItemStack.EMPTY);
                player.containerMenu = player.inventoryMenu;
            }
            h.succeed();
        });
    }

    private static Object field(Class<?> type, String name) {
        try {
            return type.getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    /** A fraction as the menus send it. */
    private static double bits(Object sent) { return Double.longBitsToDouble((Long) sent); }

    /** A pattern keeps the price it was saved with; the screen gets the one the Replicator takes, and none when there is none. */
    @GameTest(template = "empty", batch = "round111260_menu", timeoutTicks = 100)
    public static void thePatternStorageShowsThePriceNow(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_pattern_storage")));
        BlockEntity storage = h.getBlockEntity(at);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        AbstractContainerMenu menu = ((MenuProvider) storage).createMenu(7, player.getInventory(), player);
        ItemStack gold = new ItemStack(Items.GOLD_INGOT), rotor = si("generator/block_steam_turbine_rotor_netherite");
        h.runAfterDelay(2, () -> {
            call(call(storage, "getEnergyStorageInternal"), "setStored", 10_000L);
            double now = UuQuoteBook.quote(server, gold).buckets();
            h.assertTrue((Boolean) call(storage, "storePattern", new UuScanResult(gold, 0.5, 844_800L)), "gold was not stored");
            menu.broadcastChanges();
            near(h, "the price", bits(call(menu, "getPrice")), now);
            near(h, "the EU", ((Number) call(menu, "getCopyEu")).doubleValue(), Math.ceil(now / 1e-4) * 512);
            h.assertTrue((Boolean) call(storage, "storePattern", new UuScanResult(rotor, 0.1, 844_800L)), "the rotor was not stored");
            call(storage, "nextPattern");
            menu.broadcastChanges();
            h.assertTrue(bits(call(menu, "getPrice")) == 0 && ((Number) call(menu, "getCopyEu")).longValue() == 0
                && bits(call(menu, "getCurrentUuCost")) == 0.1 && (int) call(menu, "getMaxIndex") == 2, "the rotor: " + bits(call(menu, "getPrice")));
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111260_menu", timeoutTicks = 100)
    public static void numbersAndCrystalsAreClear(GameTestHelper h) {
        Class<?> cost = common("processing.UuCopyCost"), format = common("processing.UuFormat");
        h.assertTrue((long) call(cost, "eu", 0.1, -1L) == 512_000L && (long) call(cost, "seconds", 0.1) == 50L, "100 mB: " + call(cost, "eu", 0.1, -1L));
        // an EU cost of a replication list is spread over the steps, at most 8192 a step
        h.assertTrue((long) call(cost, "stepEu", 0.1, 1_000_000L) == 1000L && (long) call(cost, "stepEu", 0.1, 1_000_000_000L) == 8192L
            && (long) call(cost, "eu", 0.0, -1L) == 0L, "listed EU");
        Object[][] mb = {{0.40176299, "401.8"}, {1.824, "1824"}, {0.00076303, "0.76"}, {80.98122, "80,981"}, {1e-9, "<0.01"}, {0.1, "100"}, {0.0158071, "15.8"}};
        for (Object[] row : mb) h.assertTrue(call(format, "mb", row[0]).equals(row[1]), row[0] + " as " + call(format, "mb", row[0]));
        Object[][] eu = {{2_057_216L, "2.06M"}, {844_800L, "844.8k"}, {2_108_000_000L, "2.11G"}, {800L, "800"}, {15_500_000L, "15.5M"}, {999_999L, "1M"}, {100_000L, "100k"}};
        for (Object[] row : eu) h.assertTrue(call(format, "eu", row[0]).equals(row[1]), row[0] + " as " + call(format, "eu", row[0]));
        ItemStack crystal = si("resource/item_crystal_memory");
        h.assertTrue((Boolean) call(crystal.getItem(), "tryStoreData", crystal, new ItemStack(Items.GOLD_INGOT), 0.1, 844_800L), "the crystal refused the gold");
        List<String> lines = new ArrayList<>();
        for (Component line : crystal.getTooltipLines(Item.TooltipContext.of(h.getLevel()), null, TooltipFlag.NORMAL))
            if (line.getContents() instanceof TranslatableContents text) lines.add(text.getKey().replace("tooltip.mio_icif.memory.", "") + List.of(text.getArgs()));
        h.assertTrue(lines.contains("scan_price[100]") && lines.contains("scan_energy[844,800]") && lines.contains("current_price[]"), "the crystal: " + lines);
        h.succeed();
    }
}
