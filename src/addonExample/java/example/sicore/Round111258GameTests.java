package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.258: what may not be copied has no UU price (money, creative items, filled containers: a cell of 1000 mB UU-matter
 * cost 100 mB), and an item without a known source has none either (a proton fuel rod cost 100 mB by a formula). Saved
 * Scanner prices from before are priced again, and dropped when there is none any more.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111258GameTests {
    private Round111258GameTests() {}

    private static ItemStack si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return item.getDefaultInstance();
    }

    private static Object price(MinecraftServer server, ItemStack stack) { return call(common("processing.scanner.ScannerPricing"), "price", server, stack); }
    private static double mb(Object price) { return 1000 * ((Number) call(price, "buckets")).doubleValue(); }
    private static boolean never(ItemStack stack) { return (Boolean) call(common("processing.UuNeverReplicated"), "test", stack); }

    /** Of all items there are, none that may not be copied has a price, and no own or vanilla item an estimate by formula. */
    @GameTest(template = "empty", batch = "round111258_all", timeoutTicks = 200)
    public static void noItemThatMayNotBeCopiedHasAPrice(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Object policy = call(common("processing.scanner.ScannerPolicy"), "load", server.getResourceManager());
        Map<?, ?> materials = (Map<?, ?>) call(policy, "materials"), published = (Map<?, ?>) call(UuQuoteBook.class, "publishedPrices", server);
        h.assertTrue(materials.size() >= 20, "base materials: " + materials.size());
        List<String> priced = new ArrayList<>(), guessed = new ArrayList<>();
        int filled = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            Object price = price(server, stack);
            if (FluidUtil.getFluidContained(stack).isPresent()) {
                filled++;
                h.assertTrue(never(stack), id + " holds a fluid but may be copied");
            }
            if (never(stack) && (price != null || UuQuoteBook.quote(server, stack) != null)) priced.add(id);
            if (price != null && "ESTIMATE".equals(call(price, "source").toString()) && !materials.containsKey(item)
                && call(common("processing.scanner.ScannerEstimates"), "materialPeer", item, published) == null) guessed.add(id + " " + mb(price));
        }
        h.assertTrue(filled > 30, "only " + filled + " filled containers were found");
        h.assertTrue(priced.isEmpty(), "have a price: " + priced);
        h.assertTrue(guessed.isEmpty(), "priced by a formula: " + guessed);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111258_all", timeoutTicks = 100)
    public static void theKnownHolesAreClosed(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        for (String path : List.of("cell/item_cell_uumatter", "uumatter_bucket", "normal/item_coin", "producer/block_infinite_material_interface",
                "generator/block_creative_generator", "normal/item_debug", "reactor/item_reactor_blackbox", "cell/item_cell_water", "crudeoil_bucket"))
            h.assertTrue(never(si(path)) && price(server, si(path)) == null && UuQuoteBook.quote(server, si(path)) == null
                && (Boolean) call(common("processing.scanner.ScannerPricing"), "excluded", server, si(path)), path + " can be copied");
        for (String path : List.of("reactor/item_proton_shard", "reactor/item_reactor_proton_simple", "reactor/item_reactor_proton_dual",
                "reactor/item_reactor_proton_quad", "reactor/item_proton_octuple_casing", "reactor/item_reactor_proton_octuple",
                "generator/block_steam_turbine_rotor_netherite", "producer/block_quantum_modification_station", "normal/item_deuterium_cell"))
            h.assertTrue(price(server, si(path)) == null && UuQuoteBook.quote(server, si(path)) == null, path + " has a price without a source: " + price(server, si(path)));
        for (Item item : List.of(Items.HEAVY_CORE, Items.DRAGON_HEAD, Items.TRIAL_SPAWNER, Items.SPAWNER, Items.ELYTRA, Items.NETHERITE_SWORD, Items.MACE))
            h.assertTrue(price(server, new ItemStack(item)) == null, item + " has a price without a source");
        // empty containers are not filled ones
        h.assertTrue(!never(new ItemStack(Items.BUCKET)) && !never(si("cell/item_cell_empty")) && !never(new ItemStack(Items.IRON_INGOT)), "an empty container counts as filled");
        // what is made of base materials keeps its price, not below its dearest part
        for (String[] pair : new String[][]{{"wiring/block_eesu", "normal/item_super_lapotron_crystal"}, {"resource/item_super_iridium_alloy", "resource/item_niobium_titanium_ingot"},
                {"wiring/block_lesu", "normal/item_adv_lithium_battery"}, {"producer/block_laser_defense_tower", "item_tool_laser_miner"},
                {"generator/block_hybrid_solar_panel", "resource/item_sunnarium"}, {"item_tool_electric_rifle", "normal/item_lens"}}) {
            Object whole = price(server, si(pair[0])), part = price(server, si(pair[1]));
            h.assertTrue(whole != null && part != null && mb(whole) > mb(part), pair[0] + " " + whole + ", its part " + pair[1] + " " + part);
        }
        h.assertTrue(price(server, si("resource/item_lithium_dust_small")) == null && price(server, si("resource/item_lithium_dust")) == null, "denied lithium dust can be copied");
        // neutron plates are made of nano superfluid metal
        double nano = 1000 * UuQuoteBook.publishedQuote(server, si("resource/item_nano_living_metal")).buckets();
        h.assertTrue(mb(price(server, si("resource/item_neutron_plate"))) > nano, "a neutron plate costs less than the metal in it");
        h.succeed();
    }

    /** The config brings the formula back for other mods' items only. */
    @GameTest(template = "empty", batch = "round111258_config", timeoutTicks = 100)
    public static void theConfigIsForOtherModsOnly(GameTestHelper h) throws ReflectiveOperationException {
        MinecraftServer server = h.getLevel().getServer();
        var option = (ModConfigSpec.BooleanValue) common("Singularity_Iteration_Config").getField("SCANNER_ESTIMATE_OTHER_MODS").get(null);
        h.assertTrue(!option.getDefault() && !option.get(), "estimates are on by default");
        Item other = null;
        for (Item item : BuiltInRegistries.ITEM) {
            String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
            if (!namespace.equals("minecraft") && !namespace.equals("mio_icif") && !never(item.getDefaultInstance())) { other = item; break; }
        }
        Object policy = call(common("processing.scanner.ScannerPolicy"), "load", server.getResourceManager());
        Class<?> estimates = common("processing.scanner.ScannerEstimates");
        Map<?, ?> published = (Map<?, ?>) call(UuQuoteBook.class, "publishedPrices", server);
        if (other != null) h.assertTrue(price(server, other.getDefaultInstance()) == null, other + " is priced with the option off");
        try {
            option.set(true);
            if (other != null) h.assertTrue(price(server, other.getDefaultInstance()) != null, other + " is not priced with the option on");
            for (ItemStack stack : List.of(si("reactor/item_proton_shard"), si("cell/item_cell_uumatter"), new ItemStack(Items.HEAVY_CORE)))
                h.assertTrue(price(server, stack) == null && call(estimates, "estimate", stack.getItem(), policy, published, false) == null,
                    stack + " is priced with the option on");
        } finally {
            option.set(false);
        }
        h.assertTrue(price(server, si("reactor/item_proton_shard")) == null, "after the option was turned off");
        com.mojang.logging.LogUtils.getLogger().info("[UU Scanner] the option was tested with {}", other);
        h.succeed();
    }

    private static CompoundTag saved(String item, double buckets, String source) {
        CompoundTag tag = new CompoundTag();
        tag.putString("item", item);
        tag.putDouble("buckets", buckets);
        tag.putString("source", source);
        return tag;
    }

    /** A save of 0.1.11.257: the holes are gone, the prices that stay are worked out again, and only those can be copied. */
    @GameTest(template = "empty", batch = "round111258_save", timeoutTicks = 100)
    public static void oldSavesLoseTheirHoles(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var registries = h.getLevel().registryAccess();
        Class<?> type = common("processing.scanner.ScannedPrices");
        ListTag prices = new ListTag();
        for (String id : List.of("mio_icif:cell/item_cell_uumatter", "mio_icif:reactor/item_reactor_proton_simple", "mio_icif:normal/item_coin", "minecraft:heavy_core"))
            prices.add(saved(id, 0.1, "estimate"));
        prices.add(saved("mio_icif:reactor/item_reactor_proton_dual", 0.2, "recipe"));
        prices.add(saved("mio_icif:wiring/block_eesu", 0.001, "recipe"));
        prices.add(saved("gone_mod:thing", 0.1, "estimate"));
        CompoundTag tag = new CompoundTag();
        tag.put("prices", prices);
        tag.putInt("version", 2);
        Object real = call(type, "get", server);
        try {
            Object data = call(type, "load", tag, registries);
            h.assertTrue((int) call(data, "version") == 2 && (int) call(data, "size") == 7, "read: " + call(data, "size"));
            h.assertTrue((int) call(data, "publish", server) == 1, "more than the EESU can be copied");
            h.assertTrue((int) call(data, "size") == 2 && (int) call(data, "version") == 3, "left (the EESU and the item of an absent mod): " + call(data, "size"));
            for (String path : List.of("cell/item_cell_uumatter", "reactor/item_reactor_proton_simple", "reactor/item_reactor_proton_dual", "normal/item_coin"))
                h.assertTrue(UuQuoteBook.quote(server, si(path)) == null, path + " still has its old price");
            h.assertTrue(UuQuoteBook.quote(server, si("wiring/block_eesu")).buckets() * 1000 == mb(price(server, si("wiring/block_eesu"))), "the EESU keeps its old price");
            // also in a save of this version (after a data pack or config change)
            CompoundTag now = new CompoundTag();
            now.put("prices", prices.copy());
            now.putInt("version", 3);
            Object current = call(type, "load", now, registries);
            h.assertTrue((int) call(current, "publish", server) == 1 && UuQuoteBook.quote(server, si("cell/item_cell_uumatter")) == null
                && (int) call(current, "size") == 7, "a price that does not count any more is used, or lost");
        } finally {
            call(real, "publish", server);
        }
        h.succeed();
    }

    /** The real machines: the scanner refuses, and an old crystal does nothing in the replicator. */
    @GameTest(template = "empty", batch = "round111258_machines", timeoutTicks = 200)
    public static void theMachinesRefuseAUuMatterCell(GameTestHelper h) {
        BlockPos scannerAt = new BlockPos(1, 1, 1), replicatorAt = new BlockPos(3, 1, 1);
        h.setBlock(scannerAt, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_scanner_elc")));
        h.setBlock(replicatorAt, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_replicator_elc")));
        BlockEntity scanner = h.getBlockEntity(scannerAt), replicator = h.getBlockEntity(replicatorAt);
        IItemHandlerModifiable scanned = (IItemHandlerModifiable) call(scanner, "getItemHandler"), copied = (IItemHandlerModifiable) call(replicator, "getItemHandler");
        ItemStack cell = si("cell/item_cell_uumatter"), crystal = si("resource/item_crystal_memory");
        h.assertTrue(scanned.insertItem(0, cell.copy(), false).isEmpty(), "the scanner did not take the cell");
        h.assertTrue((Boolean) call(crystal.getItem(), "tryStoreData", crystal, cell, 0.1, 844_800L), "the crystal refused the cell");
        copied.setStackInSlot(2, crystal);
        FluidTank tank = (FluidTank) call(replicator, "getUuMatterTank");
        tank.fill(new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "uumatter")), 1000), IFluidHandler.FluidAction.EXECUTE);
        call(replicator, "generateOnce");
        h.onEachTick(() -> {
            call(call(scanner, "getEnergyStorageInternal"), "setStored", 100_000L);
            call(call(replicator, "getEnergyStorageInternal"), "setStored", 1_000_000L);
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(call(scanner, "getScanState").toString().equals("FAILED") && (int) call(scanner, "getPercentageDone") == 0, "scan: " + call(scanner, "getScanState"));
            h.assertTrue(((net.minecraft.world.inventory.ContainerData) call(scanner, "getContainerData")).get(15) == 3, "the screen does not say that it is excluded");
            h.assertTrue(tank.getFluidAmount() == 1000 && (Double) call(replicator, "getProcessedUuBuckets") == 0 && copied.getStackInSlot(3).isEmpty(), "the replicator copies the cell");
            h.assertTrue(scanned.getStackInSlot(0).is(cell.getItem()), "the cell is gone");
            scanned.setStackInSlot(0, ItemStack.EMPTY);
            h.assertTrue(scanned.insertItem(0, si("reactor/item_proton_shard"), false).isEmpty(), "the scanner did not take the shard");
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(call(scanner, "getScanState").toString().equals("FAILED")
                && ((net.minecraft.world.inventory.ContainerData) call(scanner, "getContainerData")).get(15) == 4, "the screen does not say that there is no price source");
            h.succeed();
        });
    }
}
