// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import org.joml.Vector3f;

/** 0.1.11.463: the faces of the parts: who owns which, cut in halves for what closes round a limb, and grown texel by texel. */
final class PartMesh {
    private PartMesh() {}

    /** A weak key: the lists go with the geometry they were made from. */
    private static final Map<float[][], float[][][]> SPLIT = ClientState.perReload(new WeakHashMap<>()), HALVES = ClientState.perReload(new WeakHashMap<>());
    static final float[][] NONE = new float[0][];

    /** The faces of a mesh, by part; last those that no part owns (a unit from another pack, a core in its socket). */
    static float[][][] split(float[][] quads, Assembly a) {
        return SPLIT.computeIfAbsent(quads, q -> {
            List<List<float[]>> out = new ArrayList<>();
            for (int i = 0; i <= a.parts.size(); i++) out.add(new ArrayList<>());
            for (float[] face : q) {
                int owner = BakedArmorModel.part(face);
                out.get(owner >= 0 && owner < a.parts.size() ? owner : a.parts.size()).add(face);
            }
            return out.stream().map(l -> l.toArray(NONE)).toArray(float[][][]::new);
        });
    }

    /** What no part owns goes with the heaviest part of the joint; null: the mesh has none. */
    static Assembly.Part heaviest(Assembly a, String mesh) {
        Assembly.Part best = null;
        for (Assembly.Part p : a.parts) if (p.mesh.equals(mesh) && p.kind != Assembly.Kind.LINING && (best == null || p.weight > best.weight)) best = p;
        return best;
    }

    /** What lies before {@code z} (the chest side) and what lies behind it. */
    static float[][][] halves(float[][] quads, float z) {
        return HALVES.computeIfAbsent(quads, q -> {
            List<float[]> front = new ArrayList<>(), back = new ArrayList<>();
            for (float[] f : q) {
                float lo = Math.min(Math.min(f[2], f[7]), Math.min(f[12], f[17])), hi = Math.max(Math.max(f[2], f[7]), Math.max(f[12], f[17]));
                if (hi <= z + 0.01F) front.add(f);
                else if (lo >= z - 0.01F) back.add(f);
                else {
                    front.add(cut(f, z, true));
                    back.add(cut(f, z, false));
                }
            }
            return new float[][][]{front.toArray(NONE), back.toArray(NONE)};
        });
    }

    /** The side of a face that lies before (or behind) the plane: its corners beyond it slide back along their edge. */
    private static float[] cut(float[] f, float z, boolean front) {
        float[] out = BakedArmorModel.copyFace(f);
        for (int i = 0; i < 4; i++) {
            float at = f[i * 5 + 2];
            if (front ? at <= z : at >= z) continue;
            for (int step : new int[]{1, 3}) {      // the neighbour along the edge that crosses the plane
                int j = (i + step) & 3;
                float other = f[j * 5 + 2];
                if (Math.abs(other - at) < 1e-4F || (front ? other > z : other < z)) continue;
                float k = (z - at) / (other - at);
                for (int c = 0; c < 5; c++) out[i * 5 + c] = f[i * 5 + c] + (f[j * 5 + c] - f[i * 5 + c]) * k;
                break;
            }
        }
        return out;
    }

    static void face(PoseStack.Pose at, VertexConsumer vc, float[] q, int light, int overlay, int color) {
        for (int i = 0; i < 20; i += 5) vc.addVertex(at, q[i] / 16F, q[i + 1] / 16F, q[i + 2] / 16F).setColor(color).setUv(q[i + 3], q[i + 4]).setOverlay(overlay).setLight(light).setNormal(at, q[20], q[21], q[22]);
    }

    private static float noise(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        h = (h ^ h >>> 13) * 0x5BD1E995;
        return ((h ^ h >>> 15) & 0xFFFF) / 65536F;
    }

    private static final float ROUGH = 1.6F;

