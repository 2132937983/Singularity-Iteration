package fieldpreview;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The real baked armour, posed by the real rig, as the game would draw it on a player. */
final class Mannequin {
    /** x y z, normal, u v, texture (0 quantum, 1 nano, 2 plain, 3 bronze). */
    static final int STRIDE = 9;
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final int[] BONE = {WingmanRig.HEAD, WingmanRig.BODY, WingmanRig.RIGHT_ARM, WingmanRig.LEFT_ARM, WingmanRig.RIGHT_LEG, WingmanRig.LEFT_LEG};
    static final float[][] REST = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};
    /** Boxes of the body under the armour: from, size. */
    private static final float[][] BODY = {{-4, -8, -4, 8, 8, 8}, {-4, 0, -2, 8, 12, 4}, {-3, -2, -2, 4, 12, 4}, {-1, -2, -2, 4, 12, 4}, {-2, 0, -2, 4, 12, 4}, {-2, 0, -2, 4, 12, 4}};

    private final Map<String, List<float[]>> quads = new TreeMap<>();
    private final int texture;

    Mannequin(Path assets, String suit) throws Exception {
        texture = suit.equals("quantum") ? 0 : suit.equals("nano") ? 1 : 3;
        if (texture == 3) return;
        for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
            try (Reader r = Files.newBufferedReader(assets.resolve("armor_models/" + suit + "_" + piece + ".json"))) {
                for (var e : JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("parts").entrySet()) {
                    for (var q : e.getValue().getAsJsonArray()) {
                        var v = q.getAsJsonObject().getAsJsonArray("v");
                        var n = q.getAsJsonObject().getAsJsonArray("n");
                        float[] quad = new float[23];
                        for (int i = 0; i < 20; i++) quad[i] = v.get(i).getAsFloat();
                        for (int i = 0; i < 3; i++) quad[20 + i] = n.get(i).getAsFloat();
                        quads.computeIfAbsent(e.getKey().replace("hand", "arm"), k -> new ArrayList<>()).add(quad);
                    }
                }
            }
        }
    }

    static WingmanRig.Part[] standing() {
        WingmanRig.Part[] p = new WingmanRig.Part[WingmanRig.BONES];
        p[0] = new WingmanRig.Part(0, 24, 0, 0, 0, 0);
        for (int i = 0; i < 6; i++) p[BONE[i]] = new WingmanRig.Part(REST[i][0], REST[i][1], REST[i][2], 0, 0, 0);
        return p;
    }

    /** What the frame shows of it: the model, and its skin for the field (four corners of 9 floats a face). */
    record Posed(float[] mesh, List<float[]> skin) {}

    /** @param root feet relative to the eye, turned as the whole body is */
    Posed pose(Matrix4f root, WingmanRig.Part[] parts, boolean headless) {
        float[] out = new float[STRIDE * 6 * 1200];
        int n = 0;
        List<float[]> skin = new ArrayList<>();
        Vector3f p = new Vector3f(), normal = new Vector3f();
        for (int i = 0; i < 6; i++) {
            if (headless && i == 0) continue;
            var part = parts[BONE[i]];
            Matrix4f m = new Matrix4f(root).scale(-1, -1, 1).scale(0.9375F).translate(0, -1.501F, 0)
                .translate(part.x() / 16, part.y() / 16, part.z() / 16).rotateZYX(part.zRot(), part.yRot(), part.xRot());
            List<float[]> all = new ArrayList<>(box(BODY[i]));
            int plain = all.size();
            all.addAll(quads.getOrDefault(PARTS[i], List.of()));
            for (int k = 0; k < all.size(); k++) {
                float[] q = all.get(k), corner = new float[36];
                m.transformDirection(normal.set(q[20], q[21], q[22])).normalize();
                for (int c = 0; c < 4; c++) {
                    m.transformPosition(p.set(q[c * 5] / 16, q[c * 5 + 1] / 16, q[c * 5 + 2] / 16));
                    float[] at = {p.x, p.y, p.z, (q[c * 5] + REST[i][0]) / 16, (24 - q[c * 5 + 1] - REST[i][1]) / 16, (q[c * 5 + 2] + REST[i][2]) / 16, normal.x, normal.y, normal.z};
                    System.arraycopy(at, 0, corner, c * 9, 9);
                }
                if (k >= plain || texture == 3) skin.add(corner);
                if (n + 54 > out.length) out = Arrays.copyOf(out, out.length * 2);
                for (int c : new int[]{0, 1, 2, 0, 2, 3}) {
                    out[n++] = corner[c * 9];
                    out[n++] = corner[c * 9 + 1];
                    out[n++] = corner[c * 9 + 2];
                    out[n++] = normal.x;
                    out[n++] = normal.y;
                    out[n++] = normal.z;
                    out[n++] = q[c * 5 + 3];
                    out[n++] = q[c * 5 + 4];
                    out[n++] = k < plain ? texture == 3 ? 3 : 2 : texture;
                }
            }
        }
        return new Posed(Arrays.copyOf(out, n), skin);
    }

    private static List<float[]> box(float[] b) {
        float x0 = b[0], y0 = b[1], z0 = b[2], x1 = x0 + b[3], y1 = y0 + b[4], z1 = z0 + b[5];
        float[][] f = {{x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1}, {x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, 0, 0, 1},
            {x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, -1, 0, 0}, {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0},
            {x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, 0, -1, 0}, {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0}};
        List<float[]> out = new ArrayList<>();
        for (float[] s : f) {
            float[] q = new float[23];
            for (int c = 0; c < 4; c++) System.arraycopy(s, c * 3, q, c * 5, 3);
            System.arraycopy(s, 12, q, 20, 3);
            out.add(q);
        }
        return out;
    }
}
