// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

        /** A whole mesh part of a suit that nobody took apart. {@code axis} null: it closes round the limb in two halves. */
        private Part(int index, String mesh, String id, String pack, Kind kind, int weight, float[] axis, int count) {
            this.index = index;
            this.id = id;
            this.mesh = mesh;
            this.pack = pack;
            this.kind = kind;
            this.weight = weight;
            joint = JOINTS.indexOf(mesh);
            layer = 1;
            ring = axis == null;
            this.axis = axis == null ? new float[3] : axis;
            faces = new int[]{0, count - 1};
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
     * and a back half, a helmet comes down from above. {@code meshes}: one mesh per joint, by the names of {@link #JOINTS}.
     */
    public static Assembly plain(Map<String, float[][]> meshes) {
        List<Part> parts = new ArrayList<>();
        for (String joint : JOINTS) {
            float[][] quads = meshes.get(joint);
            if (quads == null || quads.length == 0) continue;
            String side = joint.startsWith("left") ? "_l" : joint.startsWith("right") ? "_r" : "";
            String id = (side.isEmpty() ? joint : joint.substring(joint.indexOf('_') + 1)) + side;
            parts.add(new Part(parts.size(), joint, id, side.isEmpty() ? "core" : id, Kind.FRAME, joint.equals("body") ? 3 : 2, joint.equals("head") ? new float[]{0, -1, 0} : null, quads.length));
        }
        for (Part p : parts) p.measure(meshes.get(p.mesh));
        return new Assembly(parts).centre();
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
