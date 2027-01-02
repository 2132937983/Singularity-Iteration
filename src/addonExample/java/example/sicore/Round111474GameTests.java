package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest of 0.1.11.474: what the reading of a cable says is what the blocks did. The sums, the advice and the reasons are in
 * the unit tests ({@code GridSenseTest}, {@code SupplyChainTest}, {@code LineMeterTest}). Written without a run: see
 * docs/design/grid.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111474GameTests {
    private Round111474GameTests() {}

    private static Block block(String name) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/" + name)); }

    /** A source, five bare copper cables in a line, a sink at the other end. */
    private static void line(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 3, 3), CoreExampleMod.SOURCE.get());
        for (int x = 1; x <= 5; x++) h.setBlock(new BlockPos(x, 3, 3), block("cable/block_cable"));
        h.setBlock(new BlockPos(6, 3, 3), CoreExampleMod.SINK.get());
    }

    @GameTest(batch = "round111474", template = "reactor", timeoutTicks = 120)
    public static void theReadingOfACableAddsUp(GameTestHelper h) {
        line(h);
        InheritedSource source = h.getBlockEntity(new BlockPos(0, 3, 3));
        InheritedSink sink = h.getBlockEntity(new BlockPos(6, 3, 3));
        int[] tick = {0};
        h.onEachTick(() -> {
            source.generate(20);
            sink.getEnergyStorageInternal().setStored(0);
            if (++tick[0] < 80) return;
            var read = MioIcifAPI.instance().getEnergyNetAPI().readGrid(h.getLevel(), h.absolutePos(new BlockPos(3, 3, 3))).orElse(null);
            h.assertTrue(read != null, "a working cable has no reading");
            h.assertTrue(read.cables() == 5 && read.sources() == 1 && read.loads() == 1 && read.stores() == 0, "the run holds " + read);
            h.assertTrue(read.arrived() > 0 && read.lost() > 0, "nothing passed, or nothing was lost in bare copper: " + read);
            h.assertTrue(Math.abs(read.arrived() + read.lost() - 20) < 2, "sent 20 EU a tick, read " + read);
            h.assertTrue(MioIcifAPI.instance().getEnergyNetAPI().readGrid(h.getLevel(), h.absolutePos(new BlockPos(3, 5, 3))).isEmpty(), "air has a reading");
            h.succeed();
        });
    }
}
