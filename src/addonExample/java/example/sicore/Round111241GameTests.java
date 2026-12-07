package example.sicore;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Random;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.241 (SlashBlade collab R3): the quantum blade's nine paths without SlashBlade or a client: how the cuts are shared
 * ({@code PathShare}), their interference ({@code InterferenceField}: N paths in phase are N squared, dark fringes, paths
 * to different targets do not interfere, the picture is the field), the art's numbers, its motion, the tiles a model breaks
 * into ({@code ShatterTiles}) and the files of the screen effect.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111241GameTests {
    private Round111241GameTests() {}

    private static Class<?> share() { return Round33GameTests.common("armory.blade.PathShare"); }

    private static int next(boolean[] alive, int... taken) { return (Integer) Round33GameTests.call(share(), "next", alive, taken); }

    @GameTest(template = "empty", batch = "round111241_share", timeoutTicks = 20)
    public static void nineCutsAreSharedEvenly(GameTestHelper h) {
        int[][] expected = {{9}, {5, 4}, {3, 3, 3}, {3, 2, 2, 2}, {2, 2, 2, 2, 1}, {2, 2, 2, 1, 1, 1}, {1, 1, 1, 1, 1, 1, 1, 1, 1}};
        for (int[] e : expected) {
            int sum = 0;
            for (int t = 0; t < e.length; t++) {
                int got = (Integer) Round33GameTests.call(share(), "share", e.length, t);
                h.assertTrue(got == e[t], "of " + e.length + " targets, target " + t + " takes " + got + " cuts instead of " + e[t]);
                sum += got;
            }
            h.assertTrue(sum == 9, e.length + " targets take " + sum + " cuts");
            // the server gives them out one by one, with the same result while all live
            boolean[] alive = new boolean[e.length];
            java.util.Arrays.fill(alive, true);
            int[] taken = new int[e.length];
            for (int c = 0; c < 9; c++) taken[next(alive, taken)]++;
            h.assertTrue(java.util.Arrays.equals(taken, e), "one by one, " + e.length + " targets take " + java.util.Arrays.toString(taken));
        }
        h.assertTrue(next(new boolean[]{false, true, true}, 1, 3, 2) == 2, "the cuts of a dead target do not go to the one with the fewest");
        h.assertTrue(next(new boolean[]{false, false}, 1, 1) == -1 && next(new boolean[0]) == -1, "a cut finds a target among the dead");
        h.succeed();
    }

    private static Object field(float[] x, float[] z, int[] group, float[] tx, float[] tz) {
        try {
            return Round33GameTests.common("client.armory.InterferenceField")
                .getConstructor(float[].class, float[].class, int[].class, float[].class, float[].class, float.class).newInstance(x, z, group, tx, tz, 6F);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static float at(Object field, float x, float z, float lock) { return (Float) Round33GameTests.call(field, "at", x, z, lock, 3F); }

    /** Nine paths, not evenly placed, to one target at (4, 1). */
    private static Object one() {
        float[] x = new float[9], z = new float[9];
        Random random = new Random(5);
        for (int i = 0; i < 9; i++) {
            x[i] = 4 + (float) Math.cos(i * 0.7) * (1.8F + random.nextFloat());
            z[i] = 1 + (float) Math.sin(i * 0.7) * (1.8F + random.nextFloat());
        }
        return field(x, z, new int[9], new float[]{4}, new float[]{1});
    }

    @GameTest(template = "empty", batch = "round111241_waves", timeoutTicks = 20)
    public static void wavesInPhaseAddUpAtTheTarget(GameTestHelper h) {
        Object f = one();
        h.assertTrue(Math.abs(at(f, 4, 1, 1) - 1) < 1.0E-3, "at the target nine paths in phase give " + at(f, 4, 1, 1) + " of N squared");
        h.assertTrue(at(f, 4, 1, 0) < 0.7F, "before they lock the target is already bright (" + at(f, 4, 1, 0) + ")");
        float darkest = 1, brightest = 0;
        for (float r = 0.3F; r < 2.5F; r += 0.1F)
            for (float a = 0; a < 6.28F; a += 0.2F) {
                float i = at(f, 4 + r * (float) Math.cos(a), 1 + r * (float) Math.sin(a), 1);
                h.assertTrue(i >= 0 && i <= 1, "the intensity is " + i);
                darkest = Math.min(darkest, i);
                brightest = Math.max(brightest, i);
            }
        h.assertTrue(darkest < 0.01F, "there are no dark fringes (the darkest place has " + darkest + ")");
        h.assertTrue(brightest < 1 - 1.0E-3, "somewhere else is as bright as the target");
        h.assertTrue(at(f, 10.5F, 1, 1) == 0, "the fringes have no end");
        Class<?> type = Round33GameTests.common("client.armory.InterferenceField");
        float alone = (Float) Round33GameTests.call(type, "weight", 1), two0 = (Float) Round33GameTests.call(type, "weight", 2);
        h.assertTrue(alone < 0.2F && alone < two0 && two0 < (Float) Round33GameTests.call(type, "weight", 3), "a path with nothing to interfere with lights the ground");
        // two paths to two targets: two outcomes, so no fringes between them
        Object two = field(new float[]{0, 4}, new float[]{0, 0}, new int[]{0, 1}, new float[]{0, 4}, new float[]{1, 1});
        Object first = field(new float[]{0}, new float[]{0}, new int[]{0}, new float[]{0}, new float[]{1});
        Object second = field(new float[]{4}, new float[]{0}, new int[]{0}, new float[]{4}, new float[]{1});
        for (float x = -3; x < 7; x += 0.37F) {
            float sum = Math.min(1, at(first, x, 1.5F, 1) + at(second, x, 1.5F, 1));
            h.assertTrue(Math.abs(at(two, x, 1.5F, 1) - sum) < 1.0E-4, "the paths to two targets interfere at x " + x);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111241_picture", timeoutTicks = 20)
    public static void thePictureIsTheField(GameTestHelper h) {
        Object f = one();
        int size = 48;
        Round33GameTests.call(f, "prepare", size, -2F, -5F, 12F);
        float[] out = new float[size * size];
        for (float lock : new float[]{0, 0.4F, 1}) {
            Round33GameTests.call(f, "fill", out, lock, 3F);
            for (int p = 0; p < out.length; p += 7) {
                float x = -2 + (p % size + 0.5F) * 12F / size, z = -5 + (p / size + 0.5F) * 12F / size;
                h.assertTrue(Math.abs(out[p] - at(f, x, z, lock)) < 2.0E-3, "pixel " + p + " is " + out[p] + " instead of " + at(f, x, z, lock) + " (lock " + lock + ")");
            }
        }
        Class<?> type = Round33GameTests.common("client.armory.InterferenceField");
        int last = -1;
        for (float i : new float[]{0, 0.25F, 0.5F, 0.75F, 1}) {
            int c = (Integer) Round33GameTests.call(type, "colour", i), sum = (c & 255) + (c >> 8 & 255) + (c >> 16 & 255);
            h.assertTrue(c >>> 24 == 255 && sum > last, "brighter light is not drawn brighter at " + i);
            last = sum;
        }
        h.assertTrue(((Integer) Round33GameTests.call(type, "colour", 0F) & 0xFFFFFF) == 0, "darkness is not black, so it would glow");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111241_art", timeoutTicks = 20)
    public static void theArtsNumbersMotionAndFiles(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> blade = Round33GameTests.common("armory.blade.CollabBlade");
        double[] range = (double[]) blade.getField("PATHS_RANGE").get(null);
        float[] damage = (float[]) blade.getField("PATHS_DAMAGE").get(null);
        float[] nano = (float[]) blade.getField("NANO_CUT_DAMAGE").get(null);
        for (int i = 0; i < 3; i++) {
            h.assertTrue(i == 0 || range[i] > range[i - 1] && damage[i] > damage[i - 1], "art " + i + " is no better than the one before it");
            h.assertTrue(damage[i] * 9 > nano[i] && damage[i] * 3 < nano[i], "nine cuts (" + damage[i] * 9 + ") on one target are not stronger than the nano cut ("
                + nano[i] + "), or three are");
        }
        int click = blade.getField("PATHS_CLICK_TICK").getInt(null), cut = blade.getField("PATHS_CUT_TICK").getInt(null), sheathe = blade.getField("PATHS_SHEATHE_TICK").getInt(null);
        h.assertTrue(cut == 10 && sheathe == 19 && click == 25, "the ticks of the art are not those of its motion");
        var motion = Round111239GameTests.vmd("quantum_paths.vmd");
        var body = Round111239GameTests.vmd("quantum_paths_pl.vmd");
        for (String bone : new String[]{"センター", "JointA1", "JointA2", "JointA3", "hardpointA", "JointB1", "JointB2", "JointB3", "hardpointB"})
            Round111239GameTests.complete(h, motion, bone);
        for (String bone : new String[]{"全ての親", "body", "torso", "head", "left arm", "right arm", "left leg", "right leg"})
            Round111239GameTests.complete(h, body, bone);
        // frames are 1.5 to a tick; the click is between two, so just before and just after it
        for (int f : new int[]{0, 12, 38, 48, 63})
            h.assertTrue(Round111239GameTests.apart(motion, f) < 0.01, "the blade is " + Round111239GameTests.apart(motion, f) + " out of its sheath on frame " + f);
        for (int f = 18; f <= 28; f++) h.assertTrue(Round111239GameTests.apart(motion, f) > 3, "the blade is in its sheath on frame " + f + ", while the cuts wait");
        for (String f : new String[]{"post/quantum_split", "program/quantum_split"})
            h.assertTrue(Round111231GameTests.json("assets/siteration/shaders/" + f + ".json").toString().contains("siteration:quantum_split"), f + " does not run the effect");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            h.assertTrue(!l.get("slash_art.siteration.collapse_cut").getAsString().isBlank(), lang + " does not name the art");
        }
        h.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", batch = "round111241_tiles", timeoutTicks = 20)
    public static void aFaceBreaksIntoTilesThatLeave(GameTestHelper h) {
        Class<?> type = Round33GameTests.common("client.split.ShatterTiles");
        float[] side = Round111239GameTests.box(0, 0, 0, 0.5F, 0.75F, 0.25F).get(2);   // 0.5 x 0.75
        List<float[]> tiles = (List<float[]>) Round33GameTests.call(type, "tiles", side, 0.25F);
        h.assertTrue(tiles.size() == 6, "a face of 0.5 by 0.75 is " + tiles.size() + " tiles of 0.25 instead of 6");
        float area = 0;
        for (float[] t : tiles) {
            area += Round111239GameTests.area(t, 12);
            for (int i = 0; i < t.length; i += 12) h.assertTrue(Math.abs(t[i + 3] - t[i + 1]) < 1.0E-5, "a tile does not keep its piece of the texture");
        }
        h.assertTrue(Math.abs(area - 0.375F) < 1.0E-5, "the tiles cover " + area + " of the face's 0.375");
        float[] triangle = java.util.Arrays.copyOf(side, 36);
        h.assertTrue(((List<float[]>) Round33GameTests.call(type, "tiles", triangle, 0.1F)).size() == 1, "a triangle is cut up");
        for (float chance : new float[]{0, 0.5F, 1}) {
            float leaves = (Float) Round33GameTests.call(type, "leaves", chance);
            h.assertTrue((Float) Round33GameTests.call(type, "drift", leaves, chance) == 0 && (Float) Round33GameTests.call(type, "size", leaves, chance) == 1,
                "a tile moves or shrinks before it leaves");
            h.assertTrue((Float) Round33GameTests.call(type, "drift", leaves + 5, chance) > 0, "a tile does not leave");
            h.assertTrue((Float) Round33GameTests.call(type, "size", 20F, chance) <= 0, "a tile outlasts the smoke of the death");
        }
        h.succeed();
    }
}
