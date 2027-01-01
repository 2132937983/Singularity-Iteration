package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.467: how the light of each suit comes on (SuitGlowRules.wake), and how a drawn blade turns into the hand and which light it
 * has (PieceFxRules).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class SuitUpAndBladeFxGameTests {
    private SuitUpAndBladeFxGameTests() {}

    private static final Class<?> BLADE = Round33GameTests.common("client.armory.PieceFxRules"), GLOW = Round33GameTests.common("client.suit.SuitGlowRules");

    private static float f(Object o) { return ((Number) o).floatValue(); }

    private static float wake(int way, float distance, float since) { return f(Round33GameTests.call(GLOW, "wake", way, distance, since, 0F)); }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void everySuitLightsInItsOwnWay(GameTestHelper h) {
        for (int way = 0; way < 4; way++) {
            h.assertTrue(wake(way, 20F, 0.05F) == 0F, "way " + way + ": far from the core it is dark at first");
            h.assertTrue(Math.abs(wake(way, 20F, 1.95F) - 1F) < 0.03F && wake(way, 0F, 3F) == 1F, "way " + way + ": and simply on after two seconds");
        }
        h.assertTrue(wake(3, 0F, 0.4F) == 0F, "the second shell is dark as a whole first");
        h.assertTrue(wake(3, 26F, 0.7F) > wake(3, 0F, 0.7F), "and its light comes back from the ends");
        h.assertTrue(wake(0, 0F, 0.1F) > 1F && wake(3, 26F, 0.7F) <= 1F, "only the others flare");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void aBladeTurnsOnceIntoTheHand(GameTestHelper h) {
        h.assertTrue(f(Round33GameTests.call(BLADE, "bladeSpin", 2F)) == 0F, "no spin during early hover");
        float mid = f(Round33GameTests.call(BLADE, "bladeSpin", 10.5F));
        h.assertTrue(mid > 90F && mid < 270F, "smooth mid spin: " + mid);
        h.assertTrue(f(Round33GameTests.call(BLADE, "bladeSpin", 18F)) == 360F, "once round when the hand has it");
        float[] crimson = (float[]) Round33GameTests.call(BLADE, "light", 0xFF2233), black = (float[]) Round33GameTests.call(BLADE, "light", 0x050505);
        h.assertTrue(crimson[0] > 0.95F && crimson[1] < 0.2F, "the colour of the blade is kept");
        h.assertTrue(black[2] > 0.9F, "a black blade has the light of its kind");
        h.succeed();
    }
}
