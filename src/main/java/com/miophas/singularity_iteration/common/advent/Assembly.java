// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.joml.Vector3f;

/**
 * 0.1.11.463: what a piece of armour is built from (armor_models/assembly/*.json, made and checked by tools/advent/assembly.py). The
 * item stays one item: this is only how it looks while it comes and goes.
 */
public final class Assembly {
    public enum Kind { LINING, FRAME, PLATE, POWER, JOINT, SENSOR }

    /** The joints of a body, in the order of {@link Body#joint}. */
    public static final List<String> JOINTS = List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    /**
     * One component. {@code middle} and {@code reach} (half its size) are in pixels round the joint; {@code axis} points the way it
     * comes from (zero: it does not slide on); {@code need}: what has to be home before; {@code ring}: it closes round the limb in two halves.
     */
    public static final class Part {
        public final String id, mesh, pack;
        public final int index, joint, weight, layer;
        public final Kind kind;
        public final boolean ring;
        public final float[] axis, middle = new float[3], reach = new float[3];
        /** Runs of faces in the mesh: first, last, first, last. */
        public final int[] faces;
        final List<String> wants = new ArrayList<>();
        public int[] need = {};
        /** Number of its group in the piece. */
        public int group;
        /** Steps of needs below it. */
        public int depth;
        /** 0.1.12: the bone that carries it (a {@link Bone}), -1: the whole joint does; and its number in the model it was built with, -1: none. */
        public int bone = -1, source = -1;

        Part(int index, JsonObject o) {
            this.index = index;
            id = o.get("id").getAsString();
            mesh = o.get("part").getAsString();
            pack = o.get("pack").getAsString();
            joint = JOINTS.indexOf(mesh.replace("_hand", "_arm"));
            kind = Kind.valueOf(o.get("kind").getAsString().toUpperCase(java.util.Locale.ROOT));
            weight = o.get("weight").getAsInt();
            layer = o.get("layer").getAsInt();
            ring = o.has("ring");
            axis = new float[3];
            if (o.has("axis")) for (int i = 0; i < 3; i++) axis[i] = o.getAsJsonArray("axis").get(i).getAsFloat();
            faces = ints(o.getAsJsonArray("faces"));
            if (o.has("need")) for (JsonElement e : o.getAsJsonArray("need")) wants.add(e.getAsString());
        }

        /** Faces {@code from} to {@code to} of a mesh part. {@code axis} null: it closes round the limb in two halves. */
        private Part(int index, String mesh, String id, String pack, Kind kind, int weight, int layer, float[] axis, int from, int to) {
            this.index = index;
            this.id = id;
            this.mesh = mesh;
            this.pack = pack;
            this.kind = kind;
            this.weight = weight;
            joint = JOINTS.indexOf(mesh);
            this.layer = layer;
            ring = axis == null;
            this.axis = axis == null ? new float[3] : axis;
            faces = new int[]{from, to};
        }

        public boolean slides() { return axis[0] != 0 || axis[1] != 0 || axis[2] != 0; }

        public boolean left() { return id.endsWith("_l"); }

        /** Whether face {@code i} of its mesh part belongs to it. */
        public boolean has(int i) {
            for (int k = 0; k < faces.length; k += 2) if (i >= faces[k] && i <= faces[k + 1]) return true;
            return false;
        }

