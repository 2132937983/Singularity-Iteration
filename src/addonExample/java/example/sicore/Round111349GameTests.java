package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.349 (nano audit, N4 gecko setae looks): the grip flash shows on ice, soul sand and honey, not on plain ground.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111349GameTests {
    private Round111349GameTests() {}

    private static boolean grips(BlockState s) {
        Class<?> nano = Round33GameTests.common("suit.nano.NanoSuit");
        return (Boolean) Round33GameTests.call(nano, "geckoGrips", s, s.getBlock().getFriction());
    }

    @GameTest(template = "empty", batch = "round111349_gecko", timeoutTicks = 20)
    public static void gripShowsOnSlipperyAndSlowBlocks(GameTestHelper h) {
        h.assertTrue(grips(Blocks.ICE.defaultBlockState()), "no grip flash on ice");
        h.assertTrue(grips(Blocks.BLUE_ICE.defaultBlockState()), "no grip flash on blue ice");
        h.assertTrue(grips(Blocks.SOUL_SAND.defaultBlockState()), "no grip flash on soul sand");
        h.assertTrue(grips(Blocks.HONEY_BLOCK.defaultBlockState()), "no grip flash on honey");
        h.assertFalse(grips(Blocks.STONE.defaultBlockState()), "a grip flash on stone");
        h.assertFalse(grips(Blocks.GRASS_BLOCK.defaultBlockState()), "a grip flash on grass");
        h.succeed();
    }
}
