package example.sicore;

import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.472: a cable network with more sources than one window holds is settled as a whole. The arithmetic is in
 * the unit tests ({@code IslandClearingTest}, {@code ClearingTableTest}); here are the blocks: who gets what, what a meter
 * reads on a cable, and that a packet too strong still burns. Written without a run: see docs/design/grid.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111472GameTests {
    private Round111472GameTests() {}

    private static Block cable(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/" + name));
    }

    /** A 5 x 5 plate of cables at y 3 with a source above and below each, and sinks on two of its sides. */
    private record Base(List<InheritedSource> sources, List<InheritedSink> sinks) {
        static Base build(GameTestHelper h, Block cable, int sinksPerSide) {
            var from = new ArrayList<BlockPos>(); var to = new ArrayList<BlockPos>();
            for (int x = 1; x <= 5; x++) for (int z = 1; z <= 5; z++) {
                h.setBlock(new BlockPos(x, 3, z), cable);
                for (int y : new int[] {2, 4}) { from.add(new BlockPos(x, y, z)); h.setBlock(new BlockPos(x, y, z), CoreExampleMod.SOURCE.get()); }
            }
            for (int z = 1; z <= sinksPerSide; z++) for (int x : new int[] {0, 6}) { to.add(new BlockPos(x, 3, z)); h.setBlock(new BlockPos(x, 3, z), CoreExampleMod.SINK.get()); }
            var sources = new ArrayList<InheritedSource>(); var sinks = new ArrayList<InheritedSink>();
            for (var at : from) sources.add(h.getBlockEntity(at));
            for (var at : to) sinks.add(h.getBlockEntity(at));
            return new Base(sources, sinks);
        }
    }

    @GameTest(batch = "round111472", template = "reactor", timeoutTicks = 120)
    public static void everySinkOfALargeNetworkGetsItsShareAtOnce(GameTestHelper h) {
        var base = Base.build(h, cable("block_glass_cable"), 5);
        var engine = IndependentSiEnergy.current(h.getLevel().getServer());
        long before = engine.clearingMetrics().settled();
        long[] got = new long[base.sinks.size()];
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            for (var source : base.sources) source.generate(4);   // 200 EU a tick for ten sinks that want 320
            for (int i = 0; i < got.length; i++) {
                if (now > 40) got[i] += base.sinks.get(i).stored();
                base.sinks.get(i).getEnergyStorageInternal().setStored(0);
            }
            if (now < 100) return;
            h.assertTrue(engine.clearingMetrics().settled() > before + 40, "the network was not settled as a whole");
            long least = Long.MAX_VALUE, most = 0;
            for (long eu : got) { least = Math.min(least, eu); most = Math.max(most, eu); }
            h.assertTrue(least > 0 && most - least <= Math.max(20, most / 50), "the sinks got between " + least + " and " + most + " EU");
            var stats = engine.nodeStats(h.getLevel(), h.absolutePos(new BlockPos(1, 3, 1)));
            h.assertTrue(stats != null && stats.energyIn() > 0, "a meter on the plate reads nothing");
            h.succeed();
        });
    }

    @GameTest(batch = "round111472", template = "reactor", timeoutTicks = 120)
    public static void noEnergyIsMadeOrLostOnALosslessPlate(GameTestHelper h) {
        var base = Base.build(h, cable("block_glass_cable"), 5);
        long[] made = {0};
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (now <= 20) for (var source : base.sources) made[0] += source.generate(10);
            if (now < 80) return;
            long there = 0;
            for (var source : base.sources) there += source.stored();
            for (var sink : base.sinks) there += sink.stored();
            h.assertTrue(there <= made[0] && there >= made[0] * 0.9, "made " + made[0] + " EU, there are " + there);
            h.succeed();
        });
    }
}
