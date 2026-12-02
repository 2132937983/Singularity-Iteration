package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.269: connected textures. A block's face property is true exactly where its parallel logic links it to the block
 * beside it, and follows when that block comes or goes.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111269GameTests {
    private Round111269GameTests() {}

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static boolean linked(GameTestHelper h, BlockPos at, Direction d) {
        return h.getBlockState(at).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d));
    }

    private static void put(GameTestHelper h, BlockPos at, BlockState state) {
        // as a player places it: the state for the place, then the neighbours update
        h.setBlock(at, (BlockState) Round33GameTests.call(Round33GameTests.common("block.ConnectedFaces"), "of", state, h.getLevel(), h.absolutePos(at)));
    }

    @GameTest(template = "empty", batch = "round111269", timeoutTicks = 40)
    public static void facesFollowTheParallelRule(GameTestHelper h) {
        Block distiller = block("producer/block_solar_distiller");
        put(h, new BlockPos(1, 1, 1), distiller.defaultBlockState());
        put(h, new BlockPos(2, 1, 1), distiller.defaultBlockState());
        put(h, new BlockPos(2, 2, 1), distiller.defaultBlockState());
        BlockState mfsu = block("wiring/block_mfsu").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
        put(h, new BlockPos(1, 1, 3), mfsu);
        put(h, new BlockPos(1, 2, 3), block("wiring/block_mfsu_charger").defaultBlockState());
        put(h, new BlockPos(2, 1, 3), block("wiring/block_mfe").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        BlockState solar = block("generator/block_solar_generator").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        put(h, new BlockPos(3, 1, 1), solar);
        h.runAfterDelay(2, () -> {
            h.assertTrue(linked(h, new BlockPos(1, 1, 1), Direction.EAST) && linked(h, new BlockPos(2, 1, 1), Direction.WEST), "a distiller row");
            h.assertTrue(!linked(h, new BlockPos(2, 1, 1), Direction.UP) && !linked(h, new BlockPos(2, 2, 1), Direction.DOWN), "a stacked distiller linked");
            h.assertTrue(!linked(h, new BlockPos(2, 1, 1), Direction.EAST), "a distiller linked to a solar panel");
            h.assertTrue(linked(h, new BlockPos(1, 1, 3), Direction.UP) && linked(h, new BlockPos(1, 2, 3), Direction.DOWN), "an MFSU and its charge pad");
            h.assertTrue(!linked(h, new BlockPos(1, 1, 3), Direction.EAST) && !linked(h, new BlockPos(2, 1, 3), Direction.WEST), "an MFSU and an MFE");
            h.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(!linked(h, new BlockPos(1, 1, 1), Direction.EAST), "the face stayed linked after the neighbour left");
            h.succeed();
        });
    }
}
