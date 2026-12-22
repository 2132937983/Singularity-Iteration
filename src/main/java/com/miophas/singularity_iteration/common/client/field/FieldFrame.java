// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import java.util.EnumMap;

/**
 * All that the coherent field shows in one frame. Effects write shapes in world coordinates; this class makes them relative to
 * the eye and turns them into triangles. No Minecraft class here: {@code tools/field_preview} runs it.
 *
 * <p>The three laws every caller keeps to: <b>phase is form</b> (patterns come from waves that meet, never from a drawn motif),
 * <b>frequency shift is colour</b> (+1 blue: compressed, faster, gathering; -1 red: stretched, slower, letting go; 0 cold white),
 * <b>coherence is contrast</b> (1 razor sharp, 0 blurred to nothing).
 */
public final class FieldFrame {
    /** Modes of {@link #shell}. */
    public static final float HOLD = 0, BREAK = 1, SLOW = 2, FRONT = 3;
    /** Kinds of {@link #ground}. */
    public static final float WAVE = 0, PAIR = 1, WAKE = 2, DIAL = 3, INWARD = 4, SCAN = 5, CELLS = 6;
    /** Kinds of a {@link Strand}. */
    public static final float FILAMENT = 0, MOTE = 1, THREAD = 2, RIBBON = 3;
    /** Kinds of {@link #warp}. */
    public static final float LENS = 0, BUBBLE = 1, BEND = 2, PINCH = 3;
    /** As many hits as a frame can show; the oldest callers win. */
    public static final int IMPACTS = 48;

    private final EnumMap<FieldMaterial, FieldMesh> meshes = new EnumMap<>(FieldMaterial.class);
    public final FieldPost post = new FieldPost();
    /** Direction (or point on the body) and age in seconds; strength, shift, spread, unused. */
    public final float[] impact = new float[IMPACTS * 4], impactGain = new float[IMPACTS * 4];
    private int impacts;
    /** Something happens to a suit, and it does not only wear its pattern. */
    private boolean stirred;

    public double eyeX, eyeY, eyeZ;
    /** Where the eye looks. */
    public float viewX, viewY, viewZ;
    /** Seconds, for waves that run on; wrapped. */
    public float time;
    /** 0 low, 1 medium, 2 high: how fine the shapes are. */
    public int detail = 2;
    /** Strength of everything, 0..1.5 (a setting), and of what flashes, 0..1. */
    public float strength = 1, flash = 1;

    private final float[] color = {1, 1, 1, 1}, p0 = new float[4], p1 = new float[4], p2 = new float[4];
    private final Strand strand = new Strand();

    public FieldFrame() {
        for (FieldMaterial m : FieldMaterial.values()) meshes.put(m, new FieldMesh());
    }

    public void begin(double x, double y, double z, float lookX, float lookY, float lookZ, float seconds) {
        for (FieldMesh m : meshes.values()) m.clear();
        quads.corner = 0;
        post.clear();
        impacts = 0;
        stirred = false;
        eyeX = x;
        eyeY = y;
        eyeZ = z;
        viewX = lookX;
        viewY = lookY;
        viewZ = lookZ;
        time = seconds;
    }

    public FieldMesh mesh(FieldMaterial m) { return meshes.get(m); }
    public int impacts() { return impacts; }

    public boolean has(FieldMaterial.Target target) {
        for (FieldMaterial m : FieldMaterial.values()) if (m.target == target && !meshes.get(m).isEmpty()) return true;
        return false;
    }

    /** Only suits at rest: nothing but {@link FieldMaterial#BODY}, and none of them hit, coming up or out of step. */
    public boolean isCalm() {
        if (stirred || !post.isEmpty()) return false;
        for (FieldMaterial m : FieldMaterial.values()) if (m != FieldMaterial.BODY && !meshes.get(m).isEmpty()) return false;
        return true;
    }

    public boolean isEmpty() { return !has(FieldMaterial.Target.LIGHT) && !has(FieldMaterial.Target.WARP) && post.isEmpty(); }