        /** The box of its faces; {@code quads}: 4 x (x y z u v) per face. */
        void measure(float[][] quads) {
            float[] lo = {1e9F, 1e9F, 1e9F}, hi = {-1e9F, -1e9F, -1e9F};
            for (int k = 0; k < faces.length; k += 2) for (int i = faces[k]; i <= faces[k + 1] && i < quads.length; i++)
                for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++) {
                    lo[a] = Math.min(lo[a], quads[i][c * 5 + a]);
                    hi[a] = Math.max(hi[a], quads[i][c * 5 + a]);
                }
            for (int a = 0; a < 3; a++) {
                middle[a] = (lo[a] + hi[a]) / 2;
                reach[a] = (hi[a] - lo[a]) / 2;
            }
        }
    }

    public final List<Part> parts;
    public final List<String> packs;
    /** The middle of the piece on a standing body, in pixels of the model (y down from the neck). */
    public final float[] middle = new float[3];
    public final int depth;

    private static final float[][] PIVOT = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};

    private Assembly(List<Part> parts) {
        this.parts = List.copyOf(parts);
        Map<String, Integer> index = new HashMap<>();
        Map<String, Integer> groups = new LinkedHashMap<>();
        for (Part p : parts) {
            index.put(p.id, p.index);
            p.group = groups.computeIfAbsent(p.pack, k -> groups.size());
        }
        packs = List.copyOf(groups.keySet());
        for (Part p : parts) p.need = p.wants.stream().filter(index::containsKey).mapToInt(index::get).toArray();
        int most = 0;
        for (int round = 0; round < parts.size(); round++) for (Part p : parts) for (int n : p.need) {
            if (parts.get(n).depth >= p.depth) p.depth = parts.get(n).depth + 1;
            if (p.depth > parts.size()) throw new IllegalArgumentException("the needs of " + p.id + " go round in a circle");
            most = Math.max(most, p.depth);
        }
        depth = most;
    }

    /** {@code meshes}: the faces of each mesh part, 4 x (x y z u v) in pixels (more numbers per face are fine). */
    public static Assembly read(Reader json, Map<String, float[][]> meshes) {
        List<Part> parts = new ArrayList<>();
        for (JsonElement e : JsonParser.parseReader(json).getAsJsonObject().getAsJsonArray("components")) parts.add(new Part(parts.size(), e.getAsJsonObject()));
        for (Part p : parts) p.measure(meshes.getOrDefault(p.mesh, new float[0][]));
        return new Assembly(parts).centre();
    }

    /**
     * For armour of any other mod, and the plain one of this: a shell round each joint. Trunk and limbs shut round the body in a front
     * and a back half, a helmet comes down from above. {@code meshes}: one mesh per joint, by the names of {@link #JOINTS}. {@code upper}: how many faces
     * of a limb (from the first on) go with its upper half, the others go with the lower one; a limb that is not in there goes as one.
     */
    public static Assembly plain(Map<String, float[][]> meshes, Map<String, Integer> upper) {
        List<Part> parts = new ArrayList<>();
        for (String joint : JOINTS) {
            float[][] quads = meshes.get(joint);
            if (quads == null || quads.length == 0) continue;
            String side = joint.startsWith("left") ? "_l" : joint.startsWith("right") ? "_r" : "";
            String limb = side.isEmpty() ? joint : joint.substring(joint.indexOf('_') + 1), pack = side.isEmpty() ? "core" : limb + side;
            int n = quads.length, cut = upper.getOrDefault(joint, n);
            if (cut > 0) parts.add(new Part(parts.size(), joint, limb + side, pack, Kind.FRAME, joint.equals("body") ? 3 : 2, 1, joint.equals("head") ? new float[]{0, -1, 0} : null, 0, cut - 1));
            if (cut < n) parts.add(new Part(parts.size(), joint, "lower" + limb + side, pack, Kind.FRAME, 2, 1, null, cut, n - 1));
            Bone[] bones = Frame.of(Frame.Joint.ALL[JOINTS.indexOf(joint)]);
            if (upper.containsKey(joint)) for (Part p : parts) if (p.mesh.equals(joint)) p.bone = bones[p.id.startsWith("lower") ? 1 : 0].ordinal();
            if (bones.length < 3) parts.get(parts.size() - 1).bone = bones[bones.length - 1].ordinal();
        }
        for (Part p : parts) p.measure(meshes.get(p.mesh));
        return new Assembly(parts).centre();
    }

    // ---------------------------------------------------------------- 0.1.12: what was built out of components comes in them
    /** The body under the plates of a bone: middle and half its size, pixels (x to the left, y up, z ahead). */
    private static float[] flesh(Bone b) {
        float s = b.name().endsWith("_R") ? -1 : 1;
        return switch (b) {
            case HEAD -> new float[]{0, 28, 0, 4, 4, 4};
            case CHEST -> new float[]{0, 18, 0, 4, 6, 2};
            case PELVIS -> new float[]{0, 11, 0, 4, 2, 2};
            case SHOULDER_L, SHOULDER_R, UPPERARM_L, UPPERARM_R -> new float[]{6 * s, 21, 0, 2, 3, 2};
            case FOREARM_L, FOREARM_R -> new float[]{6 * s, 15.4F, 0, 2, 2.6F, 2};
            case HAND_L, HAND_R -> new float[]{6 * s, 12.4F, 0, 2, .4F, 2};
            case HIP_L, HIP_R, THIGH_L, THIGH_R -> new float[]{2 * s, 9, 0, 2, 3, 2};
            case SHIN_L, SHIN_R -> new float[]{2 * s, 3.75F, 0, 2, 2.25F, 2};
            default -> new float[]{2 * s, .75F, 0, 2, .75F, 2};
        };
    }

    /**
     * The way a component comes off the body it lies on: the side on which it stands out furthest, as the model of the game counts it (y down, z behind).
     * Null: it goes round the limb and comes in two halves. What covers the end of a limb comes from that end.
     */
    private static float[] way(ArmsModel.Part p, Bone b) {
        float[] f = flesh(b);
        Vector3f m = p.middle, h = p.half;
        boolean trunk = b == Bone.CHEST || b == Bone.PELVIS;                      // what has straps before it and a frame behind it shuts round it too
        boolean round = (trunk ? Math.abs(m.x) < h.x + f[3] - 2 : Math.abs(m.x - f[0]) + f[3] <= h.x + .5F) && m.z - h.z <= -f[5] && m.z + h.z >= f[5];
        if (round) {
            if (b.name().startsWith("FOOT")) return new float[]{0, 1, 0};
            return b == Bone.HEAD || m.y + h.y > f[1] + f[4] + .9F && !(trunk && p.level == 1) ? new float[]{0, -1, 0} : null;
        }
        float[] mid = {m.x, m.y, m.z}, half = {h.x, h.y, h.z}, out = new float[3];
        float best = -Float.MAX_VALUE;
        for (int a : new int[]{2, 0, 1}) for (int s = 1; s > -2; s -= 2) {
            if (a == 1 && s < 0) continue;                                       // nothing comes up from between the legs
            float gap = s * (mid[a] - f[a]) - half[a] - f[3 + a];
            if (gap <= best + .01F) continue;
            best = gap;
            out = new float[3];
            out[a] = a == 0 ? s : -s;
        }
        return out;
    }

    private static String pack(ArmsModel.Part p, Frame.Joint j, Kind kind, float[] way) {
        String side = p.name.endsWith("_r") ? "_r" : "_l";
        return switch (j) {
            case HEAD -> kind == Kind.SENSOR || p.level > 1 && way != null && way[2] < 0 ? "visor" : "helm";
            case BODY -> kind == Kind.POWER || way != null && way[2] > 0 ? "power" : p.level > 1 && (p.name.endsWith("_l") || p.name.endsWith("_r")) ? "breast" + side : "core";
            case RIGHT_ARM, LEFT_ARM -> (j == Frame.Joint.LEFT_ARM ? "arm_l" : "arm_r");
            case RIGHT_LEG, LEFT_LEG -> (j == Frame.Joint.LEFT_LEG ? "leg_l" : "leg_r");
        };
    }

    /**
     * The components of a model as they were built ({@link ArmsModel}): each is one part, on the bone that carries it. The lining is there first and a frame lies on it; what hangs on
     * another component, or lies over a frame, waits for that; what is behind the back is what drives the suit. {@code what}: those of this piece; {@code meshes}: their faces at
     * rest, joint by joint in the order of the model.
     */
    public static Assembly of(ArmsModel m, Predicate<ArmsModel.Part> what, Map<String, float[][]> meshes) {
        List<Part> parts = new ArrayList<>();
        List<ArmsModel.Part> from = new ArrayList<>();
        Map<Integer, Integer> index = new HashMap<>();
        int[] run = new int[JOINTS.size()];
        for (ArmsModel.Part c : m.parts) {
            if (!what.test(c) || c.faces.length == 0) continue;
            Bone b = Bone.of(c.bone);
            Frame.Joint j = Frame.joint(b);
            boolean back = j == Frame.Joint.BODY && c.middle.z < -2;
            float[] way = c.level == 0 ? new float[3] : back && c.level > 1 ? new float[]{0, 0, 1} : way(c, b);
            Kind kind = c.level == 0 ? Kind.LINING : c.kind.equals("face") ? Kind.SENSOR : back && c.level > 1 ? Kind.POWER : c.level == 1 ? Kind.FRAME : Kind.PLATE;
            float size = 8 * c.half.x * c.half.y * c.half.z;
            int i = parts.size(), first = run[j.ordinal()];
            Part p = new Part(i, JOINTS.get(j.ordinal()), c.name, pack(c, j, kind, way), kind, c.level == 0 || size < 100 ? 1 : size < 350 ? 2 : 3, Math.min(2, c.level), way, first, first + c.faces.length - 1);
            run[j.ordinal()] += c.faces.length;
            p.bone = b.ordinal();
            p.source = c.index;
            index.put(c.index, i);
            parts.add(p);
            from.add(c);
        }
        for (Part p : parts) if (p.kind != Kind.LINING) {
            ArmsModel.Part c = from.get(p.index);
            Part on = c.parent >= 0 && index.containsKey(c.parent) ? parts.get(index.get(c.parent)) : null;
            float best = Float.MAX_VALUE;
            if (on == null) for (Part q : parts) {
                if (q == p || !q.mesh.equals(p.mesh) || q.kind != (p.layer > 1 ? Kind.FRAME : Kind.LINING) || p.layer < 2 && q.bone != p.bone) continue;
                float d = from.get(q.index).middle.distanceSquared(c.middle);
                if (d < best) { best = d; on = q; }
            }
            if (on != null) p.wants.add(on.id);
            if (p.layer == 1 && p.pack.equals("power")) for (Part q : parts) if (q.kind == Kind.FRAME && q.pack.equals("core") && q.bone == p.bone) { p.wants.add(q.id); break; }
        }
        for (Part p : parts) p.measure(meshes.get(p.mesh));
        return new Assembly(parts).centre();
    }

    /** Which part the component {@code source} of the model is; -1: none of this piece. */
    public int taken(int source) {
        for (Part p : parts) if (p.source == source) return p.index;
        return -1;
    }

    private Assembly centre() {
        float mass = 0;
        for (Part p : parts) {
            mass += p.weight;
            for (int a = 0; a < 3; a++) middle[a] += p.weight * (p.middle[a] + PIVOT[p.joint][a]);
        }
        for (int a = 0; a < 3; a++) middle[a] /= Math.max(1, mass);
        return this;
    }

    /** Where the middle of {@code p} is from the middle of the piece, on a standing body, in pixels of the model. */
    public void rest(Part p, float[] out) {
        for (int a = 0; a < 3; a++) out[a] = p.middle[a] + PIVOT[p.joint][a] - middle[a];
    }

    private static int[] ints(JsonArray a) {
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsInt();
        return out;
    }
}
