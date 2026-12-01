package example.sicore;

import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** 0.1.11.253 (miner overhaul K3): what the new screens show, the ores that can be chosen one by one, and the holes filled with cobblestone. */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111253GameTests {
    private Round111253GameTests() {}

    /** Blocks (absolute) where nothing may be placed. */
    private static final Set<BlockPos> NO_PLACING = ConcurrentHashMap.newKeySet();

    static {
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, e -> { if (NO_PLACING.contains(e.getPos())) e.setCanceled(true); });
    }

    private static Object call(Object target, String name, Object... args) { return ArmoryServiceGameTests.call(target, name, args); }
    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }
    private static ItemStack item(String path, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)), count);
    }

    private static ItemStack charged(String path) {
        ItemStack tool = item(path, 1);
        var api = MioIcifAPI.instance().getItemAPI();
        for (int i = 0; i < 10_000 && api.getElectricToolStored(tool) < api.getElectricToolMaxEnergy(tool); i++)
            if (api.chargeElectricTool(tool, 1_000_000, false) <= 0) break;
        return tool;
    }

    private static void insert(GameTestHelper h, BlockEntity machine, int slot, ItemStack stack) {
        h.assertTrue(((IItemHandler) call(machine, "getItemHandler")).insertItem(slot, stack, false).isEmpty(), "slot " + slot + " does not take " + stack);
    }

    private static void power(BlockEntity machine) {
        var energy = ((AbstractEnergyBlockEntity) machine).getEnergyStorageInternal();
        energy.setStored(energy.getCapacity());
    }

    /** A default method of the interface, which {@link #call} does not find. */
    private static int[] readings(BlockEntity miner) {
        try {
            return (int[]) Round33GameTests.common("blockentity.producer.MinerStateProvider").getMethod("readings").invoke(miner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static String state(BlockEntity machine) { return ((Enum<?>) call(machine, "minerState")).name(); }

    /** The place of a block in the list of ores, or -1. */
    private static int ore(BlockEntity miner, Block... icons) {
        int[] data = (int[]) call(miner, "oreData");
        for (int i = 0; 2 * i < data.length; i++)
            for (Block icon : icons) if ((data[2 * i] & ~(1 << 30)) == BuiltInRegistries.BLOCK.getId(icon) + 1) return i;
        return -1;
    }

    private static int oreCount(BlockEntity miner, Block... icons) {
        int i = ore(miner, icons);
        return i < 0 ? 0 : ((int[]) call(miner, "oreData"))[2 * i + 1];
    }

    private static boolean oreOff(BlockEntity miner, Block... icons) {
        return (((int[]) call(miner, "oreData"))[2 * ore(miner, icons)] & 1 << 30) != 0;
    }

    private static final Block[] QUARTZ = {Blocks.NETHER_QUARTZ_ORE}, DEBRIS = {Blocks.ANCIENT_DEBRIS}, GOLD = {Blocks.NETHER_GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE};

    /** An advanced miner over stone; only these three kinds of ore are taken (the range is larger than the test, so all others are off in its data). */
    private static BlockEntity advanced(GameTestHelper h) {
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 4; y++) h.setBlock(x, y, z, Blocks.STONE);
        for (int x = 2; x <= 5; x++) h.setBlock(x, 3, 4, Blocks.NETHER_QUARTZ_ORE);
        for (int x = 2; x <= 4; x++) h.setBlock(x, 2, 4, Blocks.ANCIENT_DEBRIS);
        h.setBlock(6, 2, 6, Blocks.NETHER_GOLD_ORE);
        h.setBlock(6, 3, 6, Blocks.DEEPSLATE_GOLD_ORE);
        BlockPos at = new BlockPos(4, 5, 4);
        h.setBlock(at.above(), Blocks.BARREL);
        h.setBlock(at, block("producer/block_advanced_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        // the filters keep it from the ores of the tests beside this one
        int slot = 0;
        for (Block only : new Block[]{Blocks.NETHER_QUARTZ_ORE, Blocks.ANCIENT_DEBRIS, Blocks.NETHER_GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE})
            call(miner, "setFilterStack", slot++, new ItemStack(only));
        call(miner, "setWhitelistMode", true);
        insert(h, miner, 1, charged("item_tool_od_scanner"));
        h.onEachTick(() -> power(miner));
        return miner;
    }

    /** The scan counts each kind of ore, stone and deepslate together; the counts go down; a reload keeps the list, the picture and the choices. */
    @GameTest(batch = "round111253_ores", template = "reactor_loop", timeoutTicks = 600)
    public static void theScanCountsTheOresAndAChoiceLeavesThem(GameTestHelper h) {
        BlockEntity miner = advanced(h);
        call(miner, "setFillHoles", true);
        var registries = h.getLevel().registryAccess();
        int[] most = new int[3];
        h.onEachTick(() -> {
            most[0] = Math.max(most[0], oreCount(miner, QUARTZ));
            most[1] = Math.max(most[1], oreCount(miner, DEBRIS));
            most[2] = Math.max(most[2], oreCount(miner, GOLD));
        });
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("DONE") && oreCount(miner, QUARTZ) == 0, "state " + state(miner)))
            .thenExecute(() -> {
                h.assertTrue(most[0] >= 4 && most[1] >= 3 && most[2] >= 2, "counted " + Arrays.toString(most));
                int[] readings = readings(miner);
                h.assertTrue(readings.length == 16 && readings[0] == ((Enum<?>) call(miner, "minerState")).ordinal() && readings[10] == 0
                    && readings[11] == h.absolutePos(new BlockPos(4, 4, 4)).getY() && readings[12] == 24 && readings[13] == 24, "readings " + Arrays.toString(readings));
                h.assertTrue(Arrays.stream((int[]) call(miner, "mapData")).anyMatch(v -> v != 0), "the picture is empty");
                CompoundTag saved = miner.saveWithFullMetadata(registries);
                int[] ores = (int[]) call(miner, "oreData"), map = (int[]) call(miner, "mapData");
                miner.loadWithComponents(saved, registries);
                h.assertTrue(Arrays.equals(ores, (int[]) call(miner, "oreData")) && Arrays.equals(map, (int[]) call(miner, "mapData"))
                    && (boolean) call(miner, "isFillHoles"), "lost in a reload: " + Arrays.toString(ores) + " -> " + Arrays.toString((int[]) call(miner, "oreData"))
                    + ", picture " + Arrays.mismatch(map, (int[]) call(miner, "mapData")) + ", " + saved.getLong("tipPos") + " " + BlockPos.of(saved.getLong("tipPos")));
                // the whitelist decides alone
                int quartz = ore(miner, QUARTZ);
                call(miner, "handleButtonClick", 10 + quartz);
                h.assertTrue(!oreOff(miner, QUARTZ) && state(miner).equals("DONE"), "chosen in the whitelist mode");
                // outside of it a click leaves the ore and scans again
                for (int i = 0; i < 4; i++) call(miner, "setFilterStack", i, ItemStack.EMPTY);
                call(miner, "setWhitelistMode", false);
                call(miner, "handleButtonClick", 10 + quartz);
                h.assertTrue(oreOff(miner, QUARTZ) && (int) call(miner, "remainingBlocks") == -1, "a click leaves the ore and forgets the scan");
                CompoundTag off = miner.saveWithFullMetadata(registries);
                miner.loadWithComponents(off, registries);
                h.assertTrue(off.getList("scex_ores_off", 8).size() == 1 && off.getBoolean("scex_fill_holes"), "the choice is not saved: " + off);
                ((IItemHandler) call(miner, "getItemHandler")).extractItem(1, 1, false);   // ends here: it would mine the tests beside this one
            })
            .thenSucceed();
    }

    /** With the switch on, cobblestone from the barrel goes into the holes; where it may not be placed it goes back; without any, mining goes on. */
    @GameTest(batch = "round111253_fill", template = "reactor_loop", timeoutTicks = 600)
    public static void holesAreFilledFromTheContainer(GameTestHelper h) {
        BlockEntity miner = advanced(h);
        Container barrel = h.getBlockEntity(new BlockPos(4, 6, 4));
        barrel.setItem(26, new ItemStack(Items.COBBLED_DEEPSLATE, 5));
        call(miner, "setFillHoles", true);
        BlockPos forbidden = new BlockPos(2, 3, 4);
        NO_PLACING.add(h.absolutePos(forbidden));
        h.succeedWhen(() -> {
            h.assertTrue(state(miner).equals("DONE"), "state " + state(miner));
            int filled = 0, holes = 0;
            for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 2; y <= 3; y++) {
                var found = h.getBlockState(new BlockPos(x, y, z));
                if (found.is(Blocks.COBBLED_DEEPSLATE)) filled++; else if (found.isAir()) holes++;
            }
            h.assertTrue(filled == 5 && holes == 4, filled + " filled, " + holes + " holes");
            h.assertTrue(h.getBlockState(forbidden).isAir(), "placed where it may not: " + h.getBlockState(forbidden));
            int left = 0;
            for (int i = 0; i < barrel.getContainerSize(); i++) if (barrel.getItem(i).is(Items.COBBLED_DEEPSLATE)) left += barrel.getItem(i).getCount();
            h.assertTrue(left == 0, left + " cobbled deepslate left or doubled");
        });
    }

    /** A miner sends the layer it mines and how many ores are left in it. */
    @GameTest(batch = "round111253_layer", template = "reactor_loop", timeoutTicks = 400)
    public static void theMinerShowsItsLayer(GameTestHelper h) {
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 4; y++) h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : Blocks.STONE);
        h.setBlock(1, 4, 1, Blocks.COAL_ORE);   // the first, gone in the step that looks at the layer
        h.setBlock(2, 4, 3, Blocks.IRON_ORE);
        h.setBlock(6, 4, 5, Blocks.GOLD_ORE);
        BlockPos at = new BlockPos(4, 5, 4);
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        h.assertTrue((int) call(miner, "remainingBlocks") == -1, "without a pipe: " + call(miner, "remainingBlocks"));
        insert(h, miner, 18, item("produce/block_mining_pipe", 16));
        insert(h, miner, 19, charged("item_tool_od_scanner"));
        insert(h, miner, 17, charged("item_tool_iron_driller"));
        h.onEachTick(() -> power(miner));
        h.startSequence()
            .thenWaitUntil(() -> {
                int[] data = (int[]) call(miner, "layerData");
                Set<Integer> kinds = Set.of(BuiltInRegistries.BLOCK.getId(Blocks.IRON_ORE) + 1, BuiltInRegistries.BLOCK.getId(Blocks.GOLD_ORE) + 1);
                h.assertTrue(kinds.contains(data[0]) && kinds.contains(data[1]) && data[2] == 0, "kinds " + data[0] + " " + data[1] + " " + data[2]);
                int[][] cells = {{-2, -1}, {2, 1}};
                for (int[] cell : cells) {
                    int i = (cell[1] + 9) * 19 + cell[0] + 9, kind = data[15 + i / 8] >>> 4 * (i % 8) & 15;
                    h.assertTrue(kind == 1 || kind == 2, "nothing at " + Arrays.toString(cell));
                }
                h.assertTrue((int) call(miner, "remainingBlocks") == 2, "left in the layer: " + call(miner, "remainingBlocks"));
            })
            .thenWaitUntil(() -> {
                h.assertTrue(state(miner).equals("DONE"), "state " + state(miner));
                h.assertTrue((int) call(miner, "remainingBlocks") == 0 && Arrays.stream((int[]) call(miner, "layerData")).allMatch(v -> v == 0), "ores left at the end");
            })
            .thenSucceed();
    }

    /** All new texts in each language, with as many places for numbers. */
    @GameTest(batch = "round111253_lang", template = "empty", timeoutTicks = 20)
    public static void theScreensHaveTheirWords(GameTestHelper h) {
        String[] keys = {"miner.depth", "miner.steps", "miner.blocks", "miner.full_power", "miner.view", "miner.remaining_layer", "advanced_miner.found",
            "advanced_miner.left", "advanced_miner.no_ores", "advanced_miner.filter_slot", "advanced_miner.view", "advanced_miner.list",
            "advanced_miner.list.hint", "advanced_miner.silk_touch.hint", "advanced_miner.fill.on", "advanced_miner.fill.off", "advanced_miner.fill.hint",
            "advanced_miner.reset.hint", "advanced_miner.ore.mined", "advanced_miner.ore.left", "advanced_miner.ore.listed"};
        JsonObject english = Round111231GameTests.json("/assets/mio_icif/lang/en_us.json");
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            JsonObject json = Round111231GameTests.json("/assets/mio_icif/lang/" + lang + ".json");
            for (String key : keys) {
                String full = "gui.mio_icif." + key;
                h.assertTrue(json.has(full), lang + " has no " + full);
                h.assertTrue(json.get(full).getAsString().split("%s", -1).length == english.get(full).getAsString().split("%s", -1).length, lang + " " + full);
            }
        }
        h.succeed();
    }
}