    public double distanceTo(double x, double y, double z) {
        double dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Colour (1, 1, 1 leaves the colour of the frequency) and strength of the shapes that follow. */
    public FieldFrame tint(float r, float g, float b, float a) {
        set(color, r, g, b, a * strength);
        return this;
    }

    public FieldFrame light(float a) { return tint(1, 1, 1, a); }

    /** One hit for a shell (a direction) or a body (a point). Returns the index of the first hit if more follow. */
    public int hit(float x, float y, float z, float age, float strength, float shift) {
        if (impacts >= IMPACTS) return IMPACTS - 1;
        int i = impacts++ * 4;
        impact[i] = x;
        impact[i + 1] = y;
        impact[i + 2] = z;
        impact[i + 3] = age;
        impactGain[i] = strength;
        impactGain[i + 1] = shift;
        impactGain[i + 2] = impactGain[i + 3] = 0;
        return i / 4;
    }

    // ------------------------------------------------------------------ volumes

    /**
     * A sphere of field.
     *
     * @param age    {@link #BREAK} and {@link #FRONT}: 0..1 of its life; else seconds
     * @param seed   where in the endless pattern it lies; {@link #FRONT}: 1 for a front made of the cells of the nano suit
     * @param inside 1 when its owner looks out of it: the middle of the view stays clear
     */
    public void shell(double x, double y, double z, float radius, float mode, float coherence, float shift, float seed, float age,
                      float inside, int firstHit, int hits) {
        if (color[3] <= 0.002F || radius <= 0.01F) return;
        set(p0, (float) (x - eyeX), (float) (y - eyeY), (float) (z - eyeZ), radius);
        set(p1, coherence, shift, seed, age);
        set(p2, mode, inside, firstHit, hits);
        cube(FieldMaterial.SHELL, radius * 1.01F);
    }

    /**
     * A cone of light from a point backwards, with the half angle in radians (90 degrees is a disc). Without a direction (a shot that
     * stands still) it lies flat.
     *
     * @param dark length at the tip that stays without light
     */
    public void cone(double x, double y, double z, float ax, float ay, float az, float length, float halfAngle, float coherence, float shift,
                     float phase, float dark) {
        if (color[3] <= 0.002F || length <= 0.05F) return;
        float axis = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        ax = axis < 1.0E-4F ? 0 : ax / axis;
        ay = axis < 1.0E-4F ? 1 : ay / axis;
        az = axis < 1.0E-4F ? 0 : az / axis;
        float half = Math.min(halfAngle, 1.5705F);
        set(p0, (float) (x - eyeX), (float) (y - eyeY), (float) (z - eyeZ), length);
        set(p1, ax, ay, az, half);
        set(p2, coherence, shift, phase, dark);
        float along = length * (float) Math.cos(half) + 0.05F, wide = length * (float) Math.sin(half) + 0.05F;
        // two axes across
        float[] u = across(ax, ay, az), v = {ay * u[2] - az * u[1], az * u[0] - ax * u[2], ax * u[1] - ay * u[0]};
        box(FieldMaterial.CONE, p0[0] + ax * (along - 0.05F) * 0.5F, p0[1] + ay * (along - 0.05F) * 0.5F, p0[2] + az * (along - 0.05F) * 0.5F,
            ax * (along + 0.05F) * 0.5F, ay * (along + 0.05F) * 0.5F, az * (along + 0.05F) * 0.5F, u[0] * wide, u[1] * wide, u[2] * wide, v[0] * wide, v[1] * wide, v[2] * wide);
    }

    /** The standing wave from a point down. @param wave its length: discs stand half of it apart */
    public void column(double x, double y, double z, float radius, float height, float wave, float phase, float coherence, float shearX,
                       float shearZ, float shift, boolean graviton) {
        if (color[3] <= 0.002F || height <= 0.02F) return;
        set(p0, (float) (x - eyeX), (float) (y - eyeY), (float) (z - eyeZ), radius);
        set(p1, height, wave, phase, coherence);
        set(p2, shearX, shearZ, shift, graviton ? 1 : 0);
        float wide = radius * 2.1F + Math.abs(shearX) + Math.abs(shearZ), h = height * 0.5F + 0.02F;
        box(FieldMaterial.COLUMN, p0[0], p0[1] - height * 0.5F, p0[2], wide, 0, 0, 0, h, 0, 0, 0, wide);
    }

    /** A wave on whatever the world shows within reach. @param dx the direction of a wake, or half the way between two sources */
    public void ground(float kind, double x, double y, double z, float reach, float phase, float coherence, float shift, float dx, float dy,
                       float dz, float free) {
        if (color[3] <= 0.002F || reach <= 0.05F) return;
        set(p0, (float) (x - eyeX), (float) (y - eyeY), (float) (z - eyeZ), reach);
        set(p1, kind, phase, coherence, shift);
        set(p2, dx, dy, dz, free);
        cube(FieldMaterial.GROUND, reach);
    }

    /** Bent light in a sphere. @param param {@link #BEND}: where the front is, 0..1; {@link #PINCH}: how strong, may be negative */
    public void warp(float kind, double x, double y, double z, float radius, float ax, float ay, float az, float param, float dispersion,
                     float swallowed) {
        if (color[3] <= 0.002F || radius <= 0.05F) return;
        set(p0, (float) (x - eyeX), (float) (y - eyeY), (float) (z - eyeZ), radius);
        set(p1, ax, ay, az, param);
        set(p2, kind, dispersion, swallowed, 0);
        cube(FieldMaterial.WARP, radius * 1.01F);
    }

    private void cube(FieldMaterial m, float half) { box(m, p0[0], p0[1], p0[2], half, 0, 0, 0, half, 0, 0, 0, half); }

    /** Corners by bits (x 1, y 2, z 4); seen from inside each face turns against the clock. */
    private static final int[] FACES = {0, 1, 3, 2, 5, 4, 6, 7, 4, 0, 2, 6, 1, 5, 7, 3, 4, 5, 1, 0, 2, 3, 7, 6};
    private final float[] corners = new float[24];

    /** A box from its middle and three half edges (right-handed), its faces turned to the inside. */
    private void box(FieldMaterial m, float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) {
        for (int i = 0; i < 8; i++) {
            float a = (i & 1) == 0 ? -1 : 1, b = (i & 2) == 0 ? -1 : 1, c = (i & 4) == 0 ? -1 : 1;
            corners[i * 3] = x + a * ax + b * bx + c * cx;
            corners[i * 3 + 1] = y + a * ay + b * by + c * cy;
            corners[i * 3 + 2] = z + a * az + b * bz + c * cz;
        }
        FieldMesh mesh = meshes.get(m);
        for (int f = 0; f < 24; f += 4) {
            corner(mesh, FACES[f]);
            corner(mesh, FACES[f + 1]);
            corner(mesh, FACES[f + 2]);
            corner(mesh, FACES[f]);
            corner(mesh, FACES[f + 2]);
            corner(mesh, FACES[f + 3]);
        }
    }

    private void corner(FieldMesh mesh, int i) { mesh.vertex(corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2], color, p0, p1, p2); }

