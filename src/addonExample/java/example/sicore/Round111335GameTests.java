package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.335 (quantum module look, blink): the landing search is shared by the server blink and the client preview; it
 * finds a spot in open air and none when a wall stands right in front. The preview ring, the Mk.II gold edge, the charge
 * chime and the blocked ripple are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111335GameTests {
    private Round111335GameTests() {}

    private static Object spot(ServerPlayer p, double range) {
        return Round33GameTests.call(Round33GameTests.common("suit.quantum.QuantumActions"), "blinkSpot", p.level(), p, range);
    }

    @GameTest(template = "empty", batch = "round111335_open", timeoutTicks = 20)
    public static void openAirHasALanding(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.setXRot(-90F);                                    // straight up: open air (the test space may have a ceiling)
        p.setYHeadRot(p.getYRot());
        Object o = spot(p, 3);
        h.assertTrue(o instanceof Vec3, "no landing in open air");
        Vec3 v = (Vec3) o;
        h.assertTrue(v.y - p.getY() >= 0.99 && v.y - p.getY() <= 3.01, "landing not ahead: " + v + " from " + p.position());
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111335_wall", timeoutTicks = 20)
    public static void aWallInFrontHasNone(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        BlockPos feet = BlockPos.containing(p.position());
        for (int y = -1; y <= 3; y++)                       // a box of stone right around the player
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    if (x != 0 || z != 0 || y < 0 || y > 1) h.getLevel().setBlockAndUpdate(feet.offset(x, y, z), Blocks.STONE.defaultBlockState());
        p.setXRot(0F);
        h.assertTrue(spot(p, 8) == null, "a landing through a wall");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
