package example.sicore;

import static example.sicore.Round33GameTests.call;

import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.277: why a machine has no power. Each test builds one small grid and checks that the diagnosis names its cause:
 * the first read only starts the measurement, the read a second later answers.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111277GameTests {
    private Round111277GameTests() {}

    private static void cable(GameTestHelper h, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_tin_cable_1")));
    }

    private static String reason(GameTestHelper h, BlockPos at) {
        Object result = call(Round33GameTests.common("energy.PowerDiagnosis"), "diagnose", h.getLevel(), h.absolutePos(at));
        return result == null ? "null" : call(result, "reason").toString();
    }

    /**
     * Runs {@code each} every tick, reads the machine at {@code at} at tick 10 (the measurement starts) and at tick 50, and
     * expects {@code expected} then.
     */
    private static void expect(GameTestHelper h, BlockPos at, String expected, Consumer<Integer> each) {
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            each.accept(now);
            if (now == 10) {
                String first = reason(h, at);
                h.assertTrue(first.equals("MEASURING") || first.equals("NOT_CONNECTED") || first.equals("REMOTE_OFF"),
                    "the first read should start the measurement, was " + first);
            }
            if (now == 50) {
                String got = reason(h, at);
                h.assertTrue(got.equals(expected), "expected " + expected + ", was " + got);
                h.succeed();
            }
        });
    }

    @GameTest(template = "empty", batch = "round111277", timeoutTicks = 80)
    public static void aLoneMachineIsNotConnected(GameTestHelper h) {
        BlockPos load = new BlockPos(2, 1, 2);
        h.setBlock(load, CoreExampleMod.SINK.get());
        expect(h, load, "NOT_CONNECTED", now -> { });
    }

    @GameTest(template = "empty", batch = "round111277", timeoutTicks = 80)
    public static void aCableWithoutSourcesHasNoSource(GameTestHelper h) {
        BlockPos load = new BlockPos(3, 1, 2);
        cable(h, new BlockPos(1, 1, 2));
        cable(h, new BlockPos(2, 1, 2));
        h.setBlock(load, CoreExampleMod.SINK.get());
        expect(h, load, "NO_SOURCE", now -> { });
    }

    @GameTest(template = "empty", batch = "round111277", timeoutTicks = 80)
    public static void aGeneratorThatMakesNothingIsIdle(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), load = new BlockPos(3, 1, 2);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        cable(h, new BlockPos(2, 1, 2));
        h.setBlock(load, CoreExampleMod.SINK.get());
        expect(h, load, "SOURCES_IDLE", now -> { });
    }

    @GameTest(template = "empty", batch = "round111277", timeoutTicks = 80)
    public static void enoughPowerIsOkAndAFullStoreIsFull(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), load = new BlockPos(3, 1, 2), full = new BlockPos(2, 1, 3);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        cable(h, new BlockPos(2, 1, 2));
        h.setBlock(load, CoreExampleMod.SINK.get());
        h.setBlock(full, CoreExampleMod.SINK.get());
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink sink = h.getBlockEntity(load), filled = h.getBlockEntity(full);
        filled.getEnergyStorageInternal().setStored(1024);
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            source.generate(32);
            sink.getEnergyStorageInternal().setStored(0);
            if (now == 10) { reason(h, load); reason(h, full); }
            if (now == 50) {
                String ok = reason(h, load), done = reason(h, full);
                h.assertTrue(ok.equals("OK"), "a load that gets its 32 EU/t should be OK, was " + ok);
                h.assertTrue(done.equals("FULL"), "a full load should be FULL, was " + done);
                h.succeed();
            }
        });
    }

    /**
     * One 32 EU/t source, two loads that each want 32. Both normal: both are short. One critical and one deferrable: the
     * deferrable one gets nothing and is told the critical load came first.
     */
    @GameTest(template = "empty", batch = "round111277", timeoutTicks = 120)
    public static void sharedPowerIsShortAndALowerPriorityIsOutranked(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), a = new BlockPos(3, 1, 2), b = new BlockPos(2, 1, 3);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        cable(h, new BlockPos(2, 1, 2));
        h.setBlock(a, CoreExampleMod.SINK.get());
        h.setBlock(b, CoreExampleMod.SINK.get());
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink first = h.getBlockEntity(a), second = h.getBlockEntity(b);
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            source.generate(32);
            first.getEnergyStorageInternal().setStored(0);
            second.getEnergyStorageInternal().setStored(0);
            if (now == 10) { reason(h, a); reason(h, b); }
            if (now == 40) {
                String ra = reason(h, a), rb = reason(h, b);
                h.assertTrue(ra.equals("SHORT") && rb.equals("SHORT"), "two normal loads on 32 EU/t should be SHORT, were " + ra + ", " + rb);
                first.setLoadPriority(LoadPriority.CRITICAL);
                second.setLoadPriority(LoadPriority.DEFERRABLE);
            }
            if (now == 80) {
                String ra = reason(h, a), rb = reason(h, b);
                h.assertTrue(ra.equals("OK"), "the critical load should get its power, was " + ra);
                h.assertTrue(rb.equals("OUTRANKED"), "the deferrable load should be OUTRANKED, was " + rb);
                h.succeed();
            }
        });
    }

    @GameTest(template = "empty", batch = "round111277", timeoutTicks = 80)
    public static void aSwitchedOffMachineSaysSo(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), load = new BlockPos(3, 1, 2);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        cable(h, new BlockPos(2, 1, 2));
        h.setBlock(load, CoreExampleMod.SINK.get());
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink sink = h.getBlockEntity(load);
        sink.setRemotelyDisabled(true);
        expect(h, load, "REMOTE_OFF", now -> source.generate(32));
    }
}
