package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.400: energy that a settlement brings in on demand (fuel of a Stirling generator or a reactor, FE of another mod's
 * battery) goes out in the same tick, also when a machine on the line is full. In 0.1.11.399 it waited for the next tick.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111400GameTests {
    private Round111400GameTests() {}

    @GameTest(template = "empty", batch = "round111400", timeoutTicks = 100)
    public static void acquiredEnergyGoesOutAtOnceBesideAFullMachine(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), cable = new BlockPos(2, 1, 2), load = new BlockPos(3, 1, 2), full = new BlockPos(2, 1, 1), foreign = new BlockPos(2, 1, 3);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        h.setBlock(cable, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_tin_cable_1")));
        h.setBlock(load, CoreExampleMod.SINK.get());
        h.setBlock(full, CoreExampleMod.SINK.get());
        h.setBlock(foreign, CoreExampleMod.FOREIGN_BATTERY.get());
        ((ForeignBattery) h.getBlockEntity(foreign)).storage.receiveEnergy(100_000, false);   // enough for some 24 ticks
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink taker = h.getBlockEntity(load), idle = h.getBlockEntity(full);
        idle.getEnergyStorageInternal().setStored(1024);
        int[] tick = {0}, dry = {0};
        var trace = new StringBuilder();
        h.onEachTick(() -> {
            int now = ++tick[0];
            long got = taker.stored();
            if (now >= 6 && now < 18) { trace.append(got).append(' '); if (got <= 16) dry[0]++; }
            if (now == 18) {
                h.assertTrue(idle.stored() >= 1024, "the idle machine stays full: " + idle.stored());
                h.assertTrue(dry[0] == 0, dry[0] + " ticks without energy of the battery: " + trace);
                h.succeed();
                return;
            }
            taker.getEnergyStorageInternal().setStored(0);
            source.generate(16);
        });
    }
}
