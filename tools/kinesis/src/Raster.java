import com.miophas.singularity_iteration.common.armament.ArmsModel;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import org.joml.*;
import org.joml.Math;

/**
 * PROJECT FORGE: a small renderer without a graphics card. GAME: the two fixed lights of the game on textures, nothing else.
 * CLAY: the bare shape. STUDIO: one lamp with shadows, for the judgement of a product. All three draw the same faces.
 */
final class Raster {
    enum Look { GAME, CLAY, STUDIO }

    static final class Tex {
        final int w, h; final int[] p;
        Tex(BufferedImage im) { w = im.getWidth(); h = im.getHeight(); p = im.getRGB(0, 0, w, h, null, 0, w); }
        static Tex read(Path f) throws IOException { return new Tex(ImageIO.read(f.toFile())); }
        static Tex plain(int rgb) { BufferedImage b = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB); b.setRGB(0, 0, 0xFF000000 | rgb); return new Tex(b); }
        int at(float u, float v) { int x = Math.max(0, Math.min(w - 1, (int) (u * w))), y = Math.max(0, Math.min(h - 1, (int) (v * h))); return p[y * w + x]; }
    }

    final int w, h, ss, W, H;
    final float[] z, r, g, b;
    final Matrix4f view = new Matrix4f(), proj = new Matrix4f(), both = new Matrix4f();
    final Vector3f eye = new Vector3f();
    Look look = Look.GAME;
    /** Below 1 a face lets through what is behind it, and it shines: the other places a thing is in. */
    float solid = 1;
    static final int SM = 1536;
    float[] shadow;
    final Matrix4f sun = new Matrix4f();
    final Vector3f lamp = new Vector3f(-0.45F, 0.9F, 0.75F).normalize();

    Raster(int w, int h, int ss) {
        this.w = w; this.h = h; this.ss = ss; W = w * ss; H = h * ss;
        z = new float[W * H]; r = new float[W * H]; g = new float[W * H]; b = new float[W * H];
    }

    void clear(int top, int bottom) {
        for (int y = 0; y < H; y++) {
            float k = y / (float) (H - 1);
            float cr = Math.lerp(top >> 16 & 255, bottom >> 16 & 255, k) / 255, cg = Math.lerp(top >> 8 & 255, bottom >> 8 & 255, k) / 255, cb = Math.lerp(top & 255, bottom & 255, k) / 255;
            for (int x = 0; x < W; x++) { int i = y * W + x; z[i] = Float.MAX_VALUE; r[i] = cr; g[i] = cg; b[i] = cb; }
        }
    }

    /** Looks at a point from yaw and pitch (degrees, 0: at the front of who looks to +z). fov 0: no perspective, size: half the height that is seen. */
    Raster camera(Vector3f at, float yaw, float pitch, float dist, float fov, float size) {
        float a = Math.toRadians(yaw), p = Math.toRadians(pitch);
        eye.set(at).add(Math.sin(a) * Math.cos(p) * dist, Math.sin(p) * dist, Math.cos(a) * Math.cos(p) * dist);
        view.identity().lookAt(eye, at, new Vector3f(0, 1, 0));
        float asp = w / (float) h;
        if (fov > 0) proj.identity().perspective(Math.toRadians(fov), asp, 0.5F, 4000); else proj.identity().ortho(-size * asp, size * asp, -size, size, 0.1F, 4000);
        proj.mul(view, both);
        return this;
    }

    void light(Vector3f at, float size) {
        shadow = new float[SM * SM];
        java.util.Arrays.fill(shadow, Float.MAX_VALUE);
        sun.identity().ortho(-size, size, -size, size, 0.1F, size * 6).lookAt(new Vector3f(lamp).mul(size * 3).add(at), at, new Vector3f(0, 1, 0));
    }

    private final Vector4f[] c = {new Vector4f(), new Vector4f(), new Vector4f(), new Vector4f()};
    private final Vector3f nn = new Vector3f(), ww = new Vector3f();
    private final Vector3f[] wp = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private final Matrix3f nm = new Matrix3f();

    void cast(float[][] faces, Matrix4f m) {
        for (float[] f : faces) {
            for (int i = 0; i < 4; i++) { m.transformPosition(f[i * 5], f[i * 5 + 1], f[i * 5 + 2], ww); sun.transform(ww.x, ww.y, ww.z, 1, c[i]); }
            shade(0, 1, 2); shade(0, 2, 3);
        }
    }

    private void shade(int i0, int i1, int i2) {
        float x0 = (c[i0].x + 1) * SM / 2, y0 = (c[i0].y + 1) * SM / 2, x1 = (c[i1].x + 1) * SM / 2, y1 = (c[i1].y + 1) * SM / 2, x2 = (c[i2].x + 1) * SM / 2, y2 = (c[i2].y + 1) * SM / 2;
        float det = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(det) < 1e-6F) return;
        int ax = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), bx = Math.min(SM - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2)))), ay = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), by = Math.min(SM - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        for (int y = ay; y <= by; y++) for (int x = ax; x <= bx; x++) {
            float px = x + 0.5F, py = y + 0.5F, u = ((px - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) / det, v = ((x1 - x0) * (py - y0) - (px - x0) * (y1 - y0)) / det;
            if (u < -1e-3F || v < -1e-3F || u + v > 1.001F) continue;
            float d = c[i0].z + (c[i1].z - c[i0].z) * u + (c[i2].z - c[i0].z) * v;
            int i = y * SM + x;
            if (d < shadow[i]) shadow[i] = d;
        }
    }

    /** Blocks away from the middle of the scene at which the ground is lost in the haze; 0: it ends at its edge. */
    float haze;

    /** glow 0..1 of its own light for faces with the flag; tone: a tint. */
    void draw(float[][] faces, byte[] flags, Matrix4f m, Tex t, float glow, Vector3f tone) {
        m.normal(nm);
        for (int k = 0; k < faces.length; k++) {
            float[] f = faces[k];
            nm.transform(f[20], f[21], f[22], nn).normalize();
            boolean lit = flags != null && (flags[k] & ArmsModel.GLOW) != 0;
            for (int i = 0; i < 4; i++) { m.transformPosition(f[i * 5], f[i * 5 + 1], f[i * 5 + 2], wp[i]); both.transform(wp[i].x, wp[i].y, wp[i].z, 1, c[i]); }
            float l;
            if (look == Look.GAME) {
                float a = Math.max(0, (0.2F * nn.x + nn.y - 0.7F * nn.z) * 0.8084521F), bb = Math.max(0, (-0.2F * nn.x + nn.y + 0.7F * nn.z) * 0.8084521F);
                l = Math.min(1, (a + bb) * 0.6F + 0.4F);
            } else {
                l = 0;
            }
            float e = lit ? glow : 0;
            tri(f, 0, 1, 2, t, l, e, tone, lit); tri(f, 0, 2, 3, t, l, e, tone, lit);
        }
    }

    private void tri(float[] f, int i0, int i1, int i2, Tex t, float l, float glow, Vector3f tone, boolean lit) {
        Vector4f a = c[i0], bb = c[i1], cc = c[i2];
        if (a.w < 0.05F || bb.w < 0.05F || cc.w < 0.05F) { clip(f, i0, i1, i2, t, l, glow, tone, lit); return; }
        fill(a, bb, cc, f[i0 * 5 + 3], f[i0 * 5 + 4], f[i1 * 5 + 3], f[i1 * 5 + 4], f[i2 * 5 + 3], f[i2 * 5 + 4], wp[i0], wp[i1], wp[i2], t, l, glow, tone, lit);
    }

    /** What reaches behind the eye is cut off just before it. */
    private void clip(float[] f, int i0, int i1, int i2, Tex t, float l, float glow, Vector3f tone, boolean lit) {
        int[] in = {i0, i1, i2};
        java.util.ArrayList<float[]> out = new java.util.ArrayList<>();
        float near = 0.06F;
        for (int k = 0; k < 3; k++) {
            int p = in[k], q = in[(k + 1) % 3];
            float[] vp = {c[p].x, c[p].y, c[p].z, c[p].w, f[p * 5 + 3], f[p * 5 + 4], wp[p].x, wp[p].y, wp[p].z}, vq = {c[q].x, c[q].y, c[q].z, c[q].w, f[q * 5 + 3], f[q * 5 + 4], wp[q].x, wp[q].y, wp[q].z};
            if (vp[3] >= near) out.add(vp);
            if (vp[3] >= near != vq[3] >= near) {
                float s = (near - vp[3]) / (vq[3] - vp[3]);
                float[] n = new float[9];
                for (int j = 0; j < 9; j++) n[j] = vp[j] + (vq[j] - vp[j]) * s;
                out.add(n);
            }
        }
        for (int k = 1; k + 1 < out.size(); k++) {
            float[] a = out.get(0), b2 = out.get(k), d = out.get(k + 1);
            fill(new Vector4f(a[0], a[1], a[2], a[3]), new Vector4f(b2[0], b2[1], b2[2], b2[3]), new Vector4f(d[0], d[1], d[2], d[3]), a[4], a[5], b2[4], b2[5], d[4], d[5], new Vector3f(a[6], a[7], a[8]), new Vector3f(b2[6], b2[7], b2[8]), new Vector3f(d[6], d[7], d[8]), t, l, glow, tone, lit);
        }
    }

    private void fill(Vector4f p0, Vector4f p1, Vector4f p2, float u0, float v0, float u1, float v1, float u2, float v2, Vector3f w0, Vector3f w1, Vector3f w2, Tex t, float l, float glow, Vector3f tone, boolean lit) {
        float x0 = (p0.x / p0.w + 1) * W / 2, y0 = (1 - p0.y / p0.w) * H / 2, x1 = (p1.x / p1.w + 1) * W / 2, y1 = (1 - p1.y / p1.w) * H / 2, x2 = (p2.x / p2.w + 1) * W / 2, y2 = (1 - p2.y / p2.w) * H / 2;
        float det = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(det) < 1e-5F) return;
        int ax = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), bx = Math.min(W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2)))), ay = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), by = Math.min(H - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        float i0 = 1 / p0.w, i1 = 1 / p1.w, i2 = 1 / p2.w, inv = 1 / det, z0 = p0.z * i0, z1 = p1.z * i1, z2 = p2.z * i2;
        boolean back = det > 0;
        for (int y = ay; y <= by; y++) for (int x = ax; x <= bx; x++) {
            float px = x + 0.5F, py = y + 0.5F, b1 = ((px - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) * inv, b2 = ((x1 - x0) * (py - y0) - (px - x0) * (y1 - y0)) * inv, b0 = 1 - b1 - b2;
            if (b0 < 0 || b1 < 0 || b2 < 0) continue;
            float d = b0 * z0 + b1 * z1 + b2 * z2;
            int i = y * W + x;
            if (d >= z[i]) continue;
            float q = 1 / (b0 * i0 + b1 * i1 + b2 * i2), k0 = b0 * i0 * q, k1 = b1 * i1 * q, k2 = b2 * i2 * q;
            int rgb = t.at(k0 * u0 + k1 * u1 + k2 * u2, k0 * v0 + k1 * v1 + k2 * v2);
            if ((rgb >>> 24) < 26) continue;
            float cr = (rgb >> 16 & 255) / 255F, cg = (rgb >> 8 & 255) / 255F, cb = (rgb & 255) / 255F;
            if (tone != null) { cr *= tone.x; cg *= tone.y; cb *= tone.z; }
            float or, og, ob;
            if (look == Look.GAME) {
                float s = Math.max(l, glow);
                if (lit && glow <= 0) s *= 0.45F;
                or = cr * s; og = cg * s; ob = cb * s;
            } else {
                float wx = k0 * w0.x + k1 * w1.x + k2 * w2.x, wy = k0 * w0.y + k1 * w1.y + k2 * w2.y, wz = k0 * w0.z + k1 * w1.z + k2 * w2.z;
                float nl = nn.dot(lamp), sh = shadow == null || nl <= 0 ? 1 : lit(wx + nn.x * 0.25F, wy + nn.y * 0.25F, wz + nn.z * 0.25F);
                float sky = 0.5F + 0.5F * nn.y, key = Math.max(0, nl) * sh;
                float ex = eye.x - wx, ey = eye.y - wy, ez = eye.z - wz, el = 1 / Math.sqrt(ex * ex + ey * ey + ez * ez);
                float hx = lamp.x + ex * el, hy = lamp.y + ey * el, hz = lamp.z + ez * el, hl = 1 / Math.sqrt(hx * hx + hy * hy + hz * hz);
                float nh = Math.max(0, (nn.x * hx + nn.y * hy + nn.z * hz) * hl), nv = Math.max(0, (nn.x * ex + nn.y * ey + nn.z * ez) * el);
                float spec = (float) java.lang.Math.pow(nh, 26) * 0.35F * sh * (nl > 0 ? 1 : 0), rim = (float) java.lang.Math.pow(1 - nv, 4) * 0.16F * sky;
                if (look == Look.CLAY) { cr = cg = cb = 0.60F; spec *= 0.25F; }
                float dr = 0.36F + 0.16F * sky + 0.88F * key, dg = 0.37F + 0.18F * sky + 0.85F * key, db = 0.41F + 0.22F * sky + 0.78F * key;
                float lum = 0.3F + 0.7F * (cr * 0.3F + cg * 0.6F + cb * 0.1F);
                if (look == Look.STUDIO && lit && glow > 0) { or = cr * 1.05F; og = cg * 1.05F; ob = cb * 1.05F; }
                else { or = cr * dr + (spec + rim) * lum; og = cg * dg + (spec + rim) * lum; ob = cb * db + (spec + rim * 1.15F) * lum; }
            }
            if (solid < 1) { r[i] += (or * .35F + .10F - r[i] * .5F) * solid; g[i] += (og * .5F + .45F - g[i] * .5F) * solid; b[i] += (ob * .5F + .6F - b[i] * .5F) * solid; continue; }
            if (haze > 0) {
                float wx = k0 * w0.x + k1 * w1.x + k2 * w2.x, wz = k0 * w0.z + k1 * w1.z + k2 * w2.z, k = Math.max(0, Math.min(1, ((float) Math.sqrt(wx * wx + wz * wz) / 16 - haze * .35F) / (haze * .65F)));
                k = k * k * (3 - 2 * k);
                or += (r[i] - or) * k; og += (g[i] - og) * k; ob += (b[i] - ob) * k;
            }
            z[i] = d; r[i] = or; g[i] = og; b[i] = ob;
        }
    }

    private float lit(float x, float y, float zz) {
        Vector4f v = sun.transform(new Vector4f(x, y, zz, 1));
        float sx = (v.x + 1) * SM / 2, sy = (v.y + 1) * SM / 2, s = 0;
        int n = 0;
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            int px = (int) (sx + i * 1.4F), py = (int) (sy + j * 1.4F);
            n++;
            if (px < 0 || py < 0 || px >= SM || py >= SM || v.z <= shadow[py * SM + px] + 0.0006F) s++;
        }
        return s / n;
    }

    /** A line of light between two points, added to what is there; width in pixels of space. */
    void ray(Vector3f a, Vector3f e, float width, float cr, float cg, float cb, float a0, float a1) {
        Vector4f p = both.transform(new Vector4f(a, 1)), q = both.transform(new Vector4f(e, 1));
        if (p.w < 0.1F || q.w < 0.1F) return;
        float x0 = (p.x / p.w + 1) * W / 2, y0 = (1 - p.y / p.w) * H / 2, x1 = (q.x / q.w + 1) * W / 2, y1 = (1 - q.y / q.w) * H / 2;
        float s = H / 2F * proj.m11(), w0 = Math.max(0.6F, width * s / p.w), w1 = Math.max(0.6F, width * s / q.w), m = Math.max(w0, w1);
        float dx = x1 - x0, dy = y1 - y0, ll = dx * dx + dy * dy;
        if (ll > 4e7F) return;
        for (int y = Math.max(0, (int) (Math.min(y0, y1) - m)); y <= Math.min(H - 1, Math.max(y0, y1) + m); y++) for (int x = Math.max(0, (int) (Math.min(x0, x1) - m)); x <= Math.min(W - 1, Math.max(x0, x1) + m); x++) {
            float u = ll < 1e-4F ? 0 : ((x - x0) * dx + (y - y0) * dy) / ll, ex = x - x0 - u * dx, ey = y - y0 - u * dy, d = Math.sqrt(ex * ex + ey * ey) / Math.lerp(w0, w1, u);
            if (d >= 1 || u < 0 || u >= 1) continue;                             // cut square: rays that follow each other do not add up where they meet
            int i = y * W + x;
            if (Math.lerp(p.z / p.w, q.z / q.w, u) > z[i]) continue;
            float k = (1 - d) * (1 - d) * Math.lerp(a0, a1, u);
            if (cr + cg + cb == 0) { k = 1 - Math.min(1, 1.6F * k); r[i] *= k; g[i] *= k; b[i] *= k; }      // a ray of no colour takes light away
            else { r[i] += cr * k; g[i] += cg * k; b[i] += cb * k; }
        }
    }

    BufferedImage image() {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        float n = 1F / (ss * ss);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float cr = 0, cg = 0, cb = 0;
            for (int j = 0; j < ss; j++) for (int i = 0; i < ss; i++) { int k = (y * ss + j) * W + x * ss + i; cr += Math.min(1.2F, r[k]); cg += Math.min(1.2F, g[k]); cb += Math.min(1.2F, b[k]); }
            im.setRGB(x, y, Math.min(255, (int) (cr * n * 255)) << 16 | Math.min(255, (int) (cg * n * 255)) << 8 | Math.min(255, (int) (cb * n * 255)));
        }
        return im;
    }
}
