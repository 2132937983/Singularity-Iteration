// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.464: a thing in the hand, built from groups of plain solids that move against each other. Made by {@code tools/advent/arsenal}
 * ({@code assets/mio_icif/handheld/<name>.json}). Units are sixteenths of a block; the grip is at the origin, the working end towards -z,
 * y is up. The same class serves the game and the laboratory.
 */
public final class Rig {
    /** A solid: two rings of corners, the faces between them and the two ends. Numbers of a face: four times x y z u v, then the normal. */
    private static final float D = 2;      // texels per unit

    public static final class Group {
        public final String name;
        public final int parent;
        final float px, py, pz;
        final Track[] tracks;
        /** Faces lit by the world. */
        public final float[][] quads;
        /** Faces that give light themselves, with what switches them. */
        public final Lamp[] lamps;
        /** Shown only while the channel lies in the range. */
        final int showBy;
        final float showLo, showHi;
        /** How often the group is drawn: the links of a chain. */
        public final Belt belt;
        /** The heat of the work shows on it. */
        public final boolean hot;
        /** It has the colour that the thing was dyed with. */
        public final boolean dyed;
        /** A line between two points of the thing: its solids are one unit long, from 0 to -z. Null: no line. */
        final String from, to;

        Group(Rig rig, JsonObject o, float w, float h) {
            name = o.get("name").getAsString();
            parent = o.has("in") ? rig.index(o.get("in").getAsString()) : -1;
            JsonArray p = o.getAsJsonArray("at");
            px = p == null ? 0 : p.get(0).getAsFloat(); py = p == null ? 0 : p.get(1).getAsFloat(); pz = p == null ? 0 : p.get(2).getAsFloat();
            tracks = tracks(o.getAsJsonArray("move"));
            List<float[]> all = new ArrayList<>();
            for (JsonElement s : o.getAsJsonArray("solids")) loft(s.getAsJsonArray(), 0, w, h, all);
            quads = all.toArray(float[][]::new);
            List<Lamp> lit = new ArrayList<>();
            if (o.has("lamps")) for (JsonElement l : o.getAsJsonArray("lamps")) lit.add(new Lamp(l.getAsJsonObject(), w, h));
            lamps = lit.toArray(Lamp[]::new);
            JsonObject show = o.getAsJsonObject("show");
            showBy = show == null ? -1 : Channel.of(show.get("by").getAsString()).ordinal();
            showLo = show == null ? 0 : show.get("lo").getAsFloat();
            showHi = show == null ? 0 : show.get("hi").getAsFloat();
            belt = o.has("belt") ? new Belt(o.getAsJsonObject("belt")) : null;
            hot = o.has("hot");
            dyed = o.has("dyed");
            from = o.has("from") ? o.get("from").getAsString() : null;
            to = o.has("to") ? o.get("to").getAsString() : null;
        }

        public boolean shown(float[] ch) { return showBy < 0 || ch[showBy] >= showLo && ch[showBy] <= showHi; }
    }

    /** Light that a channel switches: from one colour to another. */
    public static final class Lamp {
        public final float[][] quads;
        final int by, ease;
        final float lo, hi;
        final int off, on;

        Lamp(JsonObject o, float w, float h) {
            List<float[]> all = new ArrayList<>();
            for (JsonElement s : o.getAsJsonArray("solids")) loft(s.getAsJsonArray(), 0, w, h, all);
            quads = all.toArray(float[][]::new);
            by = o.has("by") ? Channel.of(o.get("by").getAsString()).ordinal() : -1;
            lo = o.has("lo") ? o.get("lo").getAsFloat() : 0;
            hi = o.has("hi") ? o.get("hi").getAsFloat() : 1;
            ease = "pulse".equals(o.has("e") ? o.get("e").getAsString() : "") ? 2 : 0;
            on = Integer.parseInt(o.get("on").getAsString(), 16);
            off = o.has("off") ? Integer.parseInt(o.get("off").getAsString(), 16) : on;
        }

        /** 0 dark, 1 lit. */
        public float level(float[] ch) {
            if (by < 0) return 1;
            if (ease == 2) return 0.5F + 0.5F * (float) Math.sin(ch[by] * 2 * Math.PI * hi);
            return Math.max(0, Math.min(1, (ch[by] - lo) / (hi - lo)));
        }

        /** Opaque, as 0xAARRGGBB. */
        public int color(float level) {
            int c = 0xFF;
            for (int s = 16; s >= 0; s -= 8) c = c << 8 | Math.round((off >> s & 255) + ((on >> s & 255) - (off >> s & 255)) * level);
            return c;
        }
    }

    /** A closed way in the plane x = 0 on which a group runs round and round. */
    public static final class Belt {
        public final int count;
        private final float[] y, z, far;
        private final float k, length;
        private final int by;

