package example.sicore;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.317 (Wingman review 3, batch 2: noise and rhythm): Wingmen deployed one after another do not float in step (their
 * idle phases differ). What a kill line and a burn say is in RadioGameTests since 0.1.11.451. The squad slam turn,
 * the sound limiter, the victim's hold and the laser rules are movement and sound, seen and heard in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111317GameTests {
    private Round111317GameTests() {}

    @GameTest(template = "empty", batch = "round111317_phase", timeoutTicks = 20)
    public static void aSalvoDoesNotFloatInStep(GameTestHelper h) {
        Class<?> pose = Round33GameTests.common("armory.WingmanPoise");
        Set<Integer> seen = new HashSet<>();
        for (int id = 100; id < 104; id++) {
            float p = (Float) Round33GameTests.call(pose, "phase", id);
            h.assertTrue(p >= 0 && p < 60, "phase out of range: " + p);
            seen.add(Math.round(p * 10));
        }
        h.assertTrue(seen.size() == 4, "four Wingmen in a row share an idle phase");
        h.succeed();
    }
}
