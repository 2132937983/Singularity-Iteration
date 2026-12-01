// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.1.11.239 (SlashBlade collab R1): cutting a model with a plane, on plain numbers (no client class, so the GameTests check
 * it). A polygon is an array of vertices of {@link #STRIDE} floats, the position first; whatever follows (texture, normal,
 * colour) is interpolated along the cut edges. The plane is {@code n·p + d = 0} with a unit normal.
 */
public final class SplitClip {
    private SplitClip() {}

    /** x y z, u v, nx ny nz, r g b a. */
    public static final int STRIDE = 12;
    private static final float EPS = 1.0E-5F;

    /** Signed distance of vertex {@code i} of {@code poly} from the plane. */
    private static float side(float[] poly, int i, float nx, float ny, float nz, float d) {
        int o = i * STRIDE;
        return poly[o] * nx + poly[o + 1] * ny + poly[o + 2] * nz + d;
    }

    /**
     * The part of a convex polygon on the side the normal points to (empty when there is none). When the plane crosses the
     * polygon, the edge it cuts (x0 y0 z0 x1 y1 z1) is added to {@code cuts}.
     */
    public static float[] clip(float[] poly, float nx, float ny, float nz, float d, List<float[]> cuts) {
        int n = poly.length / STRIDE;
        float[] out = new float[(n + 1) * STRIDE];
        float[] cut = new float[6];
        int count = 0, crossings = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float a = side(poly, i, nx, ny, nz, d), b = side(poly, j, nx, ny, nz, d);
            boolean in = a >= -EPS, next = b >= -EPS;
            if (in) {
                System.arraycopy(poly, i * STRIDE, out, count++ * STRIDE, STRIDE);
            }
            if (in != next) {
                float k = a / (a - b);
                int o = count++ * STRIDE;
                for (int s = 0; s < STRIDE; s++) {
                    float from = poly[i * STRIDE + s];
                    out[o + s] = from + (poly[j * STRIDE + s] - from) * k;
                }
                if (crossings < 2) System.arraycopy(out, o, cut, crossings * 3, 3);
                crossings++;
            }
        }
        if (count < 3) return new float[0];
        if (crossings == 2 && cuts != null) cuts.add(cut);
        return Arrays.copyOf(out, count * STRIDE);
    }

    /**
     * The faces that close the cut: the cut edges that touch (a box's edges meet at its corners, two boxes' do not) are
     * grouped, and each group becomes the convex outline of its points (x y z each, at least three points).
     */
    public static List<float[]> caps(List<float[]> cuts, float nx, float ny, float nz) {
        Map<Long, Integer> ids = new HashMap<>();
        List<float[]> points = new ArrayList<>();
        List<Integer> parent = new ArrayList<>();
        for (float[] c : cuts) {
            int a = point(ids, points, parent, c[0], c[1], c[2]), b = point(ids, points, parent, c[3], c[4], c[5]);
            int ra = root(parent, a), rb = root(parent, b);
            if (ra != rb) parent.set(ra, rb);
        }
        Map<Integer, List<float[]>> groups = new HashMap<>();
        for (int i = 0; i < points.size(); i++) groups.computeIfAbsent(root(parent, i), k -> new ArrayList<>()).add(points.get(i));
        // two directions in the plane
        float ux, uy, uz;
        if (Math.abs(ny) < 0.9F) { ux = -nz; uy = 0; uz = nx; } else { ux = 0; uy = nz; uz = -ny; }
        float l = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= l; uy /= l; uz /= l;
        float vx = ny * uz - nz * uy, vy = nz * ux - nx * uz, vz = nx * uy - ny * ux;
        List<float[]> out = new ArrayList<>();
        for (List<float[]> g : groups.values()) {
            float[] cap = hull(g, ux, uy, uz, vx, vy, vz);
            if (cap != null) out.add(cap);
        }
        return out;
    }

    private static int point(Map<Long, Integer> ids, List<float[]> points, List<Integer> parent, float x, float y, float z) {
        long qx = Math.round(x * 512.0) & 0x1FFFFF, qy = Math.round(y * 512.0) & 0x1FFFFF, qz = Math.round(z * 512.0) & 0x1FFFFF;
        return ids.computeIfAbsent(qx << 42 | qy << 21 | qz, k -> {
            points.add(new float[]{x, y, z});
            parent.add(parent.size());
            return parent.size() - 1;
        });
    }

    private static int root(List<Integer> parent, int i) {
        while (parent.get(i) != i) {
            parent.set(i, parent.get(parent.get(i)));
            i = parent.get(i);
        }
        return i;
    }

    /**
     * Which polygons of the lower half have nothing under them (a hand cut off an outstretched arm). Polygons that share
     * corners are one piece; pieces whose bounding boxes come within {@code margin} of each other hold together. What holds
     * together with something near the ground (the lowest fifth), or is the biggest part, stays; the rest is loose.
     */
    public static boolean[] loose(List<float[]> polys, float margin) {
        Map<Long, Integer> ids = new HashMap<>();
        List<float[]> points = new ArrayList<>();
        List<Integer> parent = new ArrayList<>();
        int[] first = new int[polys.size()];
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        for (int p = 0; p < first.length; p++) {
            float[] poly = polys.get(p);
            first[p] = -1;
            for (int o = 0; o < poly.length; o += STRIDE) {
                int id = point(ids, points, parent, poly[o], poly[o + 1], poly[o + 2]);
                if (first[p] < 0) first[p] = id;
                else {
                    int a = root(parent, first[p]), b = root(parent, id);
                    if (a != b) parent.set(a, b);
                }
                low = Math.min(low, poly[o + 1]);
                high = Math.max(high, poly[o + 1]);
            }
        }
        Map<Integer, float[]> boxes = new HashMap<>();   // piece -> min x y z, max x y z
        for (int i = 0; i < points.size(); i++) {
            float[] q = points.get(i);
            float[] b = boxes.computeIfAbsent(root(parent, i), k -> new float[]{q[0], q[1], q[2], q[0], q[1], q[2]});
            for (int k = 0; k < 3; k++) {
                b[k] = Math.min(b[k], q[k]);
                b[k + 3] = Math.max(b[k + 3], q[k]);
            }
        }
        List<Integer> pieces = new ArrayList<>(boxes.keySet());
        for (int i = 0; i < pieces.size(); i++)
            for (int j = i + 1; j < pieces.size(); j++) {
                float[] a = boxes.get(pieces.get(i)), b = boxes.get(pieces.get(j));
                boolean near = true;
                for (int k = 0; k < 3; k++) near &= a[k] - margin <= b[k + 3] && b[k] - margin <= a[k + 3];
                int ra = root(parent, pieces.get(i)), rb = root(parent, pieces.get(j));
                if (near && ra != rb) parent.set(ra, rb);
            }
        Map<Integer, Float> bottoms = new HashMap<>(), sizes = new HashMap<>();
        for (int piece : pieces) {
            float[] b = boxes.get(piece);
            int r = root(parent, piece);
            bottoms.merge(r, b[1], Math::min);
            sizes.merge(r, (b[3] - b[0] + margin) * (b[4] - b[1] + margin) * (b[5] - b[2] + margin), Float::sum);
        }
        float biggest = 0;
        for (float size : sizes.values()) biggest = Math.max(biggest, size);
        boolean[] out = new boolean[first.length];
        for (int p = 0; p < out.length; p++) {
            if (first[p] < 0) continue;
            int r = root(parent, first[p]);
            out[p] = bottoms.get(r) > low + (high - low) * 0.2F && sizes.get(r) < biggest;
        }
        return out;
    }

    /** The convex hull in the plane (Andrew's monotone chain), or null when it has no area. */
    private static float[] hull(List<float[]> g, float ux, float uy, float uz, float vx, float vy, float vz) {
        int n = g.size();
        if (n < 3) return null;
        float[][] p = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] q = g.get(i);
            p[i] = new float[]{q[0] * ux + q[1] * uy + q[2] * uz, q[0] * vx + q[1] * vy + q[2] * vz, q[0], q[1], q[2]};
        }
        Arrays.sort(p, (a, b) -> a[0] != b[0] ? Float.compare(a[0], b[0]) : Float.compare(a[1], b[1]));
        float[][] h = new float[2 * n][];
        int k = 0;
        for (int i = 0; i < n; i++) {
            while (k >= 2 && turn(h[k - 2], h[k - 1], p[i]) <= 0) k--;
            h[k++] = p[i];
        }
        for (int i = n - 2, t = k + 1; i >= 0; i--) {
            while (k >= t && turn(h[k - 2], h[k - 1], p[i]) <= 0) k--;
            h[k++] = p[i];
        }
        k--;
        if (k < 3) return null;
        float area = 0;
        float[] out = new float[k * 3];
        for (int i = 0; i < k; i++) {
            float[] a = h[i], b = h[(i + 1) % k];
            area += a[0] * b[1] - b[0] * a[1];
            System.arraycopy(a, 2, out, i * 3, 3);
        }
        return Math.abs(area) < 2.0E-4F ? null : out;
    }

    private static float turn(float[] o, float[] a, float[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }
}