    /** A unit vector across an axis. */
    static float[] across(float ax, float ay, float az) {
        float x, y, z;
        if (Math.abs(ay) < 0.9F) {   // axis x up
            x = -az;
            y = 0;
            z = ax;
        } else {
            x = 0;
            y = az;
            z = -ay;
        }
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1.0E-6F ? new float[]{1, 0, 0} : new float[]{x / l, y / l, z / l};
    }

    // ------------------------------------------------------------------ surfaces

    /** A direction or a way in the world as the standing body has it: +x its left, +z its back. @param cos of the yaw of the body */
    public static void onBody(float x, float y, float z, float cos, float sin, float[] out, int at) {
        out[at] = x * cos + z * sin;
        out[at + 1] = y;
        out[at + 2] = x * sin - z * cos;
    }

    /** What the next {@link #skin} vertices share. @param order 0 electric, 1 nano, 2 quantum */
    public record Skin(float order, float coherence, float boot, float drift, int firstHit, int hits, boolean bends) {}

    /** One vertex of the skin of a suit, four to a face. Place: on the standing body, in blocks from the soles. */
    public void skin(Skin s, float[] quad) {
        FieldMesh mesh = meshes.get(s.bends ? FieldMaterial.WARP_BODY : FieldMaterial.BODY);
        stirred |= s.boot < 1 || s.hits > 0 || s.order == 2 && s.coherence < 0.5F;
        set(p2, s.boot, s.drift, s.firstHit, s.hits);
        for (int i = 0; i < 6; i++) {
            int k = (i == 3 ? 0 : i > 3 ? i - 2 : i) * 9;
            set(p0, quad[k + 3], quad[k + 4], quad[k + 5], s.order);
            set(p1, quad[k + 6], quad[k + 7], quad[k + 8], s.coherence);
            mesh.vertex(quad[k], quad[k + 1], quad[k + 2], color, p0, p1, p2);
        }
    }

    // ------------------------------------------------------------------ lines

