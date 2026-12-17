package sitest.content;

import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import com.miophas.singularity_iteration.core.runtime.energy.KineticOutput;
import com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.404: what a machine asks of its neighbours is kept until they change, and never loads a chunk. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class NeighbourGameTests {
    private NeighbourGameTests() {}

    /** A neighbour that reports a change of its capabilities is asked again at once, block and block entity unchanged. */
    @GameTest(template = "empty", batch = "neighbours")
    public static void aReportedChangeIsAskedAgain(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_item_buffer_elc")));
        h.setBlock(at.above(), Blocks.CHEST);
        BlockEntity owner = h.getLevel().getBlockEntity(h.absolutePos(at));
        Runnable ask = () -> h.assertTrue(NeighbourCaps.get(owner, Capabilities.ItemHandler.BLOCK, Direction.UP) != null, "no chest above");
        ask.run();
        for (int round = 0; round < 2; round++) {
            long kept = PerfCounters.total(PerfCounters.Kind.CAP_CACHED);
            ask.run();
            h.assertTrue(PerfCounters.total(PerfCounters.Kind.CAP_CACHED) == kept + 1, "the answer was not kept");
            h.getLevel().invalidateCapabilities(h.absolutePos(at.above()));
            ask.run();
            h.assertTrue(PerfCounters.total(PerfCounters.Kind.CAP_CACHED) == kept + 1, "an answer outlived a reported change");
        }
        h.succeed();
    }

    /** Beside a chunk that is not loaded there is nothing, and it stays unloaded. */
    @GameTest(template = "empty", batch = "neighbours")
    public static void askingLoadsNoChunk(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos edge = h.absolutePos(BlockPos.ZERO);
        edge = new BlockPos((edge.getX() >> 4 << 4) + 15, edge.getY(), edge.getZ());
        while (level.isLoaded(edge.east())) edge = edge.east(16);
        BlockPos beside = edge.east();
        BlockEntity owner = new net.minecraft.world.level.block.entity.ChestBlockEntity(edge, Blocks.CHEST.defaultBlockState());
        owner.setLevel(level);
        h.assertTrue(NeighbourCaps.at(owner, Capabilities.FluidHandler.BLOCK, beside, Direction.WEST) == null
            && KineticOutput.neighbour(owner, Direction.EAST) == null && ThermalOutput.neighbour(owner, Direction.EAST) == null, "an answer from nowhere");
        h.assertTrue(level.getChunkSource().getChunkNow(beside.getX() >> 4, beside.getZ() >> 4) == null, "asking loaded the chunk");
        h.succeed();
    }
}
