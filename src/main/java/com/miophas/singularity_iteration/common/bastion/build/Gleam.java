// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import com.miophas.singularity_iteration.common.advent.Curve;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.1.11.470 (BASTION): what the lamps of a base do to its walls. The light of the game runs from cell to cell and comes from nowhere; in a room of large plain sheets that is
 * flat. So, while a section is meshed, each corner of a module asks which lamps it sees, and the answer is written into the quads: a level for the light map of the game and a
 * colour. Nothing is drawn twice, there is no shader and nothing to compute while one plays, and the light of the game (a torch, the sun through a gate) still counts.
 *
 * <p>One of these works on one section and is thrown away.
 */
public final class Gleam {
    /** How far the brightest lamp reaches, in blocks; a small one reaches less. */
    public static final int REACH = 9;

    /** What is left in a room whose lamps are out. */
    private static final float FILL = .3F;

    /** The world as far as light is concerned. */
    public interface Place {
        /** Which sides of a cell light does not pass ({@link Kit#ALL}: a solid block). */
        int shut(int x, int y, int z);
        int block(int x, int y, int z);
        int sky(int x, int y, int z);
    }

    /** A lamp where it hangs. level: how bright it burns now, 1 as it is meant to (0.1.11.483). */
    public record Source(float x, float y, float z, float nx, float ny, float nz, float power, float reach, float r, float g, float b, float level) {
        public Source(float x, float y, float z, float nx, float ny, float nz, float power, float r, float g, float b) {
            this(x, y, z, nx, ny, nz, power, Math.min(REACH, 2 + 3.6F * (float) Math.sqrt(power)), r, g, b, 1);
        }

        public static Source of(Slices.Lamp l, Kit.Kind k, int x, int y, int z) {
            return new Source(x + l.x(), y + l.y(), z + l.z(), l.nx(), l.ny(), l.nz(), k.power() * l.area(), line(k.colour() >> 16 & 255), line(k.colour() >> 8 & 255), line(k.colour() & 255));
        }

        /** The same lamp when it burns brighter or less bright (0.1.11.483). It reaches as far as before: what is lit stays the same, how much does not. */
        public Source at(float level) { return level == this.level ? this : new Source(x, y, z, nx, ny, nz, power, reach, r, g, b, level); }

        private static float line(int c) { return (float) Math.pow(c / 255., 2.2); }
    }

    private final Place place;
    private final List<Source> all;
    private final Map<Long, Source[]> near = new HashMap<>();
    private final float[] got = new float[4];
    private long[] seen = new long[1 << 12];      // open addressing; the lowest bit is the answer, 0: free
    private int seenCount;

    private final boolean grey;

    public Gleam(Place place, List<Source> lamps) { this(place, lamps, false); }

    /** grey: a shader pack has a light map of its own; a corner then says how bright it is, not in which colour. */
    public Gleam(Place place, List<Source> lamps, boolean grey) {
        this.place = place;
        this.all = lamps;
        this.grey = grey;
    }

    private static long key(int x, int y, int z) { return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL; }

    /**
     * Light at a corner that looks along n, for the light map: out 0..2 the colour of the corner (0..1), 3 the level of block light it is drawn at, 4 that of the sky.
     * block, sky: the least it is drawn at, because the game takes the larger of its own light and what is written into a corner; the colour makes up for it.
     */
    public void at(float x, float y, float z, float nx, float ny, float nz, float open, int block, int sky, float[] out) {
        ambient(x + nx * .5F, y + ny * .5F, z + nz * .5F);
        float fill = got[0] * (.25F + .75F * open) * (.74F + .26F * ny + .10F * Math.abs(nz)), day = got[1] * (.3F + .7F * open) * shade(nx, ny, nz);
        float r = 0, g = 0, b = 0, near = 0, burn = 0;
        int cx = floor(x + nx * .01F), cy = floor(y + ny * .01F), cz = floor(z + nz * .01F);
        for (Source s : around(cx, cy, cz)) {
            float dx = s.x - x, dy = s.y - y, dz = s.z - z, q = dx * dx + dy * dy + dz * dz;
            if (q > s.reach * s.reach) continue;
            float l = (float) Math.sqrt(q) + 1e-4F, to = (nx * dx + ny * dy + nz * dz) / l, from = -(s.nx * dx + s.ny * dy + s.nz * dz) / l;
            float end = 1 - q / (s.reach * s.reach);
            near += end * end; burn += end * end * s.level;
            if (to <= 0 || from <= -.1F) continue;
            float a = s.power * s.level * to * (.12F + .88F * Math.max(0, from)) / (q + .22F) * end * end;
            if (a < .003F) continue;
            a *= sees(s, x + nx * .2F, y + ny * .2F, z + nz * .2F);
            r += a * s.r; g += a * s.g; b += a * s.b;
        }
        if (near > 0) fill *= FILL + (1 - FILL) * burn / near;      // what the lamps throw back and forth grows and falls with them; the light of a torch far from any stays
        write(r + fill * .96F, g + fill, b + fill * 1.06F, day, block, sky, out);
    }

