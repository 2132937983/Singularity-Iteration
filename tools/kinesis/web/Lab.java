import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import java.io.*;
import java.util.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.teavm.jso.JSExport;
import org.teavm.jso.typedarrays.Float32Array;

/** PROJECT KINESIS: the door between the page and the classes of the mod. Nothing is worked out a second time in the page. */
public final class Lab {
    private static final Map<String, ArmsModel> MODELS = new LinkedHashMap<>();
    private static final List<ArmsModel> LIST = new ArrayList<>();
    private static final float[] GEAR = new float[Gear.COUNT];
    private static Act act;
    private static String scene = "stand", suit = "suit_nano";
    private static float pace = 1, open;
    private static int seed = 7, order = -1;
    private static boolean first;

    public static void main(String[] a) { }

    @JSExport public static int load(String data) {
        byte[] b = new byte[data.length()];
        for (int i = 0; i < b.length; i++) b[i] = (byte) data.charAt(i);
        try { ArmsModel m = ArmsModel.read(new ByteArrayInputStream(b)); MODELS.put(m.name, m); LIST.add(m); return LIST.size() - 1; } catch (IOException x) { throw new RuntimeException(x); }
    }

    @JSExport public static String name(int m) { return LIST.get(m).name; }

    /** name, bone, parent, level, faces, blocks, gears it uses; a line for each component. */
    @JSExport public static String parts(int m) {
        StringBuilder s = new StringBuilder();
        for (ArmsModel.Part p : LIST.get(m).parts) {
            int n = 0;
            for (int b : p.block) n = Math.max(n, b + 1);
            s.append(p.name).append('|').append(p.bone).append('|').append(p.parent).append('|').append(p.level).append('|').append(p.faces.length).append('|').append(n).append('|');
            for (ArmsModel.Drive d : p.drives) s.append(Gear.values()[d.channel()].name()).append(',');
            s.append('\n');
        }
        return s.toString();
    }

    private static Float32Array out(float[] f, int n) { Float32Array a = new Float32Array(n); for (int i = 0; i < n; i++) a.set(i, f[i]); return a; }

    /** For each face: component, flags, four corners (x y z u v), normal. */
    @JSExport public static Float32Array mesh(int m) {
        ArmsModel a = LIST.get(m);
        float[] f = new float[a.faces() * 25];
        int k = 0;
        for (ArmsModel.Part p : a.parts) for (int i = 0; i < p.faces.length; i++) { f[k++] = p.index; f[k++] = p.flags[i]; for (float v : p.faces[i]) f[k++] = v; }
        return out(f, k);
    }

    @JSExport public static Float32Array grown(int m, int part, float g) {
        ArmsModel.Part p = LIST.get(m).parts.get(part);
        float[][] q = ArmsModel.grown(p, g);
        float[] f = new float[q.length * 25];
        int k = 0;
        for (float[] v : q) { f[k++] = part; f[k++] = 0; for (float x : v) f[k++] = x; }
        return out(f, k);
    }

    @JSExport public static String scenes() {
        StringBuilder s = new StringBuilder();
        for (Act.Scene c : Act.ALL) if (c.item() == null || MODELS.containsKey(c.item())) s.append(c.id()).append('|').append(c.title()).append('|').append(c.seconds()).append('|').append(c.item() == null ? "" : c.item()).append('\n');
        return s.toString();
    }

    @JSExport public static String gears() { StringBuilder s = new StringBuilder(); for (Gear g : Gear.values()) s.append(g.name()).append('|'); return s.toString(); }

    private static void fresh() {
        act = new Act(scene, suit, MODELS::get);
        act.pace = pace;
        act.seed = seed;
        act.order = order < 0 ? null : Donning.Way.values()[order];
        act.actor.first = first;
        act.step(1 / 60F);                                                      // before the first step nobody stands anywhere
    }

    @JSExport public static void stage(String id, String on) { scene = id; suit = on; fresh(); }

    /** order -1: the one that belongs to the suit. */
    @JSExport public static void dress(float p, int s, int o) { pace = p; seed = s; order = o; }

    /** The ways through the air, 25 points each. */
    @JSExport public static Float32Array paths() {
        Donning d = act.actor.donning;
        if (d == null) return out(new float[0], 0);
        float[] f = new float[d.pieces.size() * 75];
        int k = 0;
        Matrix4f m = new Matrix4f();
        for (Donning.Piece p : d.pieces) for (int i = 0; i < 25; i++) {
            Vector3f v = d.place(p, p.start + p.length * Donning.SEAT * i / 24F, act.actor.body.bones[p.bone.ordinal()], act.actor.body.pose.root, 0, m).transformPosition(new Vector3f(p.part.middle));
            f[k++] = v.x; f[k++] = v.y; f[k++] = v.z;
        }
        return out(f, k);
    }

    @JSExport public static void open(float v) { open = v; }

    @JSExport public static float time() { return act.t; }

