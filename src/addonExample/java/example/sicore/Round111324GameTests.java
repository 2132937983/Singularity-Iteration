package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.324 (escort audit batch C, the bodyguard on the ground): the walk and the run play at the speed of their feet at the
 * suit's walking and running pace; a standing suit steps round while it turns and climbs a step with its clip; a guard looks
 * round about one window in five and never checks its suit with a hostile near; a weapon is carried at the low ready; the
 * keyframe fade, the lean of a start and a stop, and the staggered landing keep their bounds. The look is seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111324GameTests {
    private Round111324GameTests() {}

    private static Class<?> choice() { return Round33GameTests.common("armory.WingmanKeyframeChoice"); }

    private static Object pick(float speed, float turn, float sinceStep) {
        return Round33GameTests.call(choice(), "onFoot", true, speed, 0.0, 99F, false, 99F, false, 7, 500, turn, sinceStep, false);
    }

    private static String name(Object pick) { return (String) Round33GameTests.call(pick, "name"); }

    private static float speed(Object pick) { return (Float) Round33GameTests.call(pick, "speed"); }

    private static float st(Class<?> c, String field) {
        try {
            var f = c.getDeclaredField(field);
            f.setAccessible(true);
            return ((Number) f.get(null)).floatValue();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111324_gait", timeoutTicks = 20)
    public static void theFeetDoNotSlide(GameTestHelper h) {
        Class<?> entity = Round33GameTests.common("armory.WingmanEntity");
        float walk = st(entity, "GROUND_WALK"), run = st(entity, "GROUND_RUN");
        Object w = pick(walk, 0, 99), r = pick(run, 0, 99);
        h.assertTrue(name(w).equals("walk") && Math.abs(speed(w) * st(choice(), "WALK_REF") - walk) < 1.0E-3, "the walk slides at " + speed(w));
        h.assertTrue(name(r).equals("run") && Math.abs(speed(r) * st(choice(), "RUN_REF") - run) < 1.0E-3, "the run slides at " + speed(r));
        h.assertTrue(name(pick(0, 5F, 99)).equals("turn_r") && name(pick(0, -5F, 99)).equals("turn_l"), "no step round on a turn");
        h.assertTrue(name(pick(0, 1F, 99)).startsWith("idle_") && name(pick(walk, 8F, 99)).equals("walk"), "a step round when it stands still or walks");
        h.assertTrue(name(pick(walk, 0, 2F)).equals("step_up") && name(pick(walk, 0, 7F)).equals("walk"), "the step up");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111324_guard", timeoutTicks = 20)
    public static void aGuardKeepsItsEyesUp(GameTestHelper h) {
        int actions = 0, checks = 0;
        for (int t = 0; t < 120 * 200; t += 120) {
            String calm = (String) Round33GameTests.call(choice(), "base", true, 100F, 7, t, false);
            String alert = (String) Round33GameTests.call(choice(), "base", true, 100F, 7, t, true);
            if (!calm.equals("idle_stand")) actions++;
            if (calm.equals("idle_check")) checks++;
            h.assertTrue(!alert.equals("idle_check"), "a guard checks its suit with a hostile near");
        }
        h.assertTrue(actions >= 25 && actions <= 60 && checks > 0, "guard actions in " + actions + " of 200 windows, checks " + checks);
        Class<?> entity = Round33GameTests.common("armory.WingmanEntity");
        int front = (Integer) Round33GameTests.call(entity, "landDelay", 0), outer = (Integer) Round33GameTests.call(entity, "landDelay", 3);
        h.assertTrue(front == 100 && outer == 130, "the landing delays " + front + ", " + outer);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111324_carry", timeoutTicks = 20)
    public static void aWeaponIsCarriedLow(GameTestHelper h) {
        Class<?> pose = Round33GameTests.common("armory.WingmanPose");
        Class<?> hold = Round33GameTests.common("armory.WingmanPose$Hold");
        Object ranged = hold.getEnumConstants()[2], bow = hold.getEnumConstants()[4];
        float[] p = new float[6], b = new float[6];
        Round33GameTests.call(pose, "lowReady", p, ranged, false, 1F);
        Round33GameTests.call(pose, "lowReady", b, bow, false, 1F);
        h.assertTrue(Math.abs(p[0] - st(pose, "LOW_GUN_X")) < 1.0E-5 && p[3] < -0.5F, "the gun is not held low in both hands");
        h.assertTrue(java.util.Arrays.equals(b, new float[6]), "a bow changed");
        Class<?> poise = Round33GameTests.common("armory.WingmanPoise");
        float m = 0;
        int n = 0;
        while (m < 1 && n < 20) { m = (Float) Round33GameTests.call(poise, "fade", m, true, 1F); n++; }
        h.assertTrue(n == 5, "the fade takes " + n + " ticks");
        float dip = (Float) Round33GameTests.call(poise, "footPitch", 1F), flare = (Float) Round33GameTests.call(poise, "footPitch", -1F);
        h.assertTrue(dip == 7F && flare == -5F, "the lean on foot " + dip + ", " + flare);
        h.succeed();
    }
}
