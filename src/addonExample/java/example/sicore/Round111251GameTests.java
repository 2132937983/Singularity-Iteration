package example.sicore;

import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.processing.MiningRoute;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 0.1.11.251 (miner overhaul K1): a miner goes round or leaves out what it cannot mine, comes back to it, waits for room
 * and says why it stands still. Every one of these stopped a miner for good before, with nothing to see.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111251GameTests {
    private Round111251GameTests() {}

    /** Blocks (absolute) that a claim keeps, as far as these tests go. */
    private static final Set<BlockPos> CLAIMED = ConcurrentHashMap.newKeySet();

    static {
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> { if (CLAIMED.contains(e.getPos())) e.setCanceled(true); });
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

    private static String state(BlockEntity machine) { return ((Enum<?>) call(machine, "minerState")).name(); }
    private static int skipped(BlockEntity machine) { return (int) call(machine, "skippedBlocks"); }

    private static void mined(GameTestHelper h, BlockPos pos, boolean gone) {
        boolean is = h.getBlockState(pos).isAir();
        h.assertTrue(is == gone, pos + (is ? " was mined" : " was not mined: " + h.getBlockState(pos)));
    }

    /**
     * An iron drill, an OD scanner (11 x 11), three layers on bedrock: an ore a claim keeps, one beside water, and one behind
     * obsidian on the way along X, which is reached along Z. Without the claim and the water, the two left out follow.
     */
    @GameTest(batch = "round111251_basic", template = "reactor_loop", timeoutTicks = 900)
    public static void theMinerGoesRoundLeavesOutAndComesBack(GameTestHelper h) {
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 6; y++)
            h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : y <= 4 ? Blocks.STONE : Blocks.AIR);
        BlockPos at = new BlockPos(4, 5, 4), claimed = new BlockPos(6, 4, 4), wet = new BlockPos(3, 3, 6), water = new BlockPos(2, 3, 6),
            behind = new BlockPos(6, 2, 6), hard = new BlockPos(6, 2, 4);
        for (BlockPos ore : List.of(claimed, wet, behind)) h.setBlock(ore, Blocks.IRON_ORE);
        h.setBlock(hard, Blocks.OBSIDIAN);
        h.setBlock(water, Blocks.WATER);
        CLAIMED.add(h.absolutePos(claimed));
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        insert(h, miner, 18, item("produce/block_mining_pipe", 16));
        insert(h, miner, 19, charged("item_tool_od_scanner"));
        h.assertTrue(state(miner).equals("NO_DRILL"), "without a drill: " + state(miner));
        insert(h, miner, 17, charged("item_tool_iron_driller"));
        insert(h, miner, 1, item("upgrade/overclocker_upgrade", 8));
        h.onEachTick(() -> power(miner));
        boolean[] cleared = {false};
        h.succeedWhen(() -> {
            h.assertTrue(state(miner).equals("DONE"), "state " + state(miner));
            if (!cleared[0]) {
                mined(h, behind, true);
                mined(h, hard, false);
                mined(h, claimed, false);
                mined(h, wet, false);
                h.assertTrue(skipped(miner) == 2, "left out: " + skipped(miner));
                h.assertBlockPresent(block("produce/block_mining_tip"), new BlockPos(4, 2, 4));
                // a save in between keeps what was left out
                var registries = h.getLevel().registryAccess();
                CompoundTag saved = miner.saveWithFullMetadata(registries);
                miner.loadWithComponents(saved, registries);
                h.assertTrue(skipped(miner) == 2, "left out after a reload: " + skipped(miner));
                h.assertTrue(miner.getUpdateTag(registries).getInt("scex_range") == 5, "the client is not told the range");
                CLAIMED.remove(h.absolutePos(claimed));
                h.setBlock(water, Blocks.STONE);
                cleared[0] = true;
            }
            mined(h, claimed, true);
            mined(h, wet, true);
            h.assertTrue(skipped(miner) == 0, "still left out: " + skipped(miner));
        });
    }

    /** What the shaft meets has a name each time: no pipe, a block too hard, water, a claim; a broken tip is found again. */
    @GameTest(batch = "round111251_shaft", template = "reactor_loop", timeoutTicks = 900)
    public static void theMinerSaysWhatIsInItsShaft(GameTestHelper h) {
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 8; y++)
            h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : y <= 6 ? Blocks.STONE : Blocks.AIR);
        BlockPos at = new BlockPos(4, 7, 4);
        h.setBlock(4, 5, 4, Blocks.OBSIDIAN);
        CLAIMED.add(h.absolutePos(new BlockPos(4, 3, 4)));
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        insert(h, miner, 17, charged("item_tool_iron_driller"));
        insert(h, miner, 19, charged("item_tool_od_scanner"));
        insert(h, miner, 1, item("upgrade/overclocker_upgrade", 8));
        h.onEachTick(() -> power(miner));
        var slots = (IItemHandler) call(miner, "getItemHandler");
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("NO_PIPE"), "no pipe: " + state(miner)))
            .thenExecute(() -> insert(h, miner, 18, item("produce/block_mining_pipe", 16)))
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SHAFT_TOO_HARD"), "obsidian: " + state(miner)))
            .thenExecute(() -> h.setBlock(4, 5, 4, Blocks.WATER))
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SHAFT_FLUID"), "water: " + state(miner)))
            .thenExecute(() -> h.assertBlockPresent(Blocks.WATER, new BlockPos(4, 5, 4)))
            .thenExecute(() -> h.setBlock(4, 5, 4, Blocks.STONE))
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("SHAFT_PROTECTED"), "a claim: " + state(miner)))
            .thenExecute(() -> {
                h.assertBlockPresent(block("produce/block_mining_tip"), new BlockPos(4, 4, 4));
                h.setBlock(4, 4, 4, Blocks.AIR);
                CLAIMED.remove(h.absolutePos(new BlockPos(4, 3, 4)));
            })
            .thenWaitUntil(() -> {
                h.assertTrue(state(miner).equals("DONE"), "to the bottom: " + state(miner));
                for (int y = 3; y <= 6; y++) h.assertBlockPresent(block("produce/block_mining_pipe"), new BlockPos(4, y, 4));
                h.assertBlockPresent(block("produce/block_mining_tip"), new BlockPos(4, 2, 4));
                h.assertTrue(slots.getStackInSlot(18).getCount() == 16 - 6, "pipes left: " + slots.getStackInSlot(18).getCount());
            })
            .thenSucceed();
    }

    /**
     * The advanced miner (only one rare block in its filter: its range is larger than the test) waits while the chest is full,
     * with nothing on the ground; then it goes on past a claimed block and one beside water, and takes them later.
     */
    @GameTest(batch = "round111251_advanced", template = "reactor_loop", timeoutTicks = 1600)
    public static void theAdvancedMinerWaitsForRoomAndLeavesOut(GameTestHelper h) {
        Block rare = Blocks.CHISELED_TUFF_BRICKS;
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 6; y++)
            h.setBlock(x, y, z, y <= 3 ? Blocks.STONE : Blocks.AIR);
        BlockPos at = new BlockPos(4, 4, 4), chest = at.above(), claimed = new BlockPos(3, 3, 4), plain = new BlockPos(5, 3, 4),
            wet = new BlockPos(4, 3, 6), water = new BlockPos(4, 3, 7);
        for (BlockPos pos : List.of(claimed, plain, wet)) h.setBlock(pos, rare);
        h.setBlock(water, Blocks.WATER);
        CLAIMED.add(h.absolutePos(claimed));
        h.setBlock(chest, Blocks.BARREL);
        Container barrel = h.getBlockEntity(chest);
        for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.DIRT, 64));
        h.setBlock(at, block("producer/block_advanced_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        call(miner, "setFilterStack", 0, new ItemStack(rare));
        call(miner, "setWhitelistMode", true);
        h.assertTrue(state(miner).equals("NO_SCANNER"), "without a scanner: " + state(miner));
        insert(h, miner, 1, charged("item_tool_od_scanner"));
        insert(h, miner, 2, item("upgrade/overclocker_upgrade", 16));
        h.onEachTick(() -> power(miner));
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(state(miner).equals("OUTPUT_FULL"), "a full chest: " + state(miner)))
            .thenIdle(40)
            .thenExecute(() -> {
                h.assertTrue(state(miner).equals("OUTPUT_FULL"), "a full chest, later: " + state(miner));
                var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(3), e -> e.getItem().is(rare.asItem()));
                h.assertTrue(dropped.isEmpty(), "dropped beside a full chest: " + dropped);
                barrel.setItem(0, ItemStack.EMPTY);
            })
            .thenWaitUntil(() -> {
                h.assertTrue(state(miner).startsWith("DONE"), "state " + state(miner));
                mined(h, plain, true);
                mined(h, claimed, false);
                mined(h, wet, false);
                h.assertTrue(skipped(miner) == 2, "left out: " + skipped(miner));
                h.assertTrue(barrel.getItem(0).is(rare.asItem()), "the chest got " + barrel.getItem(0));
            })
            .thenExecute(() -> {
                var registries = h.getLevel().registryAccess();
                miner.loadWithComponents(miner.saveWithFullMetadata(registries), registries);
                h.assertTrue(skipped(miner) == 2, "left out after a reload: " + skipped(miner));
                h.assertTrue(miner.getUpdateTag(registries).getInt("scex_range") == 24, "the client is not told the range");
                CLAIMED.remove(h.absolutePos(claimed));
                h.setBlock(water, Blocks.STONE);
            })
            .thenWaitUntil(() -> {
                mined(h, claimed, true);
                mined(h, wet, true);
                h.assertTrue(skipped(miner) == 0, "still left out: " + skipped(miner));
                h.assertTrue(barrel.getItem(0).getCount() == 3, "the chest has " + barrel.getItem(0));
            })
            .thenSucceed();
    }

    /** Without a container that takes it, the loot still falls on the ground: an MFE beside the miner is none. */
    @GameTest(batch = "round111251_ground", template = "reactor_loop", timeoutTicks = 300)
    public static void theAdvancedMinerDropsWithoutAContainer(GameTestHelper h) {
        Block rare = Blocks.CHISELED_TUFF_BRICKS;
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 6; y++)
            h.setBlock(x, y, z, y <= 3 ? Blocks.STONE : Blocks.AIR);
        BlockPos at = new BlockPos(4, 4, 4);
        h.setBlock(at.below(), rare);
        h.setBlock(at.west(), block("wiring/block_mfe"));
        h.setBlock(at, block("producer/block_advanced_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        call(miner, "setFilterStack", 0, new ItemStack(rare));
        call(miner, "setWhitelistMode", true);
        insert(h, miner, 1, charged("item_tool_od_scanner"));
        h.onEachTick(() -> power(miner));
        h.succeedWhen(() -> {
            mined(h, at.below(), true);
            var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(3), e -> e.getItem().is(rare.asItem()));
            h.assertTrue(dropped.size() == 1, "on the ground: " + dropped + ", state " + state(miner));
        });
    }

    /** Routes along Z first, saved and loaded halfway; a route saved by an older version goes along X first. */
    @GameTest(batch = "round111251_route", template = "empty", timeoutTicks = 20)
    public static void aRouteKeepsItsOrder(GameTestHelper h) {
        BlockPos from = new BlockPos(0, 10, 0), to = new BlockPos(2, 10, -2);
        h.assertTrue(MiningRoute.cells(from, to, false).equals(List.of(new BlockPos(1, 10, 0), new BlockPos(2, 10, 0), new BlockPos(2, 10, -1), to)), "along X first");
        h.assertTrue(MiningRoute.cells(from, to, true).equals(List.of(new BlockPos(0, 10, -1), new BlockPos(0, 10, -2), new BlockPos(1, 10, -2), to)), "along Z first");
        h.assertTrue(MiningRoute.cells(from, new BlockPos(20, 10, 0), false).isEmpty(), "too far");
        for (boolean zFirst : new boolean[]{false, true}) {
            MiningRoute route = new MiningRoute(() -> { });
            h.assertTrue(route.begin(from, to, 5, zFirst), "does not begin");
            for (int i = 0; i < 2; i++) route.advance(route.next());
            CompoundTag saved = route.save();
            MiningRoute loaded = new MiningRoute(() -> { });
            loaded.load(saved);
            h.assertTrue(!loaded.invalid() && loaded.next().equals(MiningRoute.cells(from, to, zFirst).get(2)), "after a reload: " + loaded.next());
            if (!zFirst) h.assertTrue(!saved.contains("z_first"), "a plain route is saved as before");
        }
        h.succeed();
    }

    /** Every state has its words and its advice in each language. */
    @GameTest(batch = "round111251_lang", template = "empty", timeoutTicks = 20)
    public static void everyStateHasWords(GameTestHelper h) {
        Object[] states = Round33GameTests.common("machine.MinerState").getEnumConstants();
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            JsonObject json = Round111231GameTests.json("/assets/mio_icif/lang/" + lang + ".json");
            Set<String> titles = new HashSet<>();
            for (Object state : states) {
                String title = (String) call(state, "titleKey"), hint = (String) call(state, "hintKey");
                h.assertTrue(json.has(title) && json.has(hint), lang + " has no words for " + state);
                h.assertTrue(titles.add(json.get(title).getAsString()), lang + ": two states are called " + json.get(title));
            }
            for (String key : new String[]{"gui.mio_icif.miner.skipped", "gui.mio_icif.miner.missed_unloaded", "config.jade.plugin_mio_icif.miner"})
                h.assertTrue(json.has(key), lang + " has no " + key);
        }
        h.succeed();
    }
}
