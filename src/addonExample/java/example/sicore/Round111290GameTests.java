package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.290: the Armory holo table (ArmoryTableRules): the stored suits take turns on the hologram, a unit install keeps
 * its suit there, the status lights, and the arms ease in and out. (Client rules by reflection; no client classes.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111290GameTests {
    private Round111290GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static int c(Class<?> r, String name) {
        try {
            return r.getField(name).getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void holoTableRules(GameTestHelper h) {
        Class<?> r = Round33GameTests.common("client.armory.ArmoryTableRules");
        int turn = c(r, "TURN_TICKS"), installTicks = c(r, "INSTALL_TICKS");
        int stored = 0b101010;   // suits 1, 3, 5
        h.assertTrue((int) call(r, "featured", stored, -1, 0L, 0L) == 1, "first stored suit first");
        h.assertTrue((int) call(r, "featured", stored, -1, 0L, (long) turn) == 3, "then the next one");
        h.assertTrue((int) call(r, "featured", stored, -1, 0L, 3L * turn) == 1, "and round again");
        h.assertTrue((int) call(r, "featured", 0, -1, 0L, 50L) == -1, "nothing stored: no hologram");
        h.assertTrue((int) call(r, "featured", stored, 4, 1000L, 1000L + installTicks - 1) == 4, "the installed suit stays");
        h.assertTrue((int) call(r, "featured", stored, 4, 1000L, 1000L + installTicks) != 4, "then the turns go on");
        // status lights
        int empty = c(r, "EMPTY"), home = c(r, "HOME"), out = c(r, "OUT"), working = c(r, "WORKING");
        h.assertTrue((int) call(r, "status", false, false, true) == empty, "empty");
        h.assertTrue((int) call(r, "status", true, false, false) == home, "stored");
        h.assertTrue((int) call(r, "status", true, false, true) == working, "serviced");
        h.assertTrue((int) call(r, "status", false, true, true) == out, "out as a Wingman wins");
        // arms: ease in within 13 ticks, fold back the same way
        float w = 0F;
        for (int i = 0; i < 13; i++) w = (float) call(r, "approach", w, 1F, 1F);
        h.assertTrue(w == 1F, "arms out " + w);
        w = (float) call(r, "approach", w, 0F, 4F);
        h.assertTrue(w > 0.6F && w < 0.7F, "arms folding " + w);
        h.assertTrue((boolean) call(r, "installing", 0L) && !(boolean) call(r, "installing", (long) c(r, "INSTALL_WORK")), "install work window");
        float[] rest = new float[3], work = new float[3];
        call(r, "armPose", 0F, 0F, 1, rest);
        call(r, "armPose", 1F, 0F, 1, work);
        h.assertTrue(rest[0] == 0F && work[0] > 0.3F, "the arm turns inward " + work[0]);
        h.assertTrue(work[1] < 0F && rest[1] >= 0F, "the arm leans over the table " + work[1]);   // 0.1.11.301: folded upright
        h.succeed();
    }
}
