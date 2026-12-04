package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.339 (quantum module look, force field): the low-coherence warning has two levels (under one second of use,
 * under 0.4 s), and a pushed creature shows its hex patch at most once a second. The patch, the orange burst, the amber
 * flicker and the screen edge flash are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111339GameTests {
    private Round111339GameTests() {}

    private static final Object FIELD = Round33GameTests.common("suit.quantum.QuantumField");

    private static int low(float coherence, int perSecond) {
        return (Integer) Round33GameTests.call(FIELD, "low", coherence, perSecond);
    }

    @GameTest(template = "empty", batch = "round111339_low", timeoutTicks = 20)
    public static void lowWarningHasTwoLevels(GameTestHelper h) {
        h.assertTrue(low(100, 40) == 0, "warned with plenty left");
        h.assertTrue(low(30, 40) == 1, "no warning under a second of use");
        h.assertTrue(low(10, 40) == 2, "no fast warning under 0.4 s");
        h.assertTrue(low(0, 0) == 0, "warned for a field that costs nothing");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111339_push", timeoutTicks = 20)
    public static void pushPatchOnceASecond(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Object s = Round33GameTests.call(Round33GameTests.common("suit.quantum.QuantumCore"), "state", p);
        try {
            var ticks = s.getClass().getDeclaredField("fieldTicks");
            ticks.setAccessible(true);
            ticks.setInt(s, 100);
            h.assertTrue((Boolean) Round33GameTests.call(FIELD, "pushed", s, 7), "first push without a patch");
            h.assertTrue(!(Boolean) Round33GameTests.call(FIELD, "pushed", s, 7), "a second patch in the same tick");
            h.assertTrue((Boolean) Round33GameTests.call(FIELD, "pushed", s, 8), "another creature waited");
            ticks.setInt(s, 119);
            h.assertTrue(!(Boolean) Round33GameTests.call(FIELD, "pushed", s, 7), "a patch before a second passed");
            ticks.setInt(s, 120);
            h.assertTrue((Boolean) Round33GameTests.call(FIELD, "pushed", s, 7), "no patch after a second");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        Round33GameTests.remove(p);
        h.succeed();
    }
}
