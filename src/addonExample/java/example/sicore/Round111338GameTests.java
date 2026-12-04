package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.338 (quantum module look, holomap): the holomap detail view is passed on to the players near only for a wearer
 * with an active holomap unit; a "stop" always goes through. The build-up, the ping, the kill mark, the gold corners and
 * the cube are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111338GameTests {
    private Round111338GameTests() {}

    private static boolean view(ServerPlayer p, boolean on) {
        return (Boolean) Round33GameTests.call(Round33GameTests.common("suit.HoloView"), "view", p, on);
    }

    @GameTest(template = "empty", batch = "round111338_unit", timeoutTicks = 20)
    public static void onlyAWearerWithTheUnitProjects(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        h.assertTrue(!view(p, true), "a cube without a holomap unit");
        h.assertTrue(view(p, false), "a stop was dropped");
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet", "HOLOMAP"));
        h.assertTrue(view(p, true), "no cube with a holomap unit");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
