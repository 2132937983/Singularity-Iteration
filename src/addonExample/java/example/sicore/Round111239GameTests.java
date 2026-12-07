package example.sicore;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.239 (SlashBlade collab R1): cutting a model with a plane ({@code SplitClip}: the halves of a box, the values along
 * the cut edges, the faces that close it, two boxes kept apart), how the halves move ({@code SplitMotion}), and the nano
 * cut's two motion files: every bone SlashBlade would otherwise leave in its last pose is in them, with a key on every
 * frame, the blade is in its sheath at the start, on the click (tick 24) and at the end, and out of it while it waits.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111239GameTests {
    private Round111239GameTests() {}

    private static final int STRIDE = 12;

    private static Class<?> clip() { return Round33GameTests.common("client.split.SplitClip"); }

    private static float[] clip(float[] poly, float nx, float ny, float nz, float d, List<float[]> cuts) {
        return (float[]) Round33GameTests.call(clip(), "clip", poly, nx, ny, nz, d, cuts);
    }

    @SuppressWarnings("unchecked")
    private static List<float[]> caps(List<float[]> cuts, float nx, float ny, float nz) {
        return (List<float[]>) Round33GameTests.call(clip(), "caps", cuts, nx, ny, nz);
    }

    /** The six faces of a box; the texture u is the height, so its values along a cut can be checked. */
    static List<float[]> box(float x0, float y0, float z0, float x1, float y1, float z1) {
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] f = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}};
        List<float[]> out = new ArrayList<>();
        for (int[] face : f) {
            float[] p = new float[4 * STRIDE];
            for (int v = 0; v < 4; v++) {
                System.arraycopy(c[face[v]], 0, p, v * STRIDE, 3);
                p[v * STRIDE + 3] = c[face[v]][1];
            }
            out.add(p);
        }
        return out;
    }

    static float area(float[] poly, int stride) {
        double x = 0, y = 0, z = 0;
        int n = poly.length / stride;
        for (int i = 1; i + 1 < n; i++) {
            float[] a = new float[3], b = new float[3];
            for (int k = 0; k < 3; k++) {
                a[k] = poly[i * stride + k] - poly[k];
                b[k] = poly[(i + 1) * stride + k] - poly[k];
            }
            x += a[1] * b[2] - a[2] * b[1];
            y += a[2] * b[0] - a[0] * b[2];
            z += a[0] * b[1] - a[1] * b[0];
        }
        return (float) (Math.sqrt(x * x + y * y + z * z) / 2);
    }

    @GameTest(template = "empty", batch = "round111239_clip", timeoutTicks = 20)
    public static void aPlaneCutsABoxInTwoAndClosesIt(GameTestHelper h) {
        float nx = 0, ny = (float) Math.cos(0.36), nz = (float) Math.sin(0.36);
        List<float[]> cuts = new ArrayList<>();
        float total = 0, parts = 0;
        for (float[] face : box(-0.5F, 0, -0.5F, 0.5F, 2, 0.5F)) {
            float[] up = clip(face, nx, ny, nz, -ny, cuts), down = clip(face, -nx, -ny, -nz, ny, null);
            total += area(face, STRIDE);
            parts += area(up, STRIDE) + area(down, STRIDE);
            for (float[] half : new float[][]{up, down})
                for (int i = 0; i < half.length; i += STRIDE)
                    h.assertTrue(Math.abs(half[i + 3] - half[i + 1]) < 1.0E-4, "the texture is not interpolated along the cut");
            for (int i = 0; i < up.length; i += STRIDE)
                h.assertTrue(up[i + 1] * ny + up[i + 2] * nz - ny > -1.0E-4, "the upper half reaches below the plane");
            h.assertTrue(up.length / STRIDE <= 5 && down.length / STRIDE <= 5, "a cut quad has more than five corners");
        }
        h.assertTrue(Math.abs(total - parts) < 1.0E-3, "the halves have " + parts + " of the box's " + total + " surface");
        h.assertTrue(cuts.size() == 4, "the plane cuts " + cuts.size() + " of the four sides");
        List<float[]> caps = caps(cuts, nx, ny, nz);
        h.assertTrue(caps.size() == 1 && caps.get(0).length == 12, "a cut box is not closed by one four-sided face");
        h.assertTrue(Math.abs(area(caps.get(0), 3) - 1 / ny) < 1.0E-3, "the cut face has area " + area(caps.get(0), 3) + " instead of " + 1 / ny);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111239_caps", timeoutTicks = 20)
    public static void separateBoxesAreClosedOnTheirOwn(GameTestHelper h) {
        List<float[]> cuts = new ArrayList<>();
        for (float[] face : box(-0.4F, 0, 0, -0.1F, 1, 0.3F)) clip(face, 0, 1, 0, -0.5F, cuts);
        for (float[] face : box(0.1F, 0, 0, 0.4F, 1, 0.3F)) clip(face, 0, 1, 0, -0.5F, cuts);
        h.assertTrue(caps(cuts, 0, 1, 0).size() == 2, "two legs are closed by " + caps(cuts, 0, 1, 0).size() + " faces instead of two");
        List<float[]> none = new ArrayList<>();
        for (float[] face : box(0, 0, 0, 1, 1, 1)) {
            h.assertTrue(clip(face, 0, 1, 0, -2, none).length == 0, "something is above a plane over the box");
            h.assertTrue(clip(face, 0, -1, 0, 2, none).length == face.length, "a plane over the box cuts it");
        }
        h.assertTrue(none.isEmpty() && caps(none, 0, 1, 0).isEmpty(), "a plane that misses the box leaves a cut face");
        h.succeed();
    }

    private static float motion(String name, float age) {
        return (Float) Round33GameTests.call(Round33GameTests.common("client.split.SplitMotion"), name, age);
    }

    @GameTest(template = "empty", batch = "round111239_motion", timeoutTicks = 20)
    public static void theHalvesSlipThenFallThenBurnAway(GameTestHelper h) {
        for (String f : new String[]{"slide", "drop", "tip", "burn"}) {
            h.assertTrue(motion(f, 0) == 0, f + " does not start at 0");
            for (int t = 0; t < 21; t++) h.assertTrue(motion(f, t + 1) >= motion(f, t), f + " goes back at tick " + t);
        }
        h.assertTrue(motion("slide", 2) > 0.2F && motion("drop", 8) == 0 && motion("drop", 12) > 0, "the upper half does not slip first and fall later");
        h.assertTrue(motion("burn", 11) == 0 && motion("burn", 21) == 1, "the halves do not burn from tick 11 to tick 21");
        h.assertTrue(motion("heat", 0) == 1 && motion("heat", 8) < 0.5F && motion("heat", 16) > 0.5F, "the cut does not cool and glow again as it burns");
        h.succeed();
    }

    /** Bone -> frame -> position and rotation. */
    static Map<String, Map<Integer, float[]>> vmd(String file) {
        String path = "/assets/siteration/combostate/" + file;
        byte[] data;
        try (var in = Round33GameTests.common("armory.WingmanStrikes").getResourceAsStream(path)) {
            data = in.readAllBytes();
        } catch (Exception e) {
            throw new AssertionError(path, e);
        }
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if (!text(data, 0, 30).equals("Vocaloid Motion Data 0002")) throw new AssertionError(path + " is not a VMD file");
        Map<String, Map<Integer, float[]>> bones = new HashMap<>();
        int n = b.getInt(50), o = 54;
        for (int i = 0; i < n; i++, o += 111) {
            float[] key = new float[7];
            for (int k = 0; k < 7; k++) key[k] = b.getFloat(o + 19 + k * 4);
            bones.computeIfAbsent(text(data, o, 15), k -> new HashMap<>()).put(b.getInt(o + 15), key);
        }
        return bones;
    }

    private static String text(byte[] data, int from, int length) {
        int end = from;
        while (end < from + length && data[end] != 0) end++;
        return new String(data, from, end - from, Charset.forName("Shift_JIS"));
    }

    @GameTest(template = "empty", batch = "round111239_vmd", timeoutTicks = 20)
    public static void theNanoCutsMotionIsComplete(GameTestHelper h) {
        var blade = vmd("nano_cut.vmd");
        var body = vmd("nano_cut_pl.vmd");
        for (String bone : new String[]{"センター", "JointA1", "JointA2", "JointA3", "hardpointA", "JointB1", "JointB2", "JointB3", "hardpointB"})
            complete(h, blade, bone);
        for (String bone : new String[]{"全ての親", "body", "torso", "head", "left arm", "right arm", "left leg", "right leg"})
            complete(h, body, bone);
        for (int f : new int[]{0, 36, 48, 63}) h.assertTrue(apart(blade, f) < 0.01, "the blade is " + apart(blade, f) + " out of its sheath on frame " + f);
        for (int f = 11; f <= 25; f++) h.assertTrue(apart(blade, f) > 3, "the blade is in its sheath on frame " + f + ", while the cut waits");
        h.succeed();
    }

    static void complete(GameTestHelper h, Map<String, Map<Integer, float[]>> motion, String bone) { complete(h, motion, bone, 64); }

    static void complete(GameTestHelper h, Map<String, Map<Integer, float[]>> motion, String bone, int frames) {
        Map<Integer, float[]> keys = motion.get(bone);
        h.assertTrue(keys != null && keys.size() == frames, bone + " has " + (keys == null ? 0 : keys.size()) + " of " + frames + " keys");
        for (float[] k : keys.values()) {
            float l = k[3] * k[3] + k[4] * k[4] + k[5] * k[5] + k[6] * k[6];
            h.assertTrue(Math.abs(l - 1) < 1.0E-3, bone + " has a rotation of length " + l);
            for (float v : k) h.assertTrue(Float.isFinite(v), bone + " has a value that is not a number");
        }
    }

    /** Distance between the blade's grip and where it rests in the sheath, in eighths of a block. */
    static double apart(Map<String, Map<Integer, float[]>> m, int frame) {
        float[] a = m.get("hardpointA").get(frame), b = m.get("hardpointB").get(frame);
        return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
    }
}