    /** Six directions at a few heights: the light for what moves. A corner takes the three that it looks at. */
    public static final class Probe {
        private final float y, step;
        private final float[][] cubes;      // for each height: +x -x +y -y +z -z, each red green blue
        /** What goes into the light map of the game: the same for the whole thing. */
        public final int level, sky;

        private Probe(float y, float step, float[][] cubes, int level, int sky) { this.y = y; this.step = step; this.cubes = cubes; this.level = level; this.sky = sky; }

        /** The colour of a corner at a height, for what looks along n (one long), drawn at {@link #level} and {@link #sky}: out 0..2. */
        public void at(float at, float nx, float ny, float nz, float[] out) {
            float h = Math.max(0, Math.min(cubes.length - 1.0001F, (at - y) / step));
            int i = (int) h;
            float k = h - i, x2 = nx * nx, y2 = ny * ny, z2 = nz * nz;
            float[] a = cubes[i], b = cubes[Math.min(i + 1, cubes.length - 1)];
            int x = nx > 0 ? 0 : 3, v = ny > 0 ? 6 : 9, z = nz > 0 ? 12 : 15;
            for (int c = 0; c < 3; c++) out[c] = (a[x + c] * x2 + a[v + c] * y2 + a[z + c] * z2) * (1 - k) + (b[x + c] * x2 + b[v + c] * y2 + b[z + c] * z2) * k;
        }
    }

    /** What stands between y and y + high. */
    public Probe probe(float x, float y, float z, float high, int heights) {
        float[][] c = new float[heights][18];
        float[] o = new float[5];
        int level = 0, sky = 0;
        for (int turn = 0; turn < 2; turn++)      // once to see how high the level has to be, once to write for it
            for (int i = 0; i < heights; i++) for (int d = 0; d < 6; d++) {
                int s = (d & 1) == 0 ? 1 : -1;
                at(x, y + high * i / Math.max(1, heights - 1), z, d < 2 ? s : 0, d / 2 == 1 ? s : 0, d > 3 ? s : 0, 1, level, sky, o);
                if (turn == 0) { level = Math.max(level, (int) o[3]); sky = Math.max(sky, Math.round(o[4])); }
                else System.arraycopy(o, 0, c[i], d * 3, 3);
            }
        return new Probe(y, high / Math.max(1, heights - 1), c, level, sky);
    }

    /** What shines itself. */
    public static void lamp(int colour, float[] out) {
        for (int i = 0; i < 3; i++) out[i] = (colour >> 16 - 8 * i & 255) / 255F;
        out[3] = 15;
        out[4] = 15;
    }

    /** 0.1.11.488: a lamp that belongs to the block shines on this corner; level 0..1, as the screen shows it. out: what {@link #at} left there. */
    public static void own(float level, float[] out) {
        float sky = out[4] / 15;
        if (level <= (grey(MAP[Math.round(Math.min(15, out[3]))]) + sky / (4 - 3 * sky)) * grey(out)) return;
        out[0] = level * .985F; out[1] = level * .995F; out[2] = Math.min(1, level * 1.02F);
        out[3] = 15;
    }

    private static float shade(float x, float y, float z) { return x * x * .6F + z * z * .8F + (y > 0 ? y * y : y * y * .5F); }

    private static int floor(float f) { int i = (int) f; return f < i ? i - 1 : i; }

