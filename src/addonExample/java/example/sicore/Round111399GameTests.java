package example.sicore;

import static example.sicore.Round33GameTests.call;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.399: the settlement keeps its port lists between ticks and leaves full sinks out of the round; storage blocks on one
 * cable run level out and then rest.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111399GameTests {
    private Round111399GameTests() {}

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }

    private static void box(GameTestHelper h, BlockPos at, Direction output) {
        h.setBlock(at, block("wiring/block_bat_box").defaultBlockState().setValue(BlockStateProperties.FACING, output));
    }

    private static Object store(GameTestHelper h, BlockPos at) { return call((BlockEntity) h.getBlockEntity(at), "getEnergyStorageInternal"); }
    private static long held(GameTestHelper h, BlockPos at) { return (Long) call(store(h, at), "getAmount"); }
    private static void fill(GameTestHelper h, BlockPos at, int percent) {
        Object store = store(h, at);
        call(store, "setStored", (Long) call(store, "getCapacity") * percent / 100);
    }

    /** Two boxes with input and output on one cable run. */
    private static final BlockPos LOW = new BlockPos(2, 1, 2), HIGH = new BlockPos(2, 3, 2);
    private static void bus(GameTestHelper h) {
        var cable = block("wiring/cable/block_tin_cable_1");
        for (int y : new int[]{1, 3}) {
            h.setBlock(new BlockPos(1, y, 2), cable);
            h.setBlock(new BlockPos(1, y, 1), cable);
            h.setBlock(new BlockPos(2, y, 1), cable);
        }
        h.setBlock(new BlockPos(1, 2, 2), cable);
        box(h, LOW, Direction.WEST);
        box(h, HIGH, Direction.WEST);
    }

    @GameTest(template = "empty", batch = "round111399", timeoutTicks = 160)
    public static void boxesOnOneRunLevelOutAndRest(GameTestHelper h) {
        bus(h);
        long[] at = new long[2];
        h.runAfterDelay(20, () -> { fill(h, LOW, 60); fill(h, HIGH, 40); at[0] = held(h, LOW); at[1] = held(h, HIGH); });
        h.runAfterDelay(60, () -> {
            long gave = at[0] - held(h, LOW), got = held(h, HIGH) - at[1];
            h.assertTrue(gave == got && got >= 32 * 35, "the fuller box charges the emptier one: gave " + gave + ", got " + got);
            fill(h, LOW, 52); fill(h, HIGH, 50);
            at[0] = held(h, LOW); at[1] = held(h, HIGH);
        });
        h.runAfterDelay(63, () -> call(store(h, LOW), "getAmount"));
        for (int t = 61; t < 100; t++) h.runAfterDelay(t, () -> {
            h.assertTrue(held(h, LOW) == at[0] && held(h, HIGH) == at[1], "level boxes rest");
            var engine = com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.current(h.getLevel().getServer());
            var stats = engine.currentTickNodeStats(h.getLevel(), h.absolutePos(LOW));
            h.assertTrue(stats == null || stats.energyOut() == 0 && stats.energyIn() == 0, "no power goes around between level boxes: " + stats);
        });
        h.runAfterDelay(101, h::succeed);
    }

    @GameTest(template = "empty", batch = "round111399", timeoutTicks = 120)
    public static void aBoxStillChargesTheNextOneDownTheLine(GameTestHelper h) {
        BlockPos first = new BlockPos(1, 1, 2), second = new BlockPos(3, 1, 2);
        box(h, first, Direction.EAST);
        h.setBlock(new BlockPos(2, 1, 2), block("wiring/cable/block_tin_cable_1"));
        box(h, second, Direction.EAST);
        long[] at = {0};
        h.runAfterDelay(20, () -> { fill(h, first, 10); fill(h, second, 50); at[0] = held(h, second); });
        h.runAfterDelay(60, () -> {
            long got = held(h, second) - at[0];
            h.assertTrue(got >= 32 * 35, "a box charges the next one of a line at any level: got " + got);
            h.succeed();
        });
    }

    /** A sink that was full for a while gets power in the tick it has room again, and a replaced source joins again. */
    @GameTest(template = "empty", batch = "round111399", timeoutTicks = 160)
    public static void aFullSinkWakesAtOnce(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), a = new BlockPos(3, 1, 2), b = new BlockPos(2, 1, 3);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        h.setBlock(new BlockPos(2, 1, 2), block("wiring/cable/block_tin_cable_1"));
        h.setBlock(a, CoreExampleMod.SINK.get());
        h.setBlock(b, CoreExampleMod.SINK.get());
        int[] tick = {0};
        long[] emptied = {-1};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (h.getBlockEntity(src) instanceof InheritedSource source) source.generate(32);
            InheritedSink one = h.getBlockEntity(a), two = h.getBlockEntity(b);
            if (now == 80 || now == 130) {
                h.assertTrue(one.stored() >= 1024 && two.stored() >= 1024, "both sinks are full: " + one.stored() + " and " + two.stored());
                one.getEnergyStorageInternal().setStored(0);
                emptied[0] = now;
            } else if (now == emptied[0] + 1) {
                h.assertTrue(one.stored() == 32 && two.stored() >= 1024, "the sink gets its power at once: " + one.stored());
                if (now > 130) { h.succeed(); return; }
                h.setBlock(src, net.minecraft.world.level.block.Blocks.AIR);
                h.setBlock(src, CoreExampleMod.SOURCE.get());
            }
        });
    }
}
