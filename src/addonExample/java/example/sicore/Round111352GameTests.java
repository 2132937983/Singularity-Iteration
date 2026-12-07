package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.352 (nano audit, N4 solar skin looks): the grid follows the server's sun rule; a roof over the head puts the
 * skin in the shade whatever the time.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111352GameTests {
    private Round111352GameTests() {}

    @GameTest(template = "empty", batch = "round111352_solar", timeoutTicks = 100)
    public static void roofPutsTheSkinInTheShade(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Class<?> nano = Round33GameTests.common("suit.nano.NanoSuit");
        var level = p.serverLevel();
        BlockPos eyes = BlockPos.containing(p.getEyePosition());
        boolean open = (Boolean) Round33GameTests.call(nano, "inSun", level, p);
        boolean expected = level.isDay() && !level.isRainingAt(eyes) && level.canSeeSky(eyes);
        h.assertTrue(open == expected, "the sun rule does not match day, no rain and open sky");
        BlockPos roof = eyes.above(2);
        level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
        // 0.1.11.353: sky light updates on the light thread a few ticks later; checking at once passed only at night
        h.succeedWhen(() -> {
            h.assertFalse((Boolean) Round33GameTests.call(nano, "inSun", level, p), "the solar skin works under a roof");
            level.setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
            Round33GameTests.remove(p);
        });
    }
}