    /**
     * The part of a face that the growth has reached: whole texels nearer to {@code source} than {@code front}. {@code edge}: null, or
     * where the texels at the front go (colour, no texture) with the strength of each.
     */
    static void grown(PoseStack.Pose at, VertexConsumer vc, float[] q, Vector3f source, float front, int light, int overlay, int color, VertexConsumer edge, float[] tone) {
        float near = Float.MAX_VALUE, far = 0;
        for (int i = 0; i < 20; i += 5) {
            float d = source.distance(q[i], q[i + 1], q[i + 2]);
            near = Math.min(near, d);
            far = Math.max(far, d);
        }
        float ax = q[5] - q[0], ay = q[6] - q[1], az = q[7] - q[2], bx = q[15] - q[0], by = q[16] - q[1], bz = q[17] - q[2];
        float la = (float) Math.sqrt(ax * ax + ay * ay + az * az), lb = (float) Math.sqrt(bx * bx + by * by + bz * bz);
        if (near - Math.max(la, lb) * 0.5F > front) return;
        if (far + ROUGH < front - 2.2F) {
            if (vc != null) face(at, vc, q, light, overlay, color);
            return;
        }
        int na = Math.max(1, Math.round(la)), nb = Math.max(1, Math.round(lb)), key = Float.floatToIntBits(q[0] * 31 + q[1] * 17 + q[2]);
        for (int j = 0; j < nb; j++) {
            int from = -1;
            for (int i = 0; i <= na; i++) {
                float left = -1;
                if (i < na) {
                    float u = (i + 0.5F) / na, v = (j + 0.5F) / nb;
                    left = front - source.distance(q[0] + ax * u + bx * v, q[1] + ay * u + by * v, q[2] + az * u + bz * v) - noise(key, i, j) * ROUGH;
                    if (edge != null && left >= 0 && left < 2.2F) {
                        float k = 1 - left / 2.2F;
                        cell(at, null, edge, q, i, i + 1, j, na, nb, light, overlay, color, tone, k * k);
                    }
                }
                if (left >= 0) {
                    if (from < 0) from = i;
                } else if (from >= 0) {
                    if (vc != null) cell(at, vc, null, q, from, i, j, na, nb, light, overlay, color, tone, 0);
                    from = -1;
                }
            }
        }
    }

    /** Texels {@code i0..i1} of row {@code j}. */
    private static void cell(PoseStack.Pose at, VertexConsumer vc, VertexConsumer glow, float[] q, int i0, int i1, int j, int na, int nb, int light, int overlay, int color, float[] tone, float k) {
        for (int c = 0; c < 4; c++) {
            float u = (c == 0 || c == 3 ? i0 : i1) / (float) na, v = (c < 2 ? j : j + 1) / (float) nb;
            float x = at(q, 0, u, v), y = at(q, 1, u, v), z = at(q, 2, u, v);
            if (glow != null) glow.addVertex(at, (x + q[20] * 0.06F) / 16F, (y + q[21] * 0.06F) / 16F, (z + q[22] * 0.06F) / 16F).setColor(tone[0], tone[1], tone[2], 0.85F * k);
            else vc.addVertex(at, x / 16F, y / 16F, z / 16F).setColor(color).setUv(at(q, 3, u, v), at(q, 4, u, v)).setOverlay(overlay).setLight(light).setNormal(at, q[20], q[21], q[22]);
        }
    }

    private static float at(float[] q, int c, float u, float v) { return q[c] + (q[5 + c] - q[c]) * u + (q[15 + c] - q[c]) * v; }

    /** Takes down what a model draws, as faces of the baked kind (pixels round the joint). */
    static final class Recorder implements VertexConsumer {
        final List<float[]> faces = new ArrayList<>();
        private float[] now = new float[23];
        private int n = -1;

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (++n == 4) {
                faces.add(now);
                now = new float[23];
                n = 0;
            }
            now[n * 5] = x * 16;
            now[n * 5 + 1] = y * 16;
            now[n * 5 + 2] = z * 16;
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) {
            now[n * 5 + 3] = u;
            now[n * 5 + 4] = v;
            return this;
        }

        @Override public VertexConsumer setNormal(float x, float y, float z) {
            now[20] = x;
            now[21] = y;
            now[22] = z;
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }

        float[][] take() {
            if (n == 3) faces.add(now);
            n = -1;
            now = new float[23];
            float[][] out = faces.toArray(NONE);
            faces.clear();
            return out;
        }
    }
}
