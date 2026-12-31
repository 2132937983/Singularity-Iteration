package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.318 (Wingman review 3, batch 3, demo choices A A A): the rules of the big moments. The finisher gathers for 0.6 s
 * while its gold ring closes, then the Wingmen strike two ticks apart before the closing blow; the sparks and smoke follow
 * the worse of health and durability at 60 % and 30 %, a heavy blow is one of 6 and a fifth of the health, low power starts
 * at 15 s of flight and clears above 20 s; the finisher charge cues at 50, 75 and 100 % only when it rises past them, and the
 * heat cools only after a quiet spell. The light, the animations and the sounds are seen and heard in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111318GameTests {
    private Round111318GameTests() {}

    private static Object t(String name, Object... args) { return Round33GameTests.call(Round33GameTests.common("armory.WingmanTension"), name, args); }

    @GameTest(template = "empty", batch = "round111318_finisher", timeoutTicks = 20)
    public static void theFinisherGathersThenStrikesInTurn(GameTestHelper h) {
        h.assertTrue((Integer) t("strikeAt", 8, 0) == 8 && (Integer) t("strikeAt", 8, 3) == 14, "the strikes are not two ticks apart");
        h.assertTrue((Integer) t("closeAt", 8, 4) == 16 && (Integer) t("closeAt", 28, 1) == 30, "the closing blow is not after the last strike");
        float last = Float.MAX_VALUE;
        for (int age = 0; age <= 12; age++) {
            float r = (Float) t("ring", (float) age);
            h.assertTrue(r < last, "the gold ring does not close at " + age);
            last = r;
        }
        h.assertTrue(Math.abs((Float) t("ring", 0F) - 3.2F) < 1.0E-4 && Math.abs((Float) t("ring", 12F) - 0.7F) < 1.0E-4
            && Math.abs((Float) t("ring", 30F) - 0.7F) < 1.0E-4, "the ring's radii");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111318_damage", timeoutTicks = 20)
    public static void damageShowsByHealthToo(GameTestHelper h) {
        Class<?> pose = Round33GameTests.common("armory.WingmanPoise");
        h.assertTrue((Integer) Round33GameTests.call(pose, "damageLevel", (Float) t("worst", 0.25F, 1F)) == 2, "a quarter of the health does not smoke");
        h.assertTrue((Integer) Round33GameTests.call(pose, "damageLevel", (Float) t("worst", 0.5F, 0.9F)) == 1, "half the health does not spark");
        h.assertTrue((Integer) Round33GameTests.call(pose, "damageLevel", (Float) t("worst", 1F, 1F)) == 0, "a sound suit shows damage");
        h.assertTrue((Float) t("worst", Float.NaN, 0.4F) == 0.4F, "a bad health number hides the wear");
        h.assertTrue((Boolean) t("heavy", 6F, 20F) && !(Boolean) t("heavy", 5F, 20F) && !(Boolean) t("heavy", 7F, 60F), "the heavy blow");
        h.assertTrue((Boolean) t("lowPower", false, 15) && (Boolean) t("lowPower", true, 18) && !(Boolean) t("lowPower", false, 18)
            && !(Boolean) t("lowPower", true, 21) && !(Boolean) t("lowPower", false, -1) && !(Boolean) t("lowPower", true, -2), "low power");
        h.assertTrue((Integer) t("shieldPercent", 0F, 5F) == 0 && (Integer) t("shieldPercent", 5F, 5F) == 100
            && (Integer) t("shieldPercent", 0.01F, 5F) == 1 && (Integer) t("shieldPercent", 3F, 0F) == 0, "the shield percent");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111318_heat", timeoutTicks = 20)
    public static void theChargeCuesOnceAndTheHeatCools(GameTestHelper h) {
        // 0.1.11.453: a note at every fifth of the charge, not at 50, 75 and 100
        h.assertTrue((Integer) t("chargeCue", 40, 65) == 3 && (Integer) t("chargeCue", 60, 80) == 4 && (Integer) t("chargeCue", 90, 100) == 5,
            "the cues at 60, 80 and 100");
        h.assertTrue((Integer) t("chargeCue", 40, 100) == 5, "a jump to full does not sound the last note");
        h.assertTrue((Integer) t("chargeCue", 100, 100) == 0 && (Integer) t("chargeCue", 80, 10) == 0 && (Integer) t("chargeCue", 42, 58) == 0,
            "a cue without crossing a step");
        h.assertTrue((Float) t("cool", 0.5F, 100) == 0.5F && (Float) t("cool", 0.5F, 101) < 0.5F && (Float) t("cool", 0F, 500) == 0F, "cooling");
        h.assertTrue((Float) t("heat", 0.95F, 0.12F) == 1F && (Float) t("glow", 0F) == 1F && Math.abs((Float) t("glow", 1F) - 1.7F) < 1.0E-4,
            "the heat and its glow");
        boolean any = false, all = true;
        for (int tick = 0; tick < 60; tick++) {
            boolean off = (Boolean) t("flickerOff", tick, 3);
            any |= off;
            all &= off;
        }
        h.assertTrue(any && !all, "the thrusters of a low-powered Wingman do not flicker");
        h.succeed();
    }
}