    /** Starts a line of light; add its points in order, then {@link Strand#end}. */
    public Strand strand(float kind, float softness, float coherence, float phase, float absorbs) {
        return strand.begin(FieldMaterial.LINE, kind, softness, coherence, phase, absorbs);
    }

    /** Starts a line of bent light. */
    public Strand scar() { return strand.begin(FieldMaterial.WARP_LINE, 0, 0.1F, 1, 0, 0); }

    /** One straight piece. */
    public void segment(float kind, double x0, double y0, double z0, double x1, double y1, double z1, float half0, float half1, float a0, float a1, float phase) {
        Strand s = strand(kind, 0.25F, 1, phase, 0);
        s.point(x0, y0, z0, half0, a0);
        s.point(x1, y1, z1, half1, a1);
        s.end();
    }

    /** Half the width of a {@link Ribbon} in orders of the wave. */
    public static final float RIBBON_ORDERS = 3.6F;

    /** Starts the sheet of a wake: the pattern of two slits, that hangs in the world. */
    public Ribbon ribbon(float coherence, float phase, float absorbs) {
        set(p1, 0, 0, RIBBON, 0.5F);
        set(p2, coherence, phase, absorbs, 0);
        ribbon.points = 0;
        ribbon.along = 0;
        return ribbon;
    }

    private final Ribbon ribbon = new Ribbon();

    /** A sheet with a direction across, one row of the world after the other. */
    public final class Ribbon {
        private final float[] last = new float[9], row = new float[9];
        private int points;
        private float along;

        /** @param ox half of the sheet, from the middle to the edge on the right */
        public void point(double x, double y, double z, float ox, float oy, float oz, float light, float r, float g, float b) {
            System.arraycopy(row, 0, last, 0, 9);
            float px = (float) (x - eyeX), py = (float) (y - eyeY), pz = (float) (z - eyeZ);
            float was = along;
            if (points > 0) along += (float) Math.sqrt((px - row[0]) * (px - row[0]) + (py - row[1]) * (py - row[1]) + (pz - row[2]) * (pz - row[2]));
            row[0] = px;
            row[1] = py;
            row[2] = pz;
            row[3] = ox;
            row[4] = oy;
            row[5] = oz;
            float[] c = spare;
            set(c, color[0] * r, color[1] * g, color[2] * b, color[3] * light);
            if (points++ > 0 && (light > 0 || lastColor[3] > 0)) {
                corner(last, -1, was, lastColor);
                corner(last, 1, was, lastColor);
                corner(row, 1, along, c);
                corner(last, -1, was, lastColor);
                corner(row, 1, along, c);
                corner(row, -1, along, c);
            }
            spare = lastColor;
            lastColor = c;
        }

        private float[] lastColor = new float[4], spare = new float[4];

        private void corner(float[] at, int side, float u, float[] c) {
            set(p0, 0, 0, 0, side * RIBBON_ORDERS);
            p1[1] = u;
            meshes.get(FieldMaterial.LINE).vertex(at[0] + at[3] * side, at[1] + at[4] * side, at[2] + at[5] * side, c, p0, p1, p2);
        }
    }

    /** A line through points; the vertex shader turns it to the eye. Colour: that of {@link #tint} times the light of the point. */
    public final class Strand {
        private float[] at = new float[64 * 8];   // x y z, half width, light, r g b
        private final float[] v = new float[FieldMesh.STRIDE * 4];   // left and right of the last point, left and right of this one
        private int points;
        private FieldMaterial material;

        private Strand begin(FieldMaterial m, float kind, float softness, float coherence, float phase, float absorbs) {
            material = m;
            points = 0;
            set(p1, 0, 0, kind, softness);
            set(p2, coherence, phase, absorbs, 0);
            return this;
        }

        public void point(double x, double y, double z, float halfWidth, float light) { point(x, y, z, halfWidth, light, 1, 1, 1); }

        public void point(double x, double y, double z, float halfWidth, float light, float r, float g, float b) {
            if (points * 8 == at.length) at = java.util.Arrays.copyOf(at, at.length * 2);
            int i = points++ * 8;
            at[i] = (float) (x - eyeX);
            at[i + 1] = (float) (y - eyeY);
            at[i + 2] = (float) (z - eyeZ);
            at[i + 3] = halfWidth;
            at[i + 4] = light;
            at[i + 5] = r;
            at[i + 6] = g;
            at[i + 7] = b;
        }

