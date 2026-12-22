package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.72: the gather before the barrier starts only on the way up through Mach 0.8, is called off when the flight falls back
 * or takes too long, and eases in. What the crossing looks like is not a timeline any more (0.1.11.444, {@code FlightField}).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round11572GameTests {
    private Round11572GameTests() {}

    private static Object call(String name, Object... args) { return Round33GameTests.call(Round33GameTests.common("suit.WarpRules"), name, args); }

    private static float f(String name, Object... args) { return (Float) call(name, args); }

    private static boolean b(String name, Object... args) { return (Boolean) call(name, args); }

    @GameTest(template = "empty", batch = "round11572_gather", timeoutTicks = 20)
    public static void gather(GameTestHelper h) {
        h.assertTrue(b("gatherStarts", 0.64, 0.66) && !b("gatherStarts", 0.66, 0.64) && !b("gatherStarts", 0.85, 0.9)
            && !b("gatherStarts", Double.NaN, 0.9), "the gather starts wrong");
        h.assertTrue(b("gatherCancels", 0.55, 5) && b("gatherCancels", 0.9, 61) && !b("gatherCancels", 0.85, 20), "the gather is not called off");
        h.assertTrue(f("gather", 0F) == 0 && f("gather", 6F) > 0.5F && f("gather", 12F) == 1 && f("gather", 50F) == 1, "the gather does not ease in");
        h.succeed();
    }
}