        Belt(JsonObject o) {
            count = o.get("n").getAsInt();
            k = o.get("k").getAsFloat();
            by = Channel.of(o.get("by").getAsString()).ordinal();
            JsonArray p = o.getAsJsonArray("way");
            int n = p.size() / 2;
            y = new float[n + 1]; z = new float[n + 1]; far = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                y[i] = p.get(i % n * 2).getAsFloat();
                z[i] = p.get(i % n * 2 + 1).getAsFloat();
                if (i > 0) far[i] = far[i - 1] + (float) Math.hypot(y[i] - y[i - 1], z[i] - z[i - 1]);
            }
            length = far[n];
        }

        /** The place of link {@code i}: its -z runs ahead, its y points away from the middle. */
        void place(Matrix4f m, float[] ch, int i) {
            float at = (float) ((i / (double) count + ch[by] * k) % 1) * length;
            if (at < 0) at += length;
            int s = 1;
            while (s < far.length - 1 && far[s] < at) s++;
            float t = (at - far[s - 1]) / Math.max(1e-4F, far[s] - far[s - 1]);
            m.translate(0, y[s - 1] + (y[s] - y[s - 1]) * t, z[s - 1] + (z[s] - z[s - 1]) * t)
                .rotateX((float) Math.atan2(y[s] - y[s - 1], -(z[s] - z[s - 1])));
        }
    }

    /** What drives it: how long the motor takes to run up and down, its turns in a second, and the pace of its switch, its stroke. */
    public record Motor(float up, float down, float turns, float open, float snap, float mass, float blow) {}

    /** A point of it: the other hand, the muzzle, where the magazine goes in. */
    public record Socket(int group, float x, float y, float z) {}

    public final String name;
    public final Group[] groups;
    public final Map<String, Socket> sockets = new HashMap<>();
    public final Motor motor;
    public final Hold hold;
    private final Map<String, Integer> index = new HashMap<>();
    /** Where it begins and ends, at rest. */
    public final float[] lo = {99, 99, 99}, hi = {-99, -99, -99};

    public Rig(String name, JsonObject o) {
        this.name = name;
        JsonArray size = o.getAsJsonArray("size");
        float w = size.get(0).getAsFloat(), h = size.get(1).getAsFloat();
        JsonArray g = o.getAsJsonArray("groups");
        groups = new Group[g.size()];
        for (int i = 0; i < groups.length; i++) {
            groups[i] = new Group(this, g.get(i).getAsJsonObject(), w, h);
            index.put(groups[i].name, i);
        }
        if (o.has("sockets")) for (var e : o.getAsJsonObject("sockets").entrySet()) {
            JsonArray a = e.getValue().getAsJsonArray();
            sockets.put(e.getKey(), new Socket(index(a.get(0).getAsString()), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat()));
        }
        JsonObject m = o.has("motor") ? o.getAsJsonObject("motor") : new JsonObject();
        motor = new Motor(num(m, "up", 0.25F), num(m, "down", 0.5F), num(m, "turns", 6), num(m, "open", 0.35F), num(m, "snap", 0.3F), num(m, "mass", 1), num(m, "blow", 0.3F));
        hold = new Hold(o.getAsJsonObject("hold"));
        float[] rest = Motion.rest();
        Matrix4f[] at = pose(rest, null);
        Vector3f v = new Vector3f();
        for (int i = 0; i < groups.length; i++) if (groups[i].shown(rest)) for (float[] q : groups[i].quads) for (int c = 0; c < 4; c++) {
            at[i].transformPosition(v.set(q[c * 5], q[c * 5 + 1], q[c * 5 + 2]));
            for (int a = 0; a < 3; a++) { lo[a] = Math.min(lo[a], v.get(a)); hi[a] = Math.max(hi[a], v.get(a)); }
        }
    }

    static float num(JsonObject o, String key, float or) { return o.has(key) ? o.get(key).getAsFloat() : or; }

    static Track[] tracks(JsonArray a) {
        Track[] out = new Track[a == null ? 0 : a.size()];
        for (int i = 0; i < out.length; i++) out[i] = new Track(a.get(i).getAsJsonObject());
        return out;
    }

    private int index(String group) {
        Integer i = index.get(group);
        if (i == null) throw new IllegalArgumentException(name + " has no group " + group);
        return i;
    }

    /** Where each group stands. {@code out} is used again when it is given. */
    public Matrix4f[] pose(float[] ch, Matrix4f[] out) {
        if (out == null || out.length != groups.length) {
            out = new Matrix4f[groups.length];
            for (int i = 0; i < out.length; i++) out[i] = new Matrix4f();
        }
        for (int i = 0; i < groups.length; i++) {
            Group g = groups[i];
            Matrix4f m = g.parent < 0 ? out[i].identity() : out[i].set(out[g.parent]);
            if (g.from != null) { line(m, socket(g.from, out), socket(g.to, out)); continue; }
            m.translate(g.px, g.py, g.pz);
            for (Track t : g.tracks) t.apply(m, ch);
            if (g.belt == null) m.translate(-g.px, -g.py, -g.pz);
        }
        return out;
    }

    private static void line(Matrix4f m, Vector3f a, Vector3f b) {
        Vector3f z = new Vector3f(a).sub(b);
        float l = Math.max(1e-3F, z.length());
        z.div(l);
        Vector3f x = new Vector3f(1, 0, 0);
        x.fma(-x.dot(z), z);
        if (x.lengthSquared() < 1e-4F) x.set(0, 1, 0).fma(-z.y, z);
        x.normalize();
        Vector3f y = new Vector3f(z).cross(x);
        m.set(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x * l, z.y * l, z.z * l, 0, a.x, a.y, a.z, 1);
    }

    /** Link {@code i} of the chain of {@code group}, which stands at {@code at}. */
    public Matrix4f link(Matrix4f at, Group group, float[] ch, int i, Matrix4f to) {
        to.set(at);
        group.belt.place(to, ch, i);
        return to;
    }

    /** A named point, in the space of the thing. Null: it has none. */
    public Vector3f socket(String name, Matrix4f[] at) { return socket(name, at, false); }

    Vector3f socket(String name, Matrix4f[] at, boolean mirrored) {
        Socket s = sockets.get(name);
        return s == null ? null : at[s.group].transformPosition(new Vector3f(mirrored ? -s.x : s.x, s.y, s.z));
    }

    // ---------------------------------------------------------------------------------------------- solids
    /**
     * Numbers of a solid: corners n of a ring, hidden faces (bit i: side i, bit n: the first end, bit n + 1: the other), the two rings
     * (hundredths), then where the sides lie in the picture (u, v, the height, n widths) and the two ends (u, v each).
     */
    private static void loft(JsonArray s, int at, float w, float h, List<float[]> out) {
        int n = s.get(at++).getAsInt(), hide = s.get(at++).getAsInt();
        Vector3f[] a = new Vector3f[n], b = new Vector3f[n];
        for (int r = 0; r < 2; r++) for (int i = 0; i < n; i++)
            (r == 0 ? a : b)[i] = new Vector3f(s.get(at++).getAsInt() / 100F, s.get(at++).getAsInt() / 100F, s.get(at++).getAsInt() / 100F);
        float u = s.get(at++).getAsInt(), v = s.get(at++).getAsInt(), tall = s.get(at++).getAsInt();
        for (int i = 0; i < n; i++) {
            float wide = s.get(at++).getAsInt();
            if ((hide >> i & 1) == 0) {
                int j = (i + 1) % n;
                face(out, a[i], a[j], b[j], b[i], u / w, v / h, (u + wide) / w, v / h, (u + wide) / w, (v + tall) / h, u / w, (v + tall) / h);
            }
            u += wide;
        }
        for (int r = 0; r < 2; r++) {
            float cu = s.get(at++).getAsInt(), cv = s.get(at++).getAsInt();
            if ((hide >> n + r & 1) != 0) continue;
            Vector3f[] ring = r == 0 ? a : b;
            float[][] flat = flat(ring);
            if (flat == null) continue;                   // it ends in a point
            // a fan of quads, turned so that it looks outwards
            for (int i = 1; i + 1 < n; i += 2) {
                int p = i, q = i + 1, t = Math.min(n - 1, i + 2);
                int[] o = r == 0 ? new int[]{0, t, q, p} : new int[]{0, p, q, t};
                float[] c = new float[8];
                for (int k = 0; k < 4; k++) { c[k * 2] = (cu + flat[o[k]][0] * D) / w; c[k * 2 + 1] = (cv + flat[o[k]][1] * D) / h; }
                face(out, ring[o[0]], ring[o[1]], ring[o[2]], ring[o[3]], c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7]);
            }
        }
    }

    /** The corners of a ring in its own plane, from its upper left; null: it is a point or a line. */
    private static float[][] flat(Vector3f[] ring) {
        Vector3f ex = new Vector3f(ring[1]).sub(ring[0]), other = new Vector3f(ring[2]).sub(ring[1]);
        if (ex.length() < 0.02F || other.length() < 0.02F) return null;
        ex.normalize();
        Vector3f ey = new Vector3f(other).fma(-other.dot(ex), ex).normalize();
        float[][] out = new float[ring.length][2];
        float minX = 99, minY = 99;
        for (int i = 0; i < ring.length; i++) {
            Vector3f d = new Vector3f(ring[i]).sub(ring[0]);
            minX = Math.min(minX, out[i][0] = d.dot(ex));
            minY = Math.min(minY, out[i][1] = d.dot(ey));
        }
        for (float[] p : out) { p[0] -= minX; p[1] -= minY; }
        return out;
    }

    private static void face(List<float[]> out, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float... uv) {
        Vector3f n = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
        if (n.length() < 1e-5F) return;
        n.normalize();
        float[] q = new float[23];
        Vector3f[] p = {a, b, c, d};
        for (int i = 0; i < 4; i++) {
            q[i * 5] = p[i].x; q[i * 5 + 1] = p[i].y; q[i * 5 + 2] = p[i].z; q[i * 5 + 3] = uv[i * 2]; q[i * 5 + 4] = uv[i * 2 + 1];
        }
        q[20] = n.x; q[21] = n.y; q[22] = n.z;
        out.add(q);
    }
}
