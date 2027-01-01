import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.stream.IntStream;

/** PROJECT FORGE: how open each point of an asset lies. Rays over the half space of every texel, against a tree of boxes. */
public final class Occlusion {
    static float[] tri;      // 10 a triangle: three corners, its component
    static int[] order, left, count;
    static float[] lo, hi;
    static int nodes;

    public static void main(String[] a) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(Files.readAllBytes(Path.of(a[0])));
        int n = in.getInt(), m = in.getInt();
        float reach = Float.parseFloat(a[2]);
        tri = new float[n * 10];
        float[] p = new float[m * 7];
        in.asFloatBuffer().get(tri).get(p);
        build(n);
        int rays = 64;
        float[] dir = new float[rays * 3];
        for (int i = 0; i < rays; i++) {      // as many where more light comes from
            double u = (i + 0.5) / rays, r = Math.sqrt(u), f = i * 2.399963;
            dir[i * 3] = (float) (r * Math.cos(f)); dir[i * 3 + 1] = (float) (r * Math.sin(f)); dir[i * 3 + 2] = (float) Math.sqrt(1 - u);
        }
        float[] out = new float[m];
        IntStream.range(0, m).parallel().forEach(k -> {
            int o = k * 7;
            float nx = p[o + 3], ny = p[o + 4], nz = p[o + 5], tx, ty, tz, l;
            if (Math.abs(ny) < 0.9F) { tx = nz; ty = 0; tz = -nx; } else { tx = 0; ty = -nz; tz = ny; }
            l = (float) Math.sqrt(tx * tx + ty * ty + tz * tz); tx /= l; ty /= l; tz /= l;
            float bx = ny * tz - nz * ty, by = nz * tx - nx * tz, bz = nx * ty - ny * tx, sum = 0;
            for (int i = 0; i < rays; i++) {
                float x = dir[i * 3], y = dir[i * 3 + 1], z = dir[i * 3 + 2];
                sum += shade(p[o], p[o + 1], p[o + 2], tx * x + bx * y + nx * z, ty * x + by * y + ny * z, tz * x + bz * y + nz * z, reach, p[o + 6]);
            }
            out[k] = 1 - sum / rays;
        });
        ByteBuffer b = ByteBuffer.allocate(m * 4);
        b.asFloatBuffer().put(out);
        Files.write(Path.of(a[1]), b.array());
    }

    /** How dark one ray is: 1 right before the nose, 0 at the end of its reach; another component counts half, since it moves away. */
    static float shade(float ox, float oy, float oz, float dx, float dy, float dz, float reach, float own) {
        int[] stack = new int[64];
        int s = 0;
        float ix = 1 / dx, iy = 1 / dy, iz = 1 / dz, dark = 0;
        stack[s++] = 0;
        while (s > 0) {
            int q = stack[--s], k = q * 3;
            float a = (lo[k] - ox) * ix, b = (hi[k] - ox) * ix, t0 = Math.min(a, b), t1 = Math.max(a, b);
            a = (lo[k + 1] - oy) * iy; b = (hi[k + 1] - oy) * iy; t0 = Math.max(t0, Math.min(a, b)); t1 = Math.min(t1, Math.max(a, b));
            a = (lo[k + 2] - oz) * iz; b = (hi[k + 2] - oz) * iz; t0 = Math.max(t0, Math.min(a, b)); t1 = Math.min(t1, Math.max(a, b));
            if (!(t1 >= Math.max(0, t0)) || t0 > reach) continue;
            if (count[q] == 0) { stack[s++] = left[q]; stack[s++] = left[q] + 1; continue; }
            for (int i = left[q]; i < left[q] + count[q]; i++) {
                int o = order[i] * 10;
                float t = hit(o, ox, oy, oz, dx, dy, dz);
                if (t > 1e-3F && t < reach) dark = Math.max(dark, (1 - t / reach) * (tri[o + 9] == own ? 1 : 0.5F));
            }
        }
        return dark;
    }

    static float hit(int o, float ox, float oy, float oz, float dx, float dy, float dz) {
        float ax = tri[o + 3] - tri[o], ay = tri[o + 4] - tri[o + 1], az = tri[o + 5] - tri[o + 2], bx = tri[o + 6] - tri[o], by = tri[o + 7] - tri[o + 1], bz = tri[o + 8] - tri[o + 2];
        float px = dy * bz - dz * by, py = dz * bx - dx * bz, pz = dx * by - dy * bx, det = ax * px + ay * py + az * pz;
        if (Math.abs(det) < 1e-8F) return -1;
        float inv = 1 / det, sx = ox - tri[o], sy = oy - tri[o + 1], sz = oz - tri[o + 2], u = (sx * px + sy * py + sz * pz) * inv;
        if (u < 0 || u > 1) return -1;
        float qx = sy * az - sz * ay, qy = sz * ax - sx * az, qz = sx * ay - sy * ax, v = (dx * qx + dy * qy + dz * qz) * inv;
        return v < 0 || u + v > 1 ? -1 : (bx * qx + by * qy + bz * qz) * inv;
    }

    static void build(int n) {
        order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        left = new int[2 * n + 2]; count = new int[2 * n + 2]; lo = new float[6 * n + 6]; hi = new float[6 * n + 6];
        nodes = 1;
        split(0, 0, n);
    }

    static void split(int q, int from, int to) {
        for (int c = 0; c < 3; c++) { lo[q * 3 + c] = Float.MAX_VALUE; hi[q * 3 + c] = -Float.MAX_VALUE; }
        for (int i = from; i < to; i++) for (int k = 0; k < 9; k++) {
            float v = tri[order[i] * 10 + k];
            lo[q * 3 + k % 3] = Math.min(lo[q * 3 + k % 3], v - 1e-4F); hi[q * 3 + k % 3] = Math.max(hi[q * 3 + k % 3], v + 1e-4F);
        }
        if (to - from <= 4) { left[q] = from; count[q] = to - from; return; }
        int c = 0;
        for (int k = 1; k < 3; k++) if (hi[q * 3 + k] - lo[q * 3 + k] > hi[q * 3 + c] - lo[q * 3 + c]) c = k;
        int ax = c;
        Integer[] o = new Integer[to - from];
        for (int i = from; i < to; i++) o[i - from] = order[i];
        java.util.Arrays.sort(o, (i, j) -> Float.compare(tri[i * 10 + ax] + tri[i * 10 + 3 + ax] + tri[i * 10 + 6 + ax], tri[j * 10 + ax] + tri[j * 10 + 3 + ax] + tri[j * 10 + 6 + ax]));
        for (int i = from; i < to; i++) order[i] = o[i - from];
        int k = nodes;
        nodes += 2;
        left[q] = k;
        int mid = (from + to) / 2;
        split(k, from, mid);
        split(k + 1, mid, to);
    }
}