        public void end() {
            if (points < 2 || color[3] <= 0.002F) return;
            FieldMesh mesh = meshes.get(material);
            float along = 0;
            for (int n = 0; n < points; n++) {
                int i = n * 8, a = Math.max(0, n - 1) * 8, b = Math.min(points - 1, n + 1) * 8;
                float tx = at[b] - at[a], ty = at[b + 1] - at[a + 1], tz = at[b + 2] - at[a + 2];
                float l = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
                if (l < 1.0E-6F) l = 1;
                if (n > 0) {
                    float dx = at[i] - at[a], dy = at[i + 1] - at[a + 1], dz = at[i + 2] - at[a + 2];
                    along += (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                System.arraycopy(v, FieldMesh.STRIDE * 2, v, 0, FieldMesh.STRIDE * 2);
                for (int s = 0; s < 2; s++) {
                    int k = FieldMesh.STRIDE * (2 + s);
                    v[k] = at[i];
                    v[k + 1] = at[i + 1];
                    v[k + 2] = at[i + 2];
                    v[k + 3] = color[0] * at[i + 5];
                    v[k + 4] = color[1] * at[i + 6];
                    v[k + 5] = color[2] * at[i + 7];
                    v[k + 6] = color[3] * at[i + 4];
                    v[k + 7] = tx / l;
                    v[k + 8] = ty / l;
                    v[k + 9] = tz / l;
                    v[k + 10] = s == 0 ? -1 : 1;
                    v[k + 11] = at[i + 3];
                    v[k + 12] = along;
                    v[k + 13] = p1[2];
                    v[k + 14] = p1[3];
                    System.arraycopy(p2, 0, v, k + 15, 4);
                }
                if (n == 0) continue;
                if (at[i + 4] <= 0 && at[a + 4] <= 0) continue;   // no light at both ends
                mesh.copy(v, 0);
                mesh.copy(v, FieldMesh.STRIDE);
                mesh.copy(v, FieldMesh.STRIDE * 3);
                mesh.copy(v, 0);
                mesh.copy(v, FieldMesh.STRIDE * 3);
                mesh.copy(v, FieldMesh.STRIDE * 2);
            }
        }
    }

    // ------------------------------------------------------------------ plain faces

    /** Faces of light, corner after corner, four to a face, relative to the eye. The caller has its own strength in the alpha. */
    public final Quads quads = new Quads();

    public final class Quads {
        private final float[] at = new float[12], none = new float[4];
        private final float[][] tint = {new float[4], new float[4], new float[4], new float[4]};
        private int corner;

        public void place(float x, float y, float z) {
            at[corner * 3] = x;
            at[corner * 3 + 1] = y;
            at[corner * 3 + 2] = z;
        }

        /** The colour ends a corner. */
        public void color(float r, float g, float b, float a) {
            set(tint[corner], r, g, b, a);
            if (++corner < 4) return;
            corner = 0;
            if (tint[0][3] <= 0 && tint[1][3] <= 0 && tint[2][3] <= 0 && tint[3][3] <= 0) return;
            FieldMesh mesh = meshes.get(FieldMaterial.GLOW);
            for (int i = 0; i < 6; i++) {
                int k = i == 3 ? 0 : i > 3 ? i - 2 : i;
                mesh.vertex(at[k * 3], at[k * 3 + 1], at[k * 3 + 2], tint[k], none, none, none);
            }
        }
    }

    private static void set(float[] v, float a, float b, float c, float d) {
        v[0] = a;
        v[1] = b;
        v[2] = c;
        v[3] = d;
    }

    // ------------------------------------------------------------------ curves the effects share

    public static float sat(float x) { return x < 0 ? 0 : x > 1 ? 1 : x; }

    public static float smooth(float from, float to, float x) {
        float t = sat((x - from) / (to - from));
        return t * t * (3 - 2 * t);
    }

    public static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** Red -1 .. cold white 0 .. blue 1, as {@code shiftColor} in field.glsl. */
    public static float[] shiftColor(float s) {
        float t = Math.min(1, Math.abs(s));
        return s >= 0 ? new float[]{mix(0.80F, 0.20F, t), mix(0.91F, 0.42F, t), 1}
            : new float[]{mix(0.80F, 1, t), mix(0.91F, 0.33F, t), mix(1, 0.10F, t)};
    }
}
