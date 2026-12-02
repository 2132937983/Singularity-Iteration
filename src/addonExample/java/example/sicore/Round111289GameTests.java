package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.289: the timeline of the first-person suit-up (SuitUpRules): the units come online one by one within 2 s, the
 * short version (in combat) brings them all at once, and an impact settles. (Client rules by reflection; no client classes.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111289GameTests {
    private Round111289GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static int c(Class<?> r, String name) {
        try {
            return r.getField(name).getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void suitUpTimeline(GameTestHelper h) {
        Class<?> r = Round33GameTests.common("client.suit.SuitUpRules");
        // 3 units: 6 ticks apart; 13 units: squeezed into 40 ticks
        float gap3 = (float) call(r, "moduleGap", 3), gap13 = (float) call(r, "moduleGap", 13);
        h.assertTrue(gap3 == 6F, "gap for 3 units " + gap3);
        h.assertTrue(gap13 * 12 <= 40F && gap13 > 3F, "gap for 13 units " + gap13);
        float first = (float) call(r, "moduleAt", true, 0, 13), last = (float) call(r, "moduleAt", true, 12, 13);
        h.assertTrue(first == 40F && last - first <= 40F, "units come online " + first + " .. " + last);
        // the lids shut before the boot; the list after the boot, the units after energy and shield
        int shut = c(r, "SHUT"), boot = c(r, "BOOT"), list = c(r, "LIST");
        int energy = c(r, "ENERGY"), shield = c(r, "SHIELD");
        h.assertTrue(shut < boot && boot < list && list < energy && energy < shield && shield < first, "order " + shut + " " + boot + " " + list + " " + energy + " " + shield);
        // the short version: every unit at once, a short end
        float s0 = (float) call(r, "moduleAt", false, 0, 8), s7 = (float) call(r, "moduleAt", false, 7, 8);
        h.assertTrue(s0 == s7 && s0 < 10F, "short version units " + s0 + " / " + s7);
        h.assertTrue((float) call(r, "end", false, 8) <= 60F, "short version ends within 3 s");
        // the full version with 8 units reaches its title within 4 s and ends after the title (50 ticks)
        float done8 = (float) call(r, "done", true, 8), end8 = (float) call(r, "end", true, 8);
        h.assertTrue(done8 > (float) call(r, "moduleAt", true, 7, 8) && done8 <= 80F && end8 >= done8 + 50, "done " + done8 + ", end " + end8);
        // no units: the title after the shield line
        h.assertTrue((float) call(r, "done", true, 0) > 24F, "title without units");
        // an impact is sharp at once and gone after 8 ticks; nothing before it starts
        float i0 = (float) call(r, "impact", 0F), i4 = (float) call(r, "impact", 4F), i8 = (float) call(r, "impact", 8F), ineg = (float) call(r, "impact", -1F);
        h.assertTrue(i0 == 1F && i4 < 0.25F && i8 == 0F && ineg == 0F, "impact " + i0 + " / " + i4 + " / " + i8 + " / " + ineg);
        h.succeed();
    }
}