    private long last = Long.MIN_VALUE;
    private Source[] lastNear;
    private Source[] around(int x, int y, int z) {
        long k = key(x, y, z);
        if (k == last) return lastNear;
        last = k;
        lastNear = near.get(k);
        if (lastNear == null) near.put(k, lastNear = reach(x, y, z));
        return lastNear;
    }

    private Source[] reach(int x, int y, int z) {
        List<Source> out = new ArrayList<>();
        for (Source s : all) { float dx = s.x - x - .5F, dy = s.y - y - .5F, dz = s.z - z - .5F; if (dx * dx + dy * dy + dz * dz < (s.reach + .9F) * (s.reach + .9F)) out.add(s); }
        return out.toArray(new Source[0]);
    }

    /** The light of the game between the middles of the cells: got 0 what it gives (linear), 1 what the sky gives by day (as the light map says), 2 its level. */
    private void ambient(float x, float y, float z) {
        float fx = x - .5F, fy = y - .5F, fz = z - .5F, b = 0, s = 0, n = 0;
        int ix = floor(fx), iy = floor(fy), iz = floor(fz);
        fx -= ix; fy -= iy; fz -= iz;
        for (int k = 0; k < 8; k++) {
            float w = ((k & 1) == 0 ? 1 - fx : fx) * ((k & 2) == 0 ? 1 - fy : fy) * ((k & 4) == 0 ? 1 - fz : fz);
            int cx = ix + (k & 1), cy = iy + (k >> 1 & 1), cz = iz + (k >> 2);
            if (w <= 1e-4F || place.shut(cx, cy, cz) == Kit.ALL) continue;
            n += w; b += w * place.block(cx, cy, cz); s += w * place.sky(cx, cy, cz);
        }
        if (n > 0) { b /= n; s /= n; }
        float e = b / 15;
        got[0] = .030F + .62F * e * e * (.35F + .65F * e);
        got[1] = s / 15;
        got[1] = got[1] / (4 - 3 * got[1]);
        got[2] = s;
    }

    /** 1: nothing stands between the lamp and the place. Asked once for each eighth of a cell. */
    private float sees(Source s, float x, float y, float z) {
        int qx = Math.round(x * 2), qy = Math.round(y * 2), qz = Math.round(z * 2);
        long k = mix(mix(key(qx, qy, qz)) ^ Float.floatToIntBits(s.x) ^ (long) Float.floatToIntBits(s.y) << 20 ^ (long) Float.floatToIntBits(s.z) << 32 ^ (long) (s.nx * 3 + s.nz * 9) << 7) | 2;
        int i = (int) (k >>> 40) & seen.length - 1;
        while (seen[i] != 0) { if ((seen[i] | 1) == (k | 1)) return seen[i] & 1; i = i + 1 & seen.length - 1; }
        boolean free = free(s.x + s.nx * .06F, s.y + s.ny * .06F, s.z + s.nz * .06F, x, y, z);
        seen[i] = k & ~1L | (free ? 1 : 0);
        if (++seenCount * 2 > seen.length) grow();
        return free ? 1 : 0;
    }

    private static long mix(long h) { h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L; h = (h ^ h >>> 27) * 0x94D049BB133111EBL; return h ^ h >>> 31; }

    private void grow() {
        long[] old = seen;
        seen = new long[old.length * 2];
        for (long k : old) if (k != 0) { int i = (int) (k >>> 40) & seen.length - 1; while (seen[i] != 0) i = i + 1 & seen.length - 1; seen[i] = k; }
    }

