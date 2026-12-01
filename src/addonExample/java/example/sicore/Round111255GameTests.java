package example.sicore;

import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** 0.1.11.255: the larger range of the miners, the slider that makes it larger and smaller, and what a far ore costs. */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111255GameTests {
    private Round111255GameTests() {}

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

    private static IItemHandler slots(BlockEntity machine) { return (IItemHandler) call(machine, "getItemHandler"); }
    private static void insert(GameTestHelper h, BlockEntity machine, int slot, ItemStack stack) {
        h.assertTrue(slots(machine).insertItem(slot, stack, false).isEmpty(), "slot " + slot + " does not take " + stack);
    }

    private static void power(BlockEntity machine) {
        var energy = ((AbstractEnergyBlockEntity) machine).getEnergyStorageInternal();
        energy.setStored(energy.getCapacity());
    }

    private static String state(BlockEntity machine) { return ((Enum<?>) call(machine, "minerState")).name(); }
    private static int radius(BlockEntity machine) { return (int) call(machine, "getMiningRangeRadius"); }

    private static int rule(String name, Object... args) {
        for (var method : Round33GameTests.common("machine.MinerRange").getMethods())
            if (method.getName().equals(name) && method.getParameterCount() == args.length)
                try {
                    return (int) method.invoke(null, args);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(name, e);
                }
        throw new AssertionError("no rule " + name);
    }

    @GameTest(batch = "round111255_rules", template = "empty", timeoutTicks = 20)
    public static void theRulesOfTheRange(GameTestHelper h) {
        int full = -1, old = -2;
        int[][] radii = {{full, 9, 6, 9}, {old, 9, 6, 6}, {old, 5, 3, 3}, {4, 9, 6, 4}, {30, 9, 6, 9}, {0, 9, 6, 1}, {full, 0, 6, 0}, {7, 0, 6, 0}};
        for (int[] r : radii) h.assertTrue(rule("radius", r[0], r[1], r[2]) == r[3], Arrays.toString(r) + " gives " + rule("radius", r[0], r[1], r[2]));
        h.assertTrue(rule("choice", 9, 9) == full && rule("choice", 3, 9) == 3 && rule("choice", 0, 9) == 1, "what the slider saves");
        int[][] steps = {{1, 0}, {12, 0}, {13, 1}, {18, 1}, {19, 2}};
        for (int[] s : steps) h.assertTrue(rule("extraSteps", s[0]) == s[1], "a tunnel of " + s[0] + ": " + rule("extraSteps", s[0]));
        for (int at = -40; at < 40; at++) {
            h.assertTrue(rule("chunks", at, 48) == 7 && rule("chunks", at, 32) == 5 && rule("chunks", at, 24) == 4, "chunks at " + at);
            int one = rule("chunks", at, 5);
            h.assertTrue(one == 1 || one == 2, "chunks of 11 blocks at " + at + ": " + one);
        }
        CompoundTag tag = new CompoundTag();
        h.assertTrue(rule("load", tag) == old, "a save without a choice is an old machine");
        tag.putInt("scex_range_choice", 1000);
        h.assertTrue(rule("load", tag) == 128, "a broken choice: " + rule("load", tag));
        h.succeed();
    }

    /** New machines take the largest range and a better scanner makes it larger; old ones keep theirs until the slider moves. */
    @GameTest(batch = "round111255_saves", template = "reactor_loop", timeoutTicks = 60)
    public static void oldMachinesKeepTheirRange(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        int[][] expected = {{19, 5, 9, 3, 6}, {1, 24, 48, 16, 32}};   // scanner slot, new OD and OV, old OD and OV
        String[] machines = {"producer/block_miner_elc", "producer/block_advanced_miner_elc"};
        for (int i = 0; i < 2; i++) {
            BlockPos at = new BlockPos(3 + 5 * i, 3, 3);
            h.setBlock(at, block(machines[i]));
            BlockEntity miner = h.getBlockEntity(at);
            int[] e = expected[i];
            call(miner, "chooseRadius", 3);
            h.assertTrue(radius(miner) == 0, "without a scanner there is no range");
            insert(h, miner, e[0], item("item_tool_od_scanner", 1));
            h.assertTrue(radius(miner) == e[1], machines[i] + " with an OD scanner: " + radius(miner));
            call(miner, "chooseRadius", 2);
            h.assertTrue(radius(miner) == 2, "smaller: " + radius(miner));
            CompoundTag saved = miner.saveWithFullMetadata(registries);
            miner.loadWithComponents(saved, registries);
            h.assertTrue(radius(miner) == 2 && miner.getUpdateTag(registries).getInt("scex_range") == 2, "after a reload: " + radius(miner));
            call(miner, "chooseRadius", 1000);
            h.assertTrue(radius(miner) == e[1], "as large as it gets: " + radius(miner));
            call(miner, "chooseRadius", -5);
            h.assertTrue(radius(miner) == 1, "as small as it gets: " + radius(miner));
            call(miner, "chooseRadius", e[1]);
            slots(miner).extractItem(e[0], 1, false);
            insert(h, miner, e[0], item("item_tool_ov_scanner", 1));
            h.assertTrue(radius(miner) == e[2], "at the end of the slider it grows with the scanner: " + radius(miner));
            saved = miner.saveWithFullMetadata(registries);
            saved.remove("scex_range_choice");   // as 0.1.11.254 saved it
            miner.loadWithComponents(saved, registries);
            h.assertTrue(radius(miner) == e[4] && (int) call(miner, "maxRadius") == e[2], "an old machine: " + radius(miner));
            saved = miner.saveWithFullMetadata(registries);
            miner.loadWithComponents(saved, registries);
            h.assertTrue(radius(miner) == e[4], "an old machine, saved again: " + radius(miner));
            slots(miner).extractItem(e[0], 1, false);
            insert(h, miner, e[0], item("item_tool_od_scanner", 1));
            h.assertTrue(radius(miner) == e[3], "an old machine with an OD scanner: " + radius(miner));
            call(miner, "chooseRadius", e[1]);
            h.assertTrue(radius(miner) == e[1], "an old machine made larger: " + radius(miner));
        }
        BlockEntity advanced = h.getBlockEntity(new BlockPos(8, 3, 3));
        call(advanced, "handleButtonClick", 100 + 7);
        h.assertTrue(radius(advanced) == 7, "the button of the slider: " + radius(advanced));
        h.succeed();
    }

    /** With a small range the far ores stay; a larger one brings the miner back to the layers above; nothing outside is taken. */
    @GameTest(batch = "round111255_larger", template = "reactor_loop", timeoutTicks = 900)
    public static void aLargerRangeGoesBackToTheLayersAbove(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 5; y++) h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : Blocks.STONE);
        BlockPos at = new BlockPos(6, 6, 6);
        BlockPos[] near = {new BlockPos(7, 5, 6), new BlockPos(6, 2, 8)}, far = {new BlockPos(10, 5, 6), new BlockPos(6, 4, 2), new BlockPos(2, 2, 6)};
        BlockPos outside = new BlockPos(11, 3, 6);
        for (BlockPos ore : near) h.setBlock(ore, Blocks.IRON_ORE);
        for (BlockPos ore : far) h.setBlock(ore, Blocks.IRON_ORE);
        h.setBlock(outside, Blocks.IRON_ORE);
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        insert(h, miner, 18, item("produce/block_mining_pipe", 16));
        insert(h, miner, 19, charged("item_tool_od_scanner"));
        insert(h, miner, 1, item("upgrade/overclocker_upgrade", 4));
        call(miner, "chooseRadius", 2);
        insert(h, miner, 17, charged("item_tool_iridium_driller"));
        h.onEachTick(() -> power(miner));
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("DONE"), "state " + state(miner)))
            .thenExecute(() -> {
                for (BlockPos ore : near) h.assertBlockPresent(Blocks.AIR, ore);
                for (BlockPos ore : far) h.assertBlockPresent(Blocks.IRON_ORE, ore);
                call(miner, "chooseRadius", 4);
            })
            .thenWaitUntil(() -> {
                for (BlockPos ore : far) h.assertBlockPresent(Blocks.AIR, ore);
                h.assertTrue(state(miner).equals("DONE"), "state " + state(miner));
            })
            .thenExecute(() -> {
                h.assertBlockPresent(Blocks.IRON_ORE, outside);
                CompoundTag saved = miner.saveWithFullMetadata(h.getLevel().registryAccess());
                h.assertTrue(!saved.contains("scex_wider_layers") && saved.getInt("scex_layer_radius") == 4, "layers still to visit");
            })
            .thenSucceed();
    }

    /** A route to an ore that a smaller range leaves out stops; the ore stays. */
    @GameTest(batch = "round111255_smaller", template = "reactor_loop", timeoutTicks = 400)
    public static void aSmallerRangeStopsTheRoute(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : Blocks.STONE);
        BlockPos at = new BlockPos(6, 4, 6), ore = new BlockPos(10, 2, 6);
        h.setBlock(ore, Blocks.IRON_ORE);
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        insert(h, miner, 18, item("produce/block_mining_pipe", 16));
        insert(h, miner, 19, charged("item_tool_od_scanner"));
        insert(h, miner, 17, charged("item_tool_iridium_driller"));
        boolean[] powered = {true};
        h.onEachTick(() -> {
            // a pipe down to the layer of the ore, then no power: the route to the ore has begun but is not paid
            if (powered[0] && h.getBlockState(new BlockPos(6, 2, 6)).is(block("produce/block_mining_tip"))) powered[0] = false;
            var energy = ((AbstractEnergyBlockEntity) miner).getEnergyStorageInternal();
            energy.setStored(powered[0] ? energy.getCapacity() : 0);
        });
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(miner.saveWithFullMetadata(h.getLevel().registryAccess()).getCompound("scex_mining_route").getLong("target")
                == h.absolutePos(ore).asLong(), "no route to the ore, state " + state(miner)))
            .thenExecute(() -> {
                call(miner, "chooseRadius", 3);
                powered[0] = true;
            })
            .thenExecuteAfter(60, () -> {
                h.assertBlockPresent(Blocks.IRON_ORE, ore);
                h.assertBlockPresent(Blocks.STONE, new BlockPos(7, 2, 6));
                h.assertTrue(state(miner).equals("DONE") && !miner.saveWithFullMetadata(h.getLevel().registryAccess()).getCompound("scex_mining_route").contains("target"),
                    "the route goes on, state " + state(miner));
            })
            .thenSucceed();
    }

    /** 18 blocks of tunnel: twice the energy, and a step more of time. */
    @GameTest(batch = "round111255_far", template = "reactor_loop", timeoutTicks = 300)
    public static void aFarOreTakesTwoSteps(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : Blocks.STONE);
        BlockPos at = new BlockPos(1, 3, 1), ore = new BlockPos(10, 2, 10);
        h.setBlock(ore, Blocks.IRON_ORE);
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        insert(h, miner, 18, item("produce/block_mining_pipe", 16));
        insert(h, miner, 19, charged("item_tool_ov_scanner"));
        insert(h, miner, 17, charged("item_tool_iridium_driller"));
        var energy = ((AbstractEnergyBlockEntity) miner).getEnergyStorageInternal();
        energy.setStored(10_000);
        long[] before = {-1}, spent = {-1};
        int[] owed = {0};
        h.onEachTick(() -> {
            CompoundTag saved = miner.saveWithFullMetadata(h.getLevel().registryAccess());
            owed[0] = Math.max(owed[0], saved.getInt("scex_owed_steps"));
            if (h.getBlockState(new BlockPos(1, 2, 1)).is(block("produce/block_mining_tip")) && before[0] < 0 && h.getBlockState(ore).is(Blocks.IRON_ORE)) before[0] = energy.getAmount();
            if (before[0] >= 0 && spent[0] < 0 && h.getBlockState(ore).isAir()) spent[0] = before[0] - energy.getAmount();
        });
        h.succeedWhen(() -> {
            h.assertTrue(spent[0] >= 2 * (415 + 165) && spent[0] <= 2 * (430 + 190) + 4, "EU for the far ore: " + spent[0]);
            h.assertTrue(owed[0] == 1, "steps still owed: " + owed[0]);
            h.assertTrue(state(miner).equals("DONE") && miner.saveWithFullMetadata(h.getLevel().registryAccess()).getInt("scex_owed_steps") == 0, "state " + state(miner));
        });
    }

    /** The advanced miner scans again by itself and takes what the new range adds; a smaller one leaves the rest. */
    @GameTest(batch = "round111255_advanced", template = "reactor_loop", timeoutTicks = 600)
    public static void theAdvancedMinerScansTheNewRange(GameTestHelper h) {
        Block rare = Blocks.POLISHED_TUFF;
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, z, Blocks.STONE);
        BlockPos at = new BlockPos(6, 4, 6), near = new BlockPos(7, 2, 6), far = new BlockPos(11, 3, 6), outside = new BlockPos(6, 3, 0);
        for (BlockPos pos : new BlockPos[]{near, far, outside}) h.setBlock(pos, rare);
        h.setBlock(at.above(), Blocks.BARREL);
        h.setBlock(at, block("producer/block_advanced_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        call(miner, "setFilterStack", 0, new ItemStack(rare));
        call(miner, "setWhitelistMode", true);
        insert(h, miner, 1, charged("item_tool_od_scanner"));
        call(miner, "chooseRadius", 3);
        h.onEachTick(() -> power(miner));
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).startsWith("DONE") && h.getBlockState(near).isAir(), "state " + state(miner)))
            .thenExecute(() -> {
                h.assertBlockPresent(rare, far);
                call(miner, "chooseRadius", 5);
            })
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SCANNING"), "state " + state(miner)))
            .thenWaitUntil(() -> h.assertTrue(state(miner).startsWith("DONE") && h.getBlockState(far).isAir(), "state " + state(miner)))
            .thenExecute(() -> {
                h.assertBlockPresent(rare, outside);
                call(miner, "chooseRadius", 1);
                h.setBlock(far, rare);
            })
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SCANNING"), "state " + state(miner)))
            .thenWaitUntil(() -> h.assertTrue(state(miner).startsWith("DONE"), "state " + state(miner)))
            .thenExecute(() -> h.assertBlockPresent(rare, far))
            .thenSucceed();
    }

    @GameTest(batch = "round111255_lang", template = "empty", timeoutTicks = 20)
    public static void theSliderHasItsWords(GameTestHelper h) {
        JsonObject english = Round111231GameTests.json("/assets/mio_icif/lang/en_us.json");
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            JsonObject json = Round111231GameTests.json("/assets/mio_icif/lang/" + lang + ".json");
            for (String key : new String[]{"", ".chunks", ".open", ".back", ".hint", ".loader", ".loaders"}) {
                String full = "gui.mio_icif.miner.range" + key;
                h.assertTrue(json.has(full) && json.get(full).getAsString().split("%s", -1).length == english.get(full).getAsString().split("%s", -1).length, lang + " " + full);
            }
        }
        h.succeed();
    }
}
