package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.HashSet;
import java.util.Set;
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

/**
 * 0.1.11.252 (miner overhaul K2): a better drill is faster, the advanced miner scans and then mines 20 blocks a second for
 * 256 EU each (160 since 0.1.11.455), mining gets the power before the tools, and too little power slows a miner down instead of stopping it.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111252GameTests {
    private Round111252GameTests() {}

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

    private static long stored(BlockEntity machine, int slot) {
        return MioIcifAPI.instance().getItemAPI().getElectricToolStored(((IItemHandler) call(machine, "getItemHandler")).getStackInSlot(slot));
    }

    private static com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage energy(BlockEntity machine) {
        return ((AbstractEnergyBlockEntity) machine).getEnergyStorageInternal();
    }

    private static String state(BlockEntity machine) { return ((Enum<?>) call(machine, "minerState")).name(); }

    private static int count(GameTestHelper h, Block block) {
        int n = 0;
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 10; y++) if (h.getBlockState(new BlockPos(x, y, z)).is(block)) n++;
        return n;
    }

    /** Five layers under a basic miner, each with 14 ores of which none lies on the way to another: a step each, and one for the pipe. */
    private static BlockEntity basic(GameTestHelper h, ItemStack drill) {
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 8; y++)
            h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : y > 6 ? Blocks.AIR : z == 1 || z == 7 ? Blocks.IRON_ORE : Blocks.STONE);
        h.setBlock(4, 7, 4, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(new BlockPos(4, 7, 4));
        insert(h, miner, 18, item("produce/block_mining_pipe", 16));
        insert(h, miner, 19, charged("item_tool_od_scanner"));
        insert(h, miner, 17, drill);
        return miner;
    }

    /** Ores and pipes: what is left to do goes down by one with each step. */
    private static int left(GameTestHelper h) { return count(h, Blocks.IRON_ORE) - count(h, block("produce/block_mining_pipe")); }

    private static void speed(GameTestHelper h, ItemStack drill, int perSecond) {
        BlockEntity miner = basic(h, drill);
        energy(miner).setStored(energy(miner).getCapacity());
        h.onEachTick(() -> energy(miner).setStored(energy(miner).getCapacity()));
        int[] from = new int[1];
        h.runAfterDelay(60, () -> from[0] = left(h));
        h.runAfterDelay(160, () -> {
            int steps = from[0] - left(h);
            h.assertTrue(Math.abs(steps - 5 * perSecond) <= 1, steps + " steps in 5 s, expected " + 5 * perSecond + ", state " + state(miner));
            h.succeed();
        });
    }

    @GameTest(batch = "round111252_iron", template = "reactor_loop", timeoutTicks = 200)
    public static void theIronDrillMakesTwoStepsASecond(GameTestHelper h) { speed(h, charged("item_tool_iron_driller"), 2); }

    @GameTest(batch = "round111252_diamond", template = "reactor_loop", timeoutTicks = 200)
    public static void theDiamondDrillMakesFourStepsASecond(GameTestHelper h) { speed(h, charged("item_tool_diamond_driller"), 4); }

    @GameTest(batch = "round111252_iridium", template = "reactor_loop", timeoutTicks = 200)
    public static void theIridiumDrillMakesSevenStepsASecond(GameTestHelper h) { speed(h, charged("item_tool_iridium_driller"), 7); }

    /** An empty iridium drill (1M EU) at 48 EU/t: the mining goes on at about half the speed and the drill gets only what it uses. */
    @GameTest(batch = "round111252_power", template = "reactor_loop", timeoutTicks = 500)
    public static void miningGoesBeforeChargingAndLittlePowerOnlySlowsIt(GameTestHelper h) {
        BlockEntity miner = basic(h, item("item_tool_iridium_driller", 1));
        energy(miner).setStored(0);
        boolean[] supply = {true};
        h.onEachTick(() -> { if (supply[0]) energy(miner).setStored(Math.min(energy(miner).getCapacity(), energy(miner).getAmount() + 48)); });
        int[] from = new int[1];
        h.runAfterDelay(100, () -> from[0] = left(h));
        h.runAfterDelay(300, () -> {
            int steps = from[0] - left(h);   // 10 s x 48 EU/t = 9600 EU at about 290 each (0.1.11.455; 482 before)
            h.assertTrue(steps >= 31 && steps <= 35, steps + " steps in 10 s at 48 EU/t");
            h.assertTrue(state(miner).equals("SLOWED") && (boolean) call(miner, "isWorking"), "half the power: " + state(miner));
            int percent = (int) call(miner, "statePercent"), power = (int) call(miner, "fullSpeedPower");
            h.assertTrue(percent >= 40 && percent <= 60, "speed " + percent + " %");
            h.assertTrue(power >= 100 && power <= 104, "full speed needs " + power + " EU/t");
            h.assertTrue(stored(miner, 17) <= 80, "the drill took " + stored(miner, 17) + " EU from the mining");
            supply[0] = false;
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(state(miner).equals("NO_POWER") && !(boolean) call(miner, "isWorking"), "no power at all: " + state(miner));
            h.succeed();
        });
    }

    private static final Block RARE = Blocks.CHISELED_TUFF;

    /** An advanced miner over 10 x 13 x 13 blocks of which only the rare ones are in its filter; its range is larger than the test. */
    private static BlockEntity advanced(GameTestHelper h, int rareLayers) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 10; y++)
            h.setBlock(x, y, z, y <= rareLayers ? RARE : Blocks.STONE);
        BlockPos at = new BlockPos(6, 11, 6);
        h.setBlock(at, block("producer/block_advanced_miner_elc"));
        h.setBlock(at.above(), Blocks.BARREL);
        BlockEntity miner = h.getBlockEntity(at);
        call(miner, "setFilterStack", 0, new ItemStack(RARE));
        call(miner, "setWhitelistMode", true);
        insert(h, miner, 1, charged("item_tool_od_scanner"));
        return miner;
    }

    /** A scan first, then one block a tick for 160 EU (256 before 0.1.11.455), 4 with three overclockers; the scanner pays for the scan only. */
    @GameTest(batch = "round111252_advanced", template = "reactor_loop", timeoutTicks = 400)
    public static void theAdvancedMinerScansAndThenMinesABlockATick(GameTestHelper h) {
        BlockEntity miner = advanced(h, 5);
        int all = 5 * 13 * 13;
        energy(miner).setStored(4_000_000);
        long scanner = stored(miner, 1);
        int[] from = new int[1];
        long[] power = new long[1];
        h.runAfterDelay(5, () -> {
            h.assertTrue(state(miner).equals("SCANNING") && (boolean) call(miner, "isWorking"), "at first: " + state(miner));
            h.assertTrue(count(h, RARE) == all, "mined during the scan");
        });
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("WORKING") && count(h, RARE) < all, "state " + state(miner)))
            .thenExecute(() -> {
                from[0] = count(h, RARE);
                power[0] = energy(miner).getAmount();
                h.assertTrue((int) call(miner, "remainingBlocks") == from[0], "left " + call(miner, "remainingBlocks") + ", really " + from[0]);
            })
            .thenIdle(40)
            .thenExecute(() -> {
                int blocks = from[0] - count(h, RARE);
                h.assertTrue(Math.abs(blocks - 40) <= 1, blocks + " blocks in 2 s");
                long used = power[0] - energy(miner).getAmount();
                h.assertTrue(used == 160L * blocks, used + " EU for " + blocks + " blocks");
                h.assertTrue(stored(miner, 1) == scanner, "the scanner is charged again and pays nothing for the blocks: " + stored(miner, 1));
                insert(h, miner, 2, item("upgrade/overclocker_upgrade", 3));
            })
            .thenIdle(2)
            .thenExecute(() -> from[0] = count(h, RARE))
            .thenIdle(40)
            .thenExecute(() -> {
                int blocks = from[0] - count(h, RARE);
                h.assertTrue(Math.abs(blocks - 160) <= 4, blocks + " blocks in 2 s with 3 overclockers");
                // a reload goes on without another scan; the slider works
                var registries = h.getLevel().registryAccess();
                miner.loadWithComponents(miner.saveWithFullMetadata(registries), registries);
                h.assertTrue((int) call(miner, "remainingBlocks") >= 0, "the scan is lost in a reload");
                call(miner, "setOverclockThrottle", 0);
                h.assertTrue((int) call(miner, "fullSpeedPower") == 160, "with the slider at 0: " + call(miner, "fullSpeedPower"));
            })
            .thenIdle(3)
            .thenExecute(() -> h.assertTrue(state(miner).equals("WORKING"), "after a reload: " + state(miner)))
            .thenExecute(() -> call(miner, "setOverclockThrottle", 100))
            .thenWaitUntil(() -> h.assertTrue(count(h, RARE) == 0 && state(miner).startsWith("DONE") && (int) call(miner, "remainingBlocks") == 0,
                count(h, RARE) + " left, " + state(miner)))
            // other settings: it scans again by itself
            .thenExecute(() -> call(miner, "setFilterStack", 1, new ItemStack(Blocks.POLISHED_TUFF)))
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SCANNING"), "after another filter: " + state(miner)))
            .thenSucceed();
    }

    /** 512 EU/t for 9 blocks a tick (1440 since 0.1.11.455): 3.2 blocks a tick, and it says so. */
    @GameTest(batch = "round111252_slow", template = "reactor_loop", timeoutTicks = 300)
    public static void theAdvancedMinerSlowsDownWithLittlePower(GameTestHelper h) {
        BlockEntity miner = advanced(h, 6);
        insert(h, miner, 2, item("upgrade/overclocker_upgrade", 8));
        energy(miner).setStored(0);
        h.onEachTick(() -> energy(miner).setStored(Math.min(4_000_000, energy(miner).getAmount() + 512)));
        int[] from = new int[1];
        int all = 6 * 13 * 13;
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SLOWED"), "state " + state(miner)))
            .thenIdle(100)
            .thenExecute(() -> from[0] = count(h, RARE))
            .thenIdle(40)
            .thenExecute(() -> {
                int blocks = from[0] - count(h, RARE);
                h.assertTrue(Math.abs(blocks - 128) <= 4, blocks + " of " + all + " blocks in 2 s at 512 EU/t");
                int percent = (int) call(miner, "statePercent");
                h.assertTrue(state(miner).equals("SLOWED") && percent >= 33 && percent <= 38, state(miner) + " " + percent + " %");
                h.assertTrue((int) call(miner, "fullSpeedPower") == 1440, "full speed needs " + call(miner, "fullSpeedPower"));
            })
            .thenSucceed();
    }

    /** New machines take ores only; one saved before this version goes on with everything, where it was. */
    @GameTest(batch = "round111252_saves", template = "reactor_loop", timeoutTicks = 60)
    public static void anOldAdvancedMinerKeepsMiningEverything(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 8, 4);
        h.setBlock(at, block("producer/block_advanced_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        h.assertTrue((boolean) call(miner, "isOresOnly"), "a new machine takes ores only");
        var registries = h.getLevel().registryAccess();
        CompoundTag saved = miner.saveWithFullMetadata(registries);
        // as 0.1.11.251 saved it, three layers down
        for (String key : new String[]{"scex_ores_only", "scex_layer_left", "scex_pass_top", "scex_scan_y", "scex_pass_radius"}) saved.remove(key);
        BlockPos tip = h.absolutePos(at.below(3));
        saved.putLong("tipPos", tip.asLong());
        saved.putInt("currentDepth", 2);
        saved.putLongArray("oresInCurrentLayer", new long[]{tip.asLong()});
        saved.putInt("currentOreIndex", 1);
        saved.putInt("workTicker", 7);
        miner.loadWithComponents(saved, registries);
        h.assertTrue(!(boolean) call(miner, "isOresOnly"), "an old machine takes everything");
        h.assertTrue((int) call(miner, "getCurrentDepth") == 2, "depth " + call(miner, "getCurrentDepth"));
        CompoundTag again = miner.saveWithFullMetadata(registries);
        h.assertTrue(again.getLong("tipPos") == tip.asLong() && !again.getBoolean("scex_ores_only"), "the place or the mode is lost");
        // the button: everything, whitelist, ores, everything
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            call(miner, "handleButtonClick", 1);
            seen.add(call(miner, "isWhitelistMode") + " " + call(miner, "isOresOnly"));
        }
        h.assertTrue(seen.equals(Set.of("true false", "false true", "false false")), "modes " + seen);
        h.succeed();
    }

    /** What a miner left out belongs to its place and does not travel in the item. */
    @GameTest(batch = "round111252_item", template = "reactor_loop", timeoutTicks = 60)
    public static void aPickedUpMinerForgetsItsPlace(GameTestHelper h) throws ReflectiveOperationException {
        var registries = h.getLevel().registryAccess();
        h.setBlock(2, 2, 2, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(new BlockPos(2, 2, 2));
        CompoundTag saved = miner.saveWithFullMetadata(registries);
        saved.putIntArray("scex_skipped_layers", new int[]{-60, 4});
        miner.loadWithComponents(saved, registries);
        h.assertTrue((int) call(miner, "skippedBlocks") == 0, "left out without a tip: " + call(miner, "skippedBlocks"));
        Class<?> data = Round33GameTests.common("block.MachineItemData");
        var capture = data.getMethod("capture", BlockEntity.class, net.minecraft.core.HolderLookup.Provider.class, boolean.class);
        h.setBlock(6, 2, 2, block("producer/block_advanced_miner_elc"));
        for (BlockPos pos : new BlockPos[]{new BlockPos(2, 2, 2), new BlockPos(6, 2, 2)}) {
            // 0.1.11.357: since 0.1.11.355 a machine with nothing to keep gives no data (null); stored energy makes it keep some
            BlockEntity be = h.getBlockEntity(pos);
            call(call(be, "getEnergyStorageInternal"), "setStored", 1_000L);
            CompoundTag tag = (CompoundTag) capture.invoke(null, be, registries, true);
            h.assertTrue(tag != null, "a miner holding energy gives no item data");
            for (String key : new String[]{"scex_layer_skipped", "scex_layer_unloaded", "scex_skipped_more", "scex_layer_left", "scex_pass_radius"})
                h.assertTrue(!tag.contains(key), key + " travels in the item");
        }
        h.succeed();
    }
}
