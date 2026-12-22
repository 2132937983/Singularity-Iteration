package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.324 (escort audit batch C, the bodyguard on the ground): a guard seldom looks over its suit, never with a hostile near and
 * never at the same time as the others; the squad sets down one after another.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111324GameTests {
    private Round111324GameTests() {}

    @GameTest(template = "empty", batch = "round111324_guard", timeoutTicks = 20)
    public static void aGuardKeepsItsEyesUp(GameTestHelper h) {
        Class<?> poise = Round33GameTests.common("armory.WingmanPoise");
        int[] looks = new int[4];
        int together = 0;
        for (int t = 0; t < 6400; t++) {
            int now = 0;
            for (int id = 0; id < 4; id++) {
                if ((Boolean) Round33GameTests.call(poise, "checks", 100 + id, t, false)) { looks[id]++; now++; }
                h.assertTrue(!(Boolean) Round33GameTests.call(poise, "checks", 100 + id, t, true), "a guard checks its suit with a hostile near");
            }
            if (now > 1) together++;
        }
        for (int n : looks) h.assertTrue(n > 0 && n < 640, "a guard looks over its suit for " + n + " of 6400 ticks");
        h.assertTrue(together == 0, "guards in a row look down together for " + together + " ticks");
        Class<?> entity = Round33GameTests.common("armory.WingmanEntity");
        int front = (Integer) Round33GameTests.call(entity, "landDelay", 0), outer = (Integer) Round33GameTests.call(entity, "landDelay", 3);
        h.assertTrue(front == 100 && outer == 130, "the landing delays " + front + ", " + outer);
        h.succeed();
    }
}
