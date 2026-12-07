package example.sicore;

import com.google.gson.JsonObject;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.242 (SlashBlade collab R4): the singularity blade's black hole without SlashBlade or a client ({@code HorizonMath}):
 * it is hotter the smaller it is and turns from red to blue, what it pulls ends up circling it, and tidal force stretches
 * the nearer parts more. The art's numbers and ticks, its motion and the files of its shaders.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111242GameTests {
    private Round111242GameTests() {}

    private static Class<?> math() { return Round33GameTests.common("armory.blade.HorizonMath"); }

    private static float f(String name, Object... args) { return (Float) Round33GameTests.call(math(), name, args); }

    private static float[] colour(float kelvin) { return (float[]) Round33GameTests.call(math(), "colour", kelvin); }

    @GameTest(template = "empty", batch = "round111242_hawking", timeoutTicks = 20)
    public static void aSmallerBlackHoleIsHotter(GameTestHelper h) {
        h.assertTrue(f("mass", 0F) == 1 && f("mass", 1F) == 0 && f("mass", 2F) == 0, "it does not evaporate from its whole mass to none");
        float before = 0;
        for (float x = 0; x <= 0.95F; x += 0.05F) {
            float mass = f("mass", x), kelvin = f("kelvin", mass);
            h.assertTrue(kelvin > before, "at " + x + " of its evaporation it is no hotter than before");
            h.assertTrue(Math.abs(kelvin * mass - 1000) < 0.5F, "temperature times mass is " + kelvin * mass + " at " + x + ": it is not inversely proportional");
            before = kelvin;
        }
        float end = f("kelvin", 0F);
        h.assertTrue(Float.isFinite(end) && end > 15_000, "at the end it is " + end + " K");
        float[] cold = colour(1000), orange = colour(2500), white = colour(6600), blue = colour(end);
        h.assertTrue(cold[0] > 0.9F && cold[1] < 0.35F && cold[2] < 0.05F, "at 1000 K it is not red");
        h.assertTrue(orange[0] > orange[1] && orange[1] > orange[2] && orange[1] > cold[1], "at 2500 K it is not orange");
        h.assertTrue(white[0] > 0.95F && white[1] > 0.95F && white[2] > 0.95F, "at 6600 K it is not white");
        h.assertTrue(blue[2] > blue[1] && blue[1] > blue[0], "at the end it is not blue");
        float red = 2;
        for (float k = 1000; k < 20_000; k += 500) {
            float[] c = colour(k);
            for (float v : c) h.assertTrue(v >= 0 && v <= 1, "at " + k + " K a colour is " + v);
            float share = c[0] / (c[0] + c[2]);
            h.assertTrue(share <= red + 2.0E-3F, "at " + k + " K it turns back to red");
            red = share;
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111242_pull", timeoutTicks = 20)
    public static void whatIsPulledEndsUpCircling(GameTestHelper h) {
        Vec3 hole = new Vec3(3, 2, -1);
        for (Vec3 from : new Vec3[]{new Vec3(10.5, 0.9, -1), new Vec3(3, 0.9, 6), new Vec3(-2, 5, -4), new Vec3(3.2, 2, -1), new Vec3(3, 9, -1)}) {
            Vec3 at = from;
            double turned = 0;
            for (int tick = 0; tick < 28; tick++) {
                Vec3 v = (Vec3) Round33GameTests.call(math(), "pull", at, hole, Math.min(1, (tick + 1) / 6.0), 0.0);
                h.assertTrue(v.length() < 1, "it is thrown at " + v.length() + " blocks a tick");
                Vec3 next = at.add(v);
                Vec3 a = at.subtract(hole), b = next.subtract(hole);
                if (tick > 20) turned += Math.abs(Math.atan2(a.x * b.z - a.z * b.x, a.x * b.x + a.z * b.z));
                at = next;
            }
            double d = at.distanceTo(hole);
            h.assertTrue(d > 1.5 && d < 2.8, "from " + from + " it ends up " + d + " blocks from the hole instead of 2");
            h.assertTrue(turned > 0.3, "from " + from + " it does not circle the hole (" + turned + ")");
        }
        Vec3 free = (Vec3) Round33GameTests.call(math(), "pull", new Vec3(8, 2, -1), hole, 1.0, 0.0);
        Vec3 half = (Vec3) Round33GameTests.call(math(), "pull", new Vec3(8, 2, -1), hole, 1.0, 0.5);
        Vec3 none = (Vec3) Round33GameTests.call(math(), "pull", new Vec3(8, 2, -1), hole, 1.0, 1.0);
        h.assertTrue(Math.abs(half.length() - free.length() / 2) < 1.0E-6 && none.length() < 1.0E-9, "knockback resistance does not weaken the pull");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111242_tide", timeoutTicks = 20)
    public static void tidalForceStretchesTheNearerParts(GameTestHelper h) {
        float last = 0, place = 0;
        for (double r = 0.2; r < 10; r += 0.2) {
            float k = f("tide", r, 1F);
            h.assertTrue(k > 0 && k <= 1 && k >= last, "at " + r + " blocks a point is drawn to " + k + " of its distance, less than a nearer one");
            h.assertTrue(k * r > place, "at " + r + " blocks a point passes a nearer one");
            h.assertTrue(f("tide", r, 0F) == 1, "without a hole something is stretched");
            last = k;
            place = (float) (k * r);
        }
        // a body from 1.5 to 2.5 blocks away becomes longer toward the hole
        double near = 1.5 * f("tide", 1.5, 1F), far = 2.5 * f("tide", 2.5, 1F);
        h.assertTrue(far - near > 1.4, "a body one block long is " + (far - near) + " long near the hole");
        h.assertTrue(f("tide", 9.0, 1F) > 0.97F, "far away something is still stretched");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111242_art", timeoutTicks = 20)
    public static void theArtsNumbersMotionAndFiles(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> blade = Round33GameTests.common("armory.blade.CollabBlade");
        double[] pull = (double[]) blade.getField("HORIZON_PULL").get(null), burst = (double[]) blade.getField("HORIZON_BURST").get(null);
        float[] damage = (float[]) blade.getField("HORIZON_DAMAGE").get(null), paths = (float[]) blade.getField("PATHS_DAMAGE").get(null);
        for (int i = 0; i < 3; i++) {
            h.assertTrue(i == 0 || pull[i] > pull[i - 1] && burst[i] > burst[i - 1] && damage[i] > damage[i - 1], "art " + i + " is no better than the one before it");
            h.assertTrue(pull[i] > burst[i] && burst[i] > 3, "art " + i + " does not burst over those it has drawn into its circle");
            h.assertTrue(damage[i] < paths[i] * 9 && damage[i] > paths[i] * 3, "on one enemy the burst is stronger than nine quantum cuts, or weaker than three");
        }
        int[] ticks = new int[5];
        String[] names = {"HORIZON_CUT_TICK", "HORIZON_POINT_TICK", "HORIZON_CLICK_TICK", "HORIZON_DARK_TICK", "HORIZON_BURST_TICK"};
        for (int i = 0; i < 5; i++) ticks[i] = blade.getField(names[i]).getInt(null);
        h.assertTrue(java.util.Arrays.equals(ticks, new int[]{5, 11, 26, 36, 39}), "the art's ticks are " + java.util.Arrays.toString(ticks));
        // a title longer than its 20 bytes would push every key out of place
        var motion = Round111239GameTests.vmd("singularity_horizon.vmd");
        var body = Round111239GameTests.vmd("singularity_horizon_pl.vmd");
        for (String bone : new String[]{"センター", "JointA1", "JointA2", "JointA3", "hardpointA", "JointB1", "JointB2", "JointB3", "hardpointB"})
            Round111239GameTests.complete(h, motion, bone, 79);
        for (String bone : new String[]{"全ての親", "body", "torso", "head", "left arm", "right arm", "left leg", "right leg"})
            Round111239GameTests.complete(h, body, bone, 79);
        for (int f : new int[]{0, 5, 39, 58, 62, 78})
            h.assertTrue(Round111239GameTests.apart(motion, f) < 0.01, "the blade is " + Round111239GameTests.apart(motion, f) + " out of its sheath on frame " + f);
        for (int f = 11; f <= 27; f++) h.assertTrue(Round111239GameTests.apart(motion, f) > 3, "the blade is in its sheath on frame " + f + ", while the hole pulls");
        for (String f : new String[]{"post/singularity_dark", "program/singularity_dark"})
            h.assertTrue(Round111231GameTests.json("assets/siteration/shaders/" + f + ".json").toString().contains("siteration:singularity_dark"), f + " does not run the effect");
        // every uniform the black hole's shader is given is in its file and its source
        String json = Round33GameTests.resource("/assets/siteration/shaders/core/event_horizon.json");
        String source = Round33GameTests.resource("/assets/siteration/shaders/core/event_horizon.fsh") + Round33GameTests.resource("/assets/siteration/shaders/core/event_horizon.vsh");
        for (String u : new String[]{"View", "Proj", "Centre", "Axis", "Hot", "Radius", "Size", "Time", "Disk", "Heat", "Glow", "Scene", "SceneDepth"})
            h.assertTrue(json.contains("\"" + u + "\"") && source.matches("(?s).*uniform \\w+ " + u + ";.*"), "the black hole's shader has no " + u);
        h.assertTrue(Round33GameTests.resource("/assets/siteration/shaders/post/singularity_lens.json") == null, "the old screen-wide lens is still there");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            h.assertTrue(!l.get("slash_art.siteration.event_horizon.desc").getAsString().isBlank(), lang + " does not describe the art");
        }
        h.succeed();
    }
}
