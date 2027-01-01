// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype (FORGE): one piece of equipment as solid components. Each component is a closed body with an outside, an inside and a
 * rim; it hangs on a bone of the wearer or on another component, and turns or slides by its drives. The file is written by
 * {@code tools/kinesis/build.py}; the game, the offline studio and the web page read the same bytes with this class.
 *
 * <p>Space: pixels (1/16 block), y up, z ahead, x to the left of the wearer.
 */
public final class ArmsModel {
    /** Floats of a face: four corners (x y z u v, u and v as parts of the texture) and its normal. */
    public static final int FACE = 23;
    /** It gives its own light; it cannot be seen while everything is shut; it is the inside of a plate. */
    public static final int GLOW = 1, HIDDEN = 2, INNER = 4, DYED = 8;
    private static final int MAGIC = 0x53494B32;

    /** One number moves one component: a turn about its pivot (radians), a way along an axis (pixels) or a size. */
    public record Drive(int channel, int how, float ax, float ay, float az, float amount, float from, float to, int ease) {
        public static final int TURN = 0, MOVE = 1, GROW = 2;

        public float at(float[] ch) { return amount * Ease.of(ease, from == to ? ch[channel] : (ch[channel] - from) / (to - from), from != to); }
    }

    public static final class Part {
        public final int index;
        public final String name, bone;
        /** The component it hangs on, -1: the bone itself. */
        public final int parent;
        /** 1: it flies by itself; 2: it unfolds when it has landed; 3: it locks. */
        public final int level;
        public final String kind;
        public final Vector3f pivot;
        public final Drive[] drives;
        /** {@link #FACE} floats each. */
        public final float[][] faces;
        public final byte[] flags;
        /** Which block of the component a face belongs to. */
        public final int[] block;
        /** The middle of its box and half its size, pixels. */
        public final Vector3f middle = new Vector3f(), half = new Vector3f();

        Part(int index, String name, String bone, int parent, int level, String kind, Vector3f pivot, Drive[] drives, float[][] faces, byte[] flags, int[] block) {
            this.index = index;
            this.name = name;
            this.bone = bone;
            this.parent = parent;
            this.level = level;
            this.kind = kind;
            this.pivot = pivot;
            this.drives = drives;
            this.faces = faces;
            this.flags = flags;
            this.block = block;
            Vector3f lo = new Vector3f(1e9F), hi = new Vector3f(-1e9F);
            for (float[] f : faces) for (int i = 0; i < 20; i += 5) {
                lo.min(new Vector3f(f[i], f[i + 1], f[i + 2]));
                hi.max(new Vector3f(f[i], f[i + 1], f[i + 2]));
            }
            if (faces.length > 0) {
                lo.add(hi, middle).mul(0.5F);
                hi.sub(lo, half).mul(0.5F);
            } else {
                middle.set(pivot);
            }
        }
    }

    /** A place on a component with an attitude: z ahead, y up. */
    public record Socket(String name, int part, Vector3f at, Quaternionf turn) { }

    public final String name;
    public final int width, height;
    public final List<Part> parts = new ArrayList<>();
    public final Map<String, Socket> sockets = new LinkedHashMap<>();
    public final Map<String, float[]> data = new LinkedHashMap<>();

    private ArmsModel(String name, int width, int height) {
        this.name = name;
        this.width = width;
        this.height = height;
    }

