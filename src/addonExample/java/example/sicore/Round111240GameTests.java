package example.sicore;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.240 (SlashBlade collab R2): the nano cut without SlashBlade: the strip it cuts ({@code CutPlane}: its axes and
 * roll, what it reaches and misses, where it goes through a body, the level aim), its numbers and its click on the tick the
 * motion sheathes the blade; the light of the blade ({@code SlashPattern}); the pieces of a lower half with nothing under
 * them ({@code SplitClip.loose}); and the screen effect's files.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111240GameTests {
    private Round111240GameTests() {}

    private static Class<?> plane() { return Round33GameTests.common("armory.blade.CutPlane"); }

    private static Object strip(Vec3 look) {
        return Round33GameTests.call(plane(), "of", new Vec3(0, 1.2, 0), look, 0.36, 16.0, 2.5);
    }

    private static Vec3 axis(Object p, String name) { return (Vec3) Round33GameTests.call(p, name); }

    private static boolean crosses(Object p, double x, double y, double z) {
        return (Boolean) Round33GameTests.call(p, "crosses", new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.95, z + 0.3));
    }

    @GameTest(template = "empty", batch = "round111240_strip", timeoutTicks = 20)
    public static void theStripReachesWhatIsOnIt(GameTestHelper h) {
        for (Vec3 look : new Vec3[]{new Vec3(0, 0, 1), new Vec3(1, 0, 0), new Vec3(0.3, -0.5, -0.8), new Vec3(0, 1, 0), new Vec3(0, -1, 0)}) {
            Object p = strip(look);
            Vec3 f = axis(p, "forward"), a = axis(p, "across"), n = axis(p, "normal");
            for (Vec3 v : new Vec3[]{f, a, n}) h.assertTrue(Math.abs(v.length() - 1) < 1.0E-6, "an axis of the strip along " + look + " has length " + v.length());
            h.assertTrue(Math.abs(f.dot(a)) + Math.abs(f.dot(n)) + Math.abs(a.dot(n)) < 1.0E-6, "the axes of the strip along " + look + " are not square");
        }
        Object p = strip(new Vec3(0, 0, 1));
        // looking along +z the right side is -x
        h.assertTrue(axis(p, "normal").y > 0.9 && axis(p, "across").x < 0 && axis(p, "across").y < 0, "the strip's right side is not the lower one");
        h.assertTrue(crosses(p, 0, 0, 5) && crosses(p, 0, 0, 16), "the strip misses what is ahead");
        h.assertTrue(crosses(p, 2.3, 0, 8) && crosses(p, -2.3, 0, 8), "the strip misses one of its sides");
        h.assertTrue(!crosses(p, 0, 0, -1) && !crosses(p, 0, 0, 17) && !crosses(p, 3.6, 0, 8) && !crosses(p, -3.6, 0, 8),
            "the strip reaches behind, past its end or past its sides");
        h.assertTrue(!crosses(p, 0, 4, 8) && !crosses(p, 0, -4, 8), "the strip reaches far above or below itself");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111240_aim", timeoutTicks = 20)
    public static void theCutGoesThroughTheBodyAndLevel(GameTestHelper h) {
        Object p = strip(new Vec3(0, 0, 1));
        for (double x : new double[]{-2.5, 0, 2.5})
            for (double feet : new double[]{-1.5, 0, 1.5})
                for (double height : new double[]{0.7, 1.95, 2.9}) {
                    double at = (Double) Round33GameTests.call(p, "heightThrough", new Vec3(x, feet, 6), height);
                    h.assertTrue(at >= height * 0.3 - 1.0E-6 && at <= height * 0.75 + 1.0E-6, "the cut goes through a body of " + height + " at " + at);
                }
        double middle = (Double) Round33GameTests.call(p, "heightThrough", new Vec3(0, 0, 6), 1.95);
        h.assertTrue(Math.abs(middle - 1.2) < 1.0E-6, "straight ahead the cut is at " + middle + " instead of its own height");
        for (float[] a : new float[][]{{10, 0}, {24, 0}, {30, -0.5F}, {-20, 0.34F}}) {
            Vec3 aim = (Vec3) Round33GameTests.call(plane(), "aim", a[0], 0F);
            h.assertTrue(Math.abs(aim.y - a[1]) < 0.01, "a cut at pitch " + a[0] + " goes by " + aim.y + " instead of " + a[1]);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111240_numbers", timeoutTicks = 20)
    public static void betterCutsReachFurtherAndHitHarder(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> blade = Round33GameTests.common("armory.blade.CollabBlade");
        double[] length = (double[]) blade.getField("NANO_CUT_LENGTH").get(null), width = (double[]) blade.getField("NANO_CUT_HALF_WIDTH").get(null);
        float[] damage = (float[]) blade.getField("NANO_CUT_DAMAGE").get(null);
        h.assertTrue(length.length == 3 && width.length == 3 && damage.length == 3, "there are not three cuts");
        for (int i = 1; i < 3; i++)
            h.assertTrue(length[i] > length[i - 1] && width[i] > width[i - 1] && damage[i] > damage[i - 1], "cut " + i + " is no better than the one before it");
        h.assertTrue(blade.getField("NANO_CUT_TICK").getInt(null) == 5 && blade.getField("NANO_CLICK_TICK").getInt(null) == 24,
            "the cut and the click are not on the motion's ticks 5 and 24");
        for (String f : new String[]{"post/nano_still", "program/nano_still"})
            h.assertTrue(Round111231GameTests.json("assets/siteration/shaders/" + f + ".json").toString().contains("siteration:nano_still"), f + " does not run the effect");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            h.assertTrue(!l.get("slash_art.siteration.piezo_cleave").getAsString().isBlank(), lang + " does not name the art");
        }
        h.succeed();
    }

    private static float light(float u, float v, float head, float fade) {
        return (Float) Round33GameTests.call(Round33GameTests.common("client.armory.SlashPattern"), "body", u, v, head, fade, 7L);
    }

    @GameTest(template = "empty", batch = "round111240_light", timeoutTicks = 20)
    public static void theBladesLightHasThreadsAndBreaksUp(GameTestHelper h) {
        float fresh = 0, old = 0, min = 1, max = 0;
        for (int i = 1; i < 40; i++)
            for (int j = 0; j < 20; j++) {
                float a = light(i / 40F, j / 20F, 1, 0);
                h.assertTrue(a >= 0 && a <= 1, "the light is " + a);
                fresh += a;
                old += light(i / 40F, j / 20F, 1, 0.7F);
                if (j == 5 && i > 12 && i < 28) {
                    min = Math.min(min, a);
                    max = Math.max(max, a);
                }
                h.assertTrue(light(i / 40F, j / 20F, i / 40F - 0.01F, 0) == 0, "the light is ahead of the blade");
                h.assertTrue(light(i / 40F, j / 20F, 1, 1) == 0, "the light outlasts its fade");
            }
        h.assertTrue(max > min * 1.5F, "the light is flat along the sweep (" + min + " to " + max + ")");
        h.assertTrue(old < fresh * 0.6F && old > 0, "the light does not break up as it fades (" + fresh + " to " + old + ")");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111240_loose", timeoutTicks = 20)
    public static void aCutOffHandIsLooseAndTheBodyIsNot(GameTestHelper h) {
        List<float[]> body = new ArrayList<>(Round111239GameTests.box(-0.25F, 0, -0.12F, 0, 0.75F, 0.12F));
        body.addAll(Round111239GameTests.box(0, 0, -0.12F, 0.25F, 0.75F, 0.12F));
        body.addAll(Round111239GameTests.box(-0.25F, 0.75F, -0.12F, 0.25F, 1.1F, 0.12F));
        int own = body.size();
        body.addAll(Round111239GameTests.box(0.3F, 0.95F, 0.6F, 0.5F, 1.1F, 0.8F));   // a hand in front of it
        boolean[] loose = (boolean[]) Round33GameTests.call(Round33GameTests.common("client.split.SplitClip"), "loose", body, 0.04F);
        for (int i = 0; i < loose.length; i++) h.assertTrue(loose[i] == i >= own, "face " + i + " of " + own + " body faces is loose: " + loose[i]);
        // a spider's lower half: legs apart from each other, all on the ground
        List<float[]> legs = new ArrayList<>(Round111239GameTests.box(0, 0, 0, 0.1F, 0.4F, 0.1F));
        legs.addAll(Round111239GameTests.box(1, 0, 0, 1.1F, 0.3F, 0.1F));
        for (boolean l : (boolean[]) Round33GameTests.call(Round33GameTests.common("client.split.SplitClip"), "loose", legs, 0.04F))
            h.assertTrue(!l, "a leg on the ground is loose");
        Class<?> motion = Round33GameTests.common("client.split.SplitMotion");
        float early = (Float) Round33GameTests.call(motion, "fall", 4F, 1F), late = (Float) Round33GameTests.call(motion, "fall", 20F, 1F);
        h.assertTrue(early > 0 && early < 1 && late == 1, "a loose piece falls " + early + ", then " + late + " of the 1 block to the ground");
        h.succeed();
    }
}
