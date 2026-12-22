package example.sicore;

import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.438: the grid keeps the numbers of a tick at its endpoints, reads a receiver again only when a later window has it,
 * and looks for a lost block entity only after a doubt.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111438GameTests {
    private Round111438GameTests() {}

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }
    private static IndependentSiEnergy engine(GameTestHelper h) { return IndependentSiEnergy.current(h.getLevel().getServer()); }
    private static NodeStats flow(GameTestHelper h, BlockPos at) {
        NodeStats read = engine(h).nodeStats(h.getLevel(), h.absolutePos(at));
        return read == null ? new NodeStats(0, 0, 0) : read;
    }

    private static void is(GameTestHelper h, String what, NodeStats got, double in, double out) {
        h.assertTrue(Math.abs(got.energyIn() - in) < 1e-6 && Math.abs(got.energyOut() - out) < 1e-6,
            what + ": expected in " + in + ", out " + out + ", got " + got);
    }

    /** Two sources and two sinks on a line of three cables: every meter shows the sum of its deliveries, and nothing the tick after. */
    @GameTest(template = "empty", batch = "round111438", timeoutTicks = 60)
    public static void theMetersAddUpEveryDelivery(GameTestHelper h) {
        BlockPos left = new BlockPos(1, 1, 1), middle = new BlockPos(2, 1, 1), right = new BlockPos(3, 1, 1);
        for (var at : List.of(left, middle, right)) h.setBlock(at, block("wiring/cable/block_tin_cable_1"));
        BlockPos[] from = {left.above(), left.south()}, to = {right.above(), right.south()};
        for (var at : from) h.setBlock(at, CoreExampleMod.SOURCE.get());
        for (var at : to) h.setBlock(at, CoreExampleMod.SINK.get());
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (now == 20 || now == 30) for (var at : from) ((InheritedSource) h.getBlockEntity(at)).generate(32);
            if (now == 21 || now == 31) {
                for (var at : from) is(h, "a source", flow(h, at), 0, 32);
                double sum = 0;
                for (var at : to) {
                    InheritedSink sink = h.getBlockEntity(at);
                    is(h, "a sink", flow(h, at), sink.stored(), 0);
                    sum += sink.stored();
                    sink.getEnergyStorageInternal().setStored(0);
                }
                h.assertTrue(sum == 64, "both packets arrived: " + sum);
                for (var at : List.of(left, middle, right)) is(h, "a cable", flow(h, at), 64, 64);
            }
            if (now == 22) for (var at : List.of(from[0], to[0], middle)) is(h, "a quiet tick", flow(h, at), 0, 0);
            if (now == 32) h.succeed();
        });
    }

    /**
     * 70 sources need several windows, and the sinks are in all of them. A sink that the first window filled is read again
     * for the next one: it gets the rest in the same tick, and never more than its room.
     */
    @GameTest(template = "reactor", batch = "round111438_windows", timeoutTicks = 160)
    public static void aSinkInSeveralWindowsIsFilledOnce(GameTestHelper h) {
        var placed = new ArrayList<BlockPos>();
        var sources = new ArrayList<InheritedSource>();
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) {
            var cable = new BlockPos(x, 3, z);
            h.setBlock(cable, block("wiring/cable/block_glass_cable"));
            placed.add(cable);
            for (var at : new BlockPos[]{cable.below(), cable.above()}) {
                if (sources.size() == 70) break;
                h.setBlock(at, CoreExampleMod.SOURCE.get());
                placed.add(at);
                sources.add(h.getBlockEntity(at));
            }
        }
        BlockPos first = new BlockPos(0, 3, 2), second = new BlockPos(0, 3, 4);
        for (var at : List.of(first, second)) { h.setBlock(at, CoreExampleMod.SINK.get()); placed.add(at); }
        InheritedSink one = h.getBlockEntity(first), two = h.getBlockEntity(second);
        int[] tick = {0};
        long[] windows = new long[2];
        h.onEachTick(() -> {
            int now = ++tick[0];
            long got = one.stored() + two.stored();
            // a few EU from sources far apart: all of it arrives, whichever windows they fall into
            if (now > 20 && now <= 50) {
                h.assertTrue(got == 28, "4 sources of 7 EU in several windows: " + got + " arrived in tick " + now);
                is(h, "the meter of a sink", flow(h, first), one.stored(), 0);
            }
            // 2,240 EU for 2,048 EU of room: no window has enough alone, and together they do not fill it over
            if (now > 60 && now <= 90)
                h.assertTrue(one.stored() == 1024 && two.stored() == 1024, "both sinks are full: " + one.stored() + " and " + two.stored());
            // room for 5 EU in one of them: the windows together fill it and give the rest to the other
            if (now > 100 && now <= 120)
                h.assertTrue(one.stored() == 1024 && two.stored() == 23, "room for 5 EU: " + one.stored() + " and " + two.stored());
            if (now == 20) windows[0] = engine(h).metrics().commits();
            if (now == 50) windows[1] = engine(h).metrics().commits();
            if (now == 121) {
                h.assertTrue(windows[1] - windows[0] >= 60, "at least two windows a tick: " + (windows[1] - windows[0]) + " commits in 30 ticks");
                for (var at : placed) h.setBlock(at, Blocks.AIR);
            }
            if (now == 140) h.succeed();
            if (now >= 121) return;
            for (var source : sources) source.getEnergyStorageInternal().setStored(0);
            if (now < 55 || now >= 95) for (int i : new int[]{0, 23, 46, 69}) sources.get(i).generate(7);
            else for (var source : sources) source.generate(32);
            one.getEnergyStorageInternal().setStored(now < 95 ? 0 : 1019);
            two.getEnergyStorageInternal().setStored(0);
        });
    }

    /**
     * A block entity that vanished from its chunk without a word stops only itself, and is back when it is back. The other
     * sink and a circuit beside it, both settled together with it, do not lose a tick.
     */
    @GameTest(template = "empty", batch = "round111438", timeoutTicks = 80)
    public static void aLostBlockEntityStopsOnlyItself(GameTestHelper h) {
        BlockPos cable = new BlockPos(2, 1, 1), src = cable.west(), a = cable.east(), b = cable.south();
        h.setBlock(cable, block("wiring/cable/block_tin_cable_1"));
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        h.setBlock(a, CoreExampleMod.SINK.get());
        h.setBlock(b, CoreExampleMod.SINK.get());
        BlockPos otherSource = new BlockPos(1, 1, 4), other = otherSource.east();
        h.setBlock(otherSource, CoreExampleMod.SOURCE.get());
        h.setBlock(other, CoreExampleMod.SINK.get());
        InheritedSink beside = h.getBlockEntity(other);
        InheritedSink lost = h.getBlockEntity(a), stays = h.getBlockEntity(b);
        var inChunk = h.getLevel().getChunkAt(h.absolutePos(a)).getBlockEntities();
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (now == 21 || now == 61) h.assertTrue(lost.stored() == 16 && stays.stored() == 16, "both get half: " + lost.stored() + ", " + stays.stored());
            if (now > 20) h.assertTrue(beside.stored() == 32, "the circuit beside it goes on: " + beside.stored() + " in tick " + now);
            if (now > 30 && now <= 45) h.assertTrue(lost.stored() == 0 && stays.stored() == 32,
                "the sink that is there gets all: " + lost.stored() + ", " + stays.stored() + " in tick " + now);
            if (now == 62) { h.succeed(); return; }
            BlockPos at = h.absolutePos(a);
            if (now == 30) { BlockEntity gone = inChunk.remove(at); h.assertTrue(gone == lost, "the sink was in its chunk"); }
            if (now == 45) inChunk.put(at, lost);
            for (var sink : List.of(lost, stays, beside)) sink.getEnergyStorageInternal().setStored(0);
            for (var place : List.of(src, otherSource)) {
                InheritedSource source = h.getBlockEntity(place);
                source.getEnergyStorageInternal().setStored(0);
                source.generate(32);
            }
        });
    }
}