    public static ArmsModel read(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        if (in.readInt() != MAGIC) throw new IOException("not an armament");
        ArmsModel m = new ArmsModel(in.readUTF(), in.readUnsignedShort(), in.readUnsignedShort());
        int n = in.readUnsignedShort();
        for (int i = 0; i < n; i++) {
            String name = in.readUTF(), bone = in.readUTF(), kind = in.readUTF();
            int parent = in.readShort(), level = in.readUnsignedByte();
            Vector3f pivot = new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
            Drive[] drives = new Drive[in.readUnsignedByte()];
            for (int k = 0; k < drives.length; k++) drives[k] = new Drive(in.readUnsignedByte(), in.readUnsignedByte(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readUnsignedByte());
            int q = in.readUnsignedShort();
            float[][] faces = new float[q][FACE];
            byte[] flags = new byte[q];
            int[] block = new int[q];
            for (int k = 0; k < q; k++) {
                float[] f = faces[k];
                flags[k] = in.readByte();
                block[k] = in.readUnsignedByte();
                for (int c = 0; c < 3; c++) f[20 + c] = in.readByte() / 127F;
                float l = (float) Math.sqrt(f[20] * f[20] + f[21] * f[21] + f[22] * f[22]);
                for (int c = 0; c < 3; c++) f[20 + c] /= l;
                for (int c = 0; c < 4; c++) {
                    for (int d = 0; d < 3; d++) f[c * 5 + d] = in.readShort() / 256F;
                    f[c * 5 + 3] = in.readShort() / 16F / m.width;
                    f[c * 5 + 4] = in.readShort() / 16F / m.height;
                }
            }
            m.parts.add(new Part(i, name, bone, parent, level, kind, pivot, drives, faces, flags, block));
        }
        n = in.readUnsignedShort();
        for (int i = 0; i < n; i++) {
            String name = in.readUTF();
            m.sockets.put(name, new Socket(name, in.readUnsignedShort(), new Vector3f(in.readFloat(), in.readFloat(), in.readFloat()), new Quaternionf(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat())));
        }
        n = in.readUnsignedShort();
        for (int i = 0; i < n; i++) {
            String key = in.readUTF();
            float[] v = new float[in.readUnsignedShort()];
            for (int k = 0; k < v.length; k++) v[k] = in.readFloat();
            m.data.put(key, v);
        }
        return m;
    }

    public Part part(String name) {
        for (Part p : parts) if (p.name.equals(name)) return p;
        return null;
    }

    /** A component that builds itself: its blocks come one after the other, each out of the side that is nearest to the middle. 1: all there. */
    public static float[][] grown(Part p, float g) {
        if (g >= 1) return p.faces;
        int n = 0;
        for (int b : p.block) n = Math.max(n, b + 1);
        float[][] box = new float[n][];
        for (int i = 0; i < p.faces.length; i++) {
            float[] f = p.faces[i], b = box[p.block[i]];
            if (b == null) b = box[p.block[i]] = new float[]{1e9F, 1e9F, 1e9F, -1e9F, -1e9F, -1e9F};
            for (int c = 0; c < 20; c += 5) for (int d = 0; d < 3; d++) { b[d] = Math.min(b[d], f[c + d]); b[3 + d] = Math.max(b[3 + d], f[c + d]); }
        }
        float[] mid = {p.middle.x, p.middle.y, p.middle.z};
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < p.faces.length; i++) {
            int k = p.block[i];
            float s = Math.max(0, Math.min(1, (g * (n + 1.5F) - k) / 1.5F));
            if (s <= 0) continue;
            float[] f = p.faces[i].clone(), b = box[k];
            int axis = b[3] - b[0] > b[4] - b[1] ? b[3] - b[0] > b[5] - b[2] ? 0 : 2 : b[4] - b[1] > b[5] - b[2] ? 1 : 2;
            float from = Math.max(b[axis], Math.min(b[3 + axis], mid[axis]));
            if (s < 1) for (int c = axis; c < 20; c += 5) f[c] = from + (f[c] - from) * s;
            out.add(f);
        }
        return out.toArray(new float[0][]);
    }

    public int faces() {
        int n = 0;
        for (Part p : parts) n += p.faces.length;
        return n;
    }

    /** What the drives of {@code p} do to it: into the space of what it hangs on. */
    public static Matrix4f local(Part p, float[] ch, Matrix4f out) {
        out.identity();
        for (Drive d : p.drives) {
            float a = d.at(ch);
            if (a == 0) continue;
            switch (d.how) {
                case Drive.MOVE -> out.translate(d.ax * a, d.ay * a, d.az * a);
                case Drive.TURN -> out.translate(p.pivot).rotate(a, d.ax, d.ay, d.az).translate(-p.pivot.x, -p.pivot.y, -p.pivot.z);
                default -> out.translate(p.pivot).scale(1 + a * d.ax, 1 + a * d.ay, 1 + a * d.az).translate(-p.pivot.x, -p.pivot.y, -p.pivot.z);
            }
        }
        return out;
    }

    /** All components, from their own space into the space of the thing (or, for what hangs on a bone, of that bone at rest). Parents come before what hangs on them. */
    public void pose(float[] ch, Matrix4f[] out) {
        Matrix4f m = new Matrix4f();
        for (Part p : parts) {
            if (out[p.index] == null) out[p.index] = new Matrix4f();
            local(p, ch, m);
            if (p.parent < 0) out[p.index].set(m); else out[p.parent].mul(m, out[p.index]);
        }
    }

    /** Where a socket is, as a matrix in the space of {@code at}. */
    public Matrix4f socket(String name, Matrix4f[] at, Matrix4f out) {
        Socket s = sockets.get(name);
        if (s == null) return null;
        return out.set(at[s.part]).translate(s.at).rotate(s.turn);
    }
}