    @JSExport public static void to(float t) {
        if (t < act.t - 1e-4F) fresh();
        act.to(t);
    }

    /** The picture out of the eyes has springs of its own: who changes to it in the middle of a scene gets there by the scene. */
    @JSExport public static void first(boolean on) {
        if (first == on) return;
        first = on;
        float t = act.t;
        fresh();
        act.to(t);
    }

    @JSExport public static Float32Array eye() { Vector3f e = act.actor.eye(); return out(new float[]{e.x, e.y, e.z, act.actor.in.lookDown, act.height, act.travelX, act.travelZ}, 7); }

    /** draws: model, component, light, grown, ghost, matrix; then -1; then rays: from, to, width, colour, strength. */
    @JSExport public static Float32Array frame() {
        float[][] f = {new float[4096]};
        int[] k = {0};
        List<float[]> rays = new ArrayList<>();
        act.draw(new Actor.Painter() {
            @Override public void part(ArmsModel m, ArmsModel.Part p, Matrix4f at, float light, float grown, float ghost) {
                if (k[0] + 32 > f[0].length) f[0] = Arrays.copyOf(f[0], f[0].length * 2);
                float[] o = f[0];
                o[k[0]++] = LIST.indexOf(m); o[k[0]++] = p.index; o[k[0]++] = light; o[k[0]++] = grown; o[k[0]++] = ghost;
                at.get(o, k[0]);
                k[0] += 16;
            }
            @Override public void ray(Vector3f a, Vector3f b, float w, int c, float s) { rays.add(new float[]{a.x, a.y, a.z, b.x, b.y, b.z, w, (c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, s}); }
        });
        float[] o = Arrays.copyOf(f[0], k[0] + 1 + rays.size() * 11);
        o[k[0]++] = -1;
        for (float[] r : rays) for (float v : r) o[k[0]++] = v;
        return out(o, k[0]);
    }

    /** Joints (x y z, parent), then four goals with their miss. */
    @JSExport public static Float32Array bones() {
        Body b = act.actor.body;
        float[] f = new float[Bone.ALL.length * 4 + 16];
        int k = 0;
        for (Bone o : Bone.ALL) { Vector3f p = b.bones[o.ordinal()].transformPosition(new Vector3f(o.pivot)); f[k++] = p.x; f[k++] = p.y; f[k++] = p.z; f[k++] = o.parent == null ? -1 : o.parent.ordinal(); }
        for (int i = 0; i < 4; i++) { f[k++] = b.goal[i].x; f[k++] = b.goal[i].y; f[k++] = b.goal[i].z; f[k++] = act.actor.item == null && i < 2 ? -1 : b.miss[i]; }
        return out(f, k);
    }

    /** What the body is at: for the panel beside the bones. */
    @JSExport public static String state() {
        Body b = act.actor.body;
        StringBuilder s = new StringBuilder();
        for (String n : new String[]{"FOREARM_L", "FOREARM_R", "SHIN_L", "SHIN_R"}) s.append(Math.round(Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(b.pose.at(Bone.valueOf(n)).w)))))).append('|');
        s.append(Math.round(b.phase * 100)).append('|').append(act.actor.in.hold.name());
        Donning d = act.actor.donning;
        if (d != null) for (Donning.Piece p : d.pieces) s.append('\n').append(p.part.name).append('|').append(p.start).append('|').append(p.length).append('|').append(p.at(act.actor.worn));
        return s.toString();
    }

    @JSExport public static void gear(int g, float v) { GEAR[g] = v; }

    @JSExport public static Float32Array pose(int m, float apart) {
        ArmsModel a = LIST.get(m);
        Matrix4f[] at = new Matrix4f[a.parts.size()];
        boolean suit = a.name.startsWith("suit_");
        GEAR[Gear.SHUT.ordinal()] = open;
        for (ArmsModel.Part p : a.parts) {
            Matrix4f l = ArmsModel.local(p, GEAR, new Matrix4f());
            ArmsModel.Part r = p;
            while (r.parent >= 0) r = a.parts.get(r.parent);
            if (suit && r != p && open > 0 && !Donning.shuts(p)) Donning.unfold(r, p, open, l);
            at[p.index] = p.parent < 0 ? l : new Matrix4f(at[p.parent]).mul(l);
        }
        float[] f = new float[at.length * 16];
        for (ArmsModel.Part p : a.parts) {
            Vector3f d = new Vector3f();
            for (ArmsModel.Part q = p; ; q = a.parts.get(q.parent)) {
                Vector3f v = new Vector3f(q.middle);
                if (q.parent >= 0) v.sub(a.parts.get(q.parent).middle); else v.sub(0, 16 * (Bone.of(q.bone) == null ? 0 : 1), 0).mul(.6F);
                d.add(v);
                if (q.parent < 0) break;
            }
            new Matrix4f().translate(d.mul(apart)).mul(at[p.index]).get(f, p.index * 16);
        }
        return out(f, f.length);
    }
}