    /** From cell to cell along a line. */
    private boolean free(float x, float y, float z, float tx, float ty, float tz) {
        int ix = floor(x), iy = floor(y), iz = floor(z), ex = floor(tx), ey = floor(ty), ez = floor(tz);
        float dx = tx - x, dy = ty - y, dz = tz - z;
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        float ax = dx == 0 ? 1e9F : Math.abs(1 / dx), ay = dy == 0 ? 1e9F : Math.abs(1 / dy), az = dz == 0 ? 1e9F : Math.abs(1 / dz);
        float nx = (dx > 0 ? ix + 1 - x : x - ix) * ax, ny = (dy > 0 ? iy + 1 - y : y - iy) * ay, nz = (dz > 0 ? iz + 1 - z : z - iz) * az;
        int here = place.shut(ix, iy, iz);
        for (int i = 0; i < 40 && (ix != ex || iy != ey || iz != ez); i++) {
            int out;
            if (nx <= ny && nx <= nz) { if (nx > 1) return true; ix += sx; nx += ax; out = sx > 0 ? Kit.EAST : Kit.WEST; }
            else if (ny <= nz) { if (ny > 1) return true; iy += sy; ny += ay; out = sy > 0 ? Kit.UP : Kit.DOWN; }
            else { if (nz > 1) return true; iz += sz; nz += az; out = sz > 0 ? Kit.SOUTH : Kit.NORTH; }
            int next = place.shut(ix, iy, iz), in = (out & (Kit.DOWN | Kit.NORTH | Kit.WEST)) != 0 ? out << 1 : out >> 1;
            if ((here & out) != 0 || (next & in) != 0) return next == Kit.ALL && ix == ex && iy == ey && iz == ez;
            here = next;
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------- into the light map of the game
    /** The light map for block light alone, the brightness of the game in its middle, red green blue. */
    private static final float[][] MAP = new float[16][3];
    static {
        for (int i = 0; i < 16; i++) {
            float f = i / 15F, b = f / (4 - 3 * f) * 1.5F;
            float[] c = {b, b * ((b * .6F + .4F) * .6F + .4F), b * (b * b * .6F + .4F)};
            for (int k = 0; k < 3; k++) {
                float v = Math.min(1, c[k] + (.75F - c[k]) * .04F), d = 1 - v;
                v = v + (1 - d * d * d * d - v) * .5F;
                MAP[i][k] = Math.min(1, v + (.75F - v) * .04F);
            }
        }
    }

    /** What the light map gives: for the workshop. */
    public static float[] map(int level) { return MAP[level]; }

    private void write(float r, float g, float b, float day, int block, int sky, float[] out) {
        float[] want = {tone(r), tone(g), tone(b)};
        float most = Math.max(want[0], Math.max(want[1], want[2])), s = Math.max(got[2], sky) / 15, full = s <= 0 ? 0 : Math.min(1, day / (s / (4 - 3 * s)));      // the sun comes and goes without a new mesh: a corner under the sky stays bright
        if (!grey) {      // 0.1.11.488: the higher the level, the less brown there is in the light map: as high as it goes, and the colour does the rest
            float sun = s <= 0 ? 0 : s / (4 - 3 * s), o = Math.max(full * Curve.glide(day, most * .6F, most * 1.1F + .01F), most);      // where the lamps are as bright as the day, they are what counts
            int at = block;
            while (at < 15 && grey(MAP[at]) * o < most) at++;
            o = Math.max(o, most / grey(MAP[at]));
            if (o * grey(MAP[at]) > most && at == block && full <= 0) o = most / grey(MAP[at]);
            for (int i = 0; i < 3; i++) out[i] = most <= 0 ? 0 : Math.min(1, o * want[i] / most * (grey(MAP[at]) + sun) / (MAP[at][i] + sun));
            out[3] = at;
            out[4] = Math.max(got[2], sky);
            return;
        }
        int level = block;
        while (level < 15 && (want[0] > MAP[level][0] || want[1] > MAP[level][1] || want[2] > MAP[level][2])) level++;
        for (int i = 0; i < 3; i++) out[i] = want[i] / MAP[level][i];
        if (full > 0) {      // what makes the brown of a low level grey again would be blue in the sun: the more sky, the less of it
            float top = Math.max(out[0], Math.max(out[1], out[2])), k = Math.min(1, full * 1.6F), a = Math.max(full, top);
            for (int i = 0; i < 3; i++) out[i] += (a * (.8F + .2F * (most > 0 ? want[i] / most : 1)) - out[i]) * k;
        }
        out[0] = out[1] = out[2] = grey(out);
        for (int i = 0; i < 3; i++) out[i] = Math.min(1, out[i]);
        out[3] = level;
        out[4] = Math.max(got[2], sky);
    }

    private static float grey(float[] c) { return c[0] * .3F + c[1] * .59F + c[2] * .11F; }

    /** From light to what the screen shows. */
    private static float tone(float e) { return (float) Math.pow(Math.min(1, e * 1.3F / (1 + e * .3F)), 1 / 2.2); }
}
