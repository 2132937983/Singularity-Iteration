package example.sicore;

import static example.sicore.Round33GameTests.call;

import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.283: a delivery over a quiet island (plain cables that all take the packet and whose powered state hurts nobody)
 * needs no path profile. Its meter samples still reach the cables; a bare cable that shocks is still powered.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111283GameTests {
    private Round111283GameTests() {}

    private static Block cable(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/" + id));
    }

    /** Source at x 1, cables x 2..6 at y 2, load at x 7; runs 40 ticks and calls {@code done} with the middle cable. */
    private static void line(GameTestHelper h, Block block, java.util.function.Consumer<BlockPos> done) {
        for (int x = 2; x <= 6; x++) h.setBlock(new BlockPos(x, 2, 1), block);
        BlockPos src = new BlockPos(1, 2, 1), load = new BlockPos(7, 2, 1), middle = new BlockPos(4, 2, 1);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        h.setBlock(load, CoreExampleMod.SINK.get());
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink sink = h.getBlockEntity(load);
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            source.generate(32);
            sink.getEnergyStorageInternal().setStored(0);
            if (now == 40) done.accept(middle);
        });
    }

    @GameTest(template = "empty", batch = "round111283", timeoutTicks = 80)
    public static void aGlassLineNeedsNoProfileAndItsMeterStillReads(GameTestHelper h) {
        var engine = IndependentSiEnergy.current(h.getLevel().getServer());
        long before = engine.settleCounters(h.getLevel()).quietIslandDeliveries();
        line(h, cable("block_glass_cable"), middle -> {
            long quiet = engine.settleCounters(h.getLevel()).quietIslandDeliveries() - before;
            h.assertTrue(quiet > 0, "deliveries over glass fibre should skip the path profile");
            Object stats = engine.nodeStats(h.getLevel(), h.absolutePos(middle));
            double in = stats == null ? 0 : (double) call(stats, "energyIn");
            h.assertTrue(Math.abs(in - 32) < 0.5, "the middle cable should read 32 EU/t, read " + stats);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111283", timeoutTicks = 80)
    public static void aBareTinLineIsStillPowered(GameTestHelper h) {
        line(h, cable("block_tin_cable"), middle -> {
            h.assertTrue((Boolean) call(h.getBlockEntity(middle), "isPowered"), "a bare tin cable that carries power should be powered");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111283", timeoutTicks = 20)
    public static void onlyCablesThatShockShowPower(GameTestHelper h) {
        String[] ids = {"block_tin_cable", "block_tin_cable_1", "block_glass_cable"};
        boolean[] expected = {true, false, false};
        for (int i = 0; i < ids.length; i++) {
            BlockPos at = new BlockPos(1 + 2 * i, 2, 1);
            h.setBlock(at, cable(ids[i]));
            boolean shows = (Boolean) call(h.getBlockEntity(at), "showsPower");
            h.assertTrue(shows == expected[i], ids[i] + " showsPower should be " + expected[i]);
        }
        h.succeed();
    }
}
