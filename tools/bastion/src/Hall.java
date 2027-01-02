import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.google.gson.*;
import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.bastion.build.*;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.miophas.singularity_iteration.common.bastion.cube.Field;
import com.miophas.singularity_iteration.common.bastion.cube.Skin;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
import org.joml.*;
import org.joml.Math;

/**
 * PROJECT BASTION: a building without the game. Blocks, the modules of the mod (the same files the game reads), suits and tools, under the
 * light of the game: block light and sky light that spread from cell to cell, its light map, its shade of each side and the soft corners
 * between blocks. Nothing is added afterwards: no bloom, no shadows, no grading.
 *
 * Hall SCENE.json OUTDIR [first last]: one picture for each camera, or for each frame.
 */
public final class Hall {
    static final Path DIR = Path.of(System.getProperty("arms", "build/kinesis/assets"));
    static final Map<String, ArmsModel> MODELS = new java.util.concurrent.ConcurrentHashMap<>();
    static final Map<String, Tex> TEX = new java.util.concurrent.ConcurrentHashMap<>();
    static final String[] DIRS = {"src/main/resources/assets/mio_icif/bastion", "src/main/resources/assets/mio_icif/armament", "src/main/resources/assets/mio_icif/textures/block/bastion", "build/lattice/assets", "build/bastion/assets", DIR.toString()};
    static ZipFile JAR;

    record Tex(int w, int h, int[] p) {
        int at(float u, float v) { int x = Math.max(0, Math.min(w - 1, (int) (u * w))), y = Math.max(0, Math.min(h - 1, (int) (v * h))); return p[y * w + x]; }
        static Tex of(BufferedImage im) { int w = im.getWidth(), h = im.getHeight(); return new Tex(w, h, im.getRGB(0, 0, w, h, null, 0, w)); }
    }

    static ArmsModel model(String n) {
        return MODELS.computeIfAbsent(n, k -> {
            for (String d : DIRS) {
                Path f = Path.of(d, k + ".arms");
                if (Files.exists(f)) try (InputStream in = new BufferedInputStream(Files.newInputStream(f))) { return ArmsModel.read(in); } catch (IOException x) { throw new UncheckedIOException(x); }
            }
            throw new IllegalArgumentException("no model " + k);
        });
    }

    static Tex tex(String n) {
        int tint = n.indexOf('#');      // grass_block_top#91BD59: a sheet that the game colours
        if (tint >= 0) {
            Tex b = tex(n.substring(0, tint));
            int c = Integer.parseInt(n.substring(tint + 1), 16);
            return TEX.computeIfAbsent(n, k -> new Tex(b.w, b.h, java.util.stream.IntStream.of(b.p).map(q -> q & 0xFF000000 | (q >> 16 & 255) * (c >> 16 & 255) / 255 << 16 | (q >> 8 & 255) * (c >> 8 & 255) / 255 << 8 | (q & 255) * (c & 255) / 255).toArray()));
        }
        return TEX.computeIfAbsent(n, k -> {
            try {
                for (String d : DIRS) if (Files.exists(Path.of(d, k + ".png"))) return Tex.of(ImageIO.read(Path.of(d, k + ".png").toFile()));
                synchronized (Hall.class) {
                    ZipEntry e = JAR.getEntry("assets/minecraft/textures/block/" + k + ".png");
                    if (e == null) throw new IllegalArgumentException("no picture " + k);
                    BufferedImage im = ImageIO.read(JAR.getInputStream(e));
                    return Tex.of(im.getSubimage(0, 0, im.getWidth(), im.getWidth()));
                }
            } catch (IOException x) { throw new UncheckedIOException(x); }
        });
    }

    // ---------------------------------------------------------------------------------------------- the world
    int ox, oy, oz, nx, ny, nz;
    byte[] cell;                      // palette number (0 air)
    boolean[] solid;
    byte[] sides;                     // what does not let light through, for each cell: the sides of Kit
    final List<Object[]> modules = new ArrayList<>();      // {Kit.Kind, Kit.Layout, x, y, z}: what the mod builds with
    final List<String> palette = new ArrayList<>(List.of("air"));
    float day = 1;
    int[] cubes;                      // the fourth base: a Cell for each place, 0: none
    /** All of it as the fourth base sees it. */
    final Field field = (x, y, z) -> { int i = at(x, y, z); return i < 0 ? Cell.AIR : cubes[i] != 0 ? cubes[i] : solid[i] ? Cell.WALL : cell[i] != 0 || sides[i] != 0 ? Cell.SOFT : Cell.AIR; };
    static final String CUBE = "cube";
    static final float LAMP = 2.6F;

    int at(int x, int y, int z) { x -= ox; y -= oy; z -= oz; return x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz ? -1 : (y * nz + z) * nx + x; }

    /** The light while some lamps are on and some doors are open: every set of them is worked out once, as the game does when one is switched. */
    final class State {
        final byte[] block = new byte[nx * ny * nz], sky = new byte[nx * ny * nz];
        final boolean[] shut = solid.clone();
        final long on;

        State(long on) {
            this.on = on;
            if (scene.has("doors")) for (JsonElement e : scene.getAsJsonArray("doors")) {
                float[] c = nums(e);
                if (!has(c[6])) for (int y = (int) c[1]; y < c[4]; y++) for (int z = (int) c[2]; z < c[5]; z++) for (int x = (int) c[0]; x < c[3]; x++) { int i = at(x, y, z); if (i >= 0) shut[i] = true; }
            }
            ArrayDeque<int[]> q = new ArrayDeque<>();
            for (int x = ox; x < ox + nx; x++) for (int z = oz; z < oz + nz; z++) for (int y = oy + ny - 1; y >= oy; y--) { int i = at(x, y, z); if (shut[i] || sides[i] == Kit.ALL) break; sky[i] = 15; q.add(new int[]{x, y, z}); }
            spread(sky, q);
            for (Object[] m : modules) {      // a part that holds a lamp gives light, as its block does in the game
                Kit.Layout y = (Kit.Layout) m[1];
                if (y.kind().light() == 0) continue;
                Slices.Lamp[][] lamps = slices(y).lamps;
                for (int p = 0; p < lamps.length; p++) if (lamps[p].length > 0) {
                    int[] c = {(int) m[2] + y.cells()[p][0], (int) m[3] + y.cells()[p][1], (int) m[4] + y.cells()[p][2]};
                    int i = at(c[0], c[1], c[2]);
                    if (i >= 0) { block[i] = (byte) Math.max(block[i], y.kind().light()); q.add(c); }
                }
            }
            for (int y = oy; y < oy + ny; y++) for (int z = oz; z < oz + nz; z++) for (int x = ox; x < ox + nx; x++) if (Cell.what(cubes[at(x, y, z)]) == Cell.LAMP) { block[at(x, y, z)] = (byte) (Cell.gap(cubes[at(x, y, z)]) == Cell.PLAIN ? 12 : 5); q.add(new int[]{x, y, z}); }
            for (JsonElement e : scene.getAsJsonArray("lights")) {
                float[] c = nums(e);
                int x = (int) Math.floor(c[0]), y = (int) Math.floor(c[1]), z = (int) Math.floor(c[2]), i = at(x, y, z);
                if (i < 0 || c.length > 4 && !has(c[4])) continue;
                block[i] = (byte) Math.max(block[i], c[3]);
                q.add(new int[]{x, y, z});
            }
            spread(block, q);
        }

        boolean has(float group) { return group < 0 || (on >> (int) group & 1) != 0; }

        void spread(byte[] l, ArrayDeque<int[]> q) {
        int[][] d = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int v = l[at(c[0], c[1], c[2])];
            for (int[] e : d) {
                int x = c[0] + e[0], y = c[1] + e[1], z = c[2] + e[2], i = at(x, y, z);
                if (i < 0 || shut[i] || (sides[at(c[0], c[1], c[2])] & out(e)) != 0 || (sides[i] & out(new int[]{-e[0], -e[1], -e[2]})) != 0) continue;
                int w = l == sky && v == 15 && e[1] == -1 ? 15 : v - 1;
                if (w > l[i]) { l[i] = (byte) w; q.add(new int[]{x, y, z}); }
            }
        }
        }

        final Map<String, List<Batch>> walls = new java.util.concurrent.ConcurrentHashMap<>();
    }
    final Map<Long, State> states = new java.util.concurrent.ConcurrentHashMap<>();

    static int out(int[] e) { return e[0] > 0 ? Kit.EAST : e[0] < 0 ? Kit.WEST : e[1] > 0 ? Kit.UP : e[1] < 0 ? Kit.DOWN : e[2] > 0 ? Kit.SOUTH : Kit.NORTH; }

    /** Light at a point, between the middles of the cells; walls do not count. */
    void light(State q, float x, float y, float z, float[] out) {
        final byte[] block = q.block, sky = q.sky;
        final boolean[] solid = q.shut;
        float fx = x - 0.5F, fy = y - 0.5F, fz = z - 0.5F;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
        fx -= ix; fy -= iy; fz -= iz;
        float b = 0, s = 0, n = 0;
        for (int k = 0; k < 8; k++) {
            int i = at(ix + (k & 1), iy + (k >> 1 & 1), iz + (k >> 2));
            if (i >= 0 && (solid[i] || sides[i] == Kit.ALL)) continue;
            float w = ((k & 1) == 0 ? 1 - fx : fx) * ((k >> 1 & 1) == 0 ? 1 - fy : fy) * ((k >> 2) == 0 ? 1 - fz : fz);
            if (w <= 0) continue;
            n += w; b += w * (i < 0 ? 0 : block[i]); s += w * (i < 0 ? 15 : sky[i]);
        }
        if (n < 1e-4F) { int i = at((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)); b = i < 0 ? 0 : block[i]; s = i < 0 ? 15 : sky[i]; n = 1; }
        map(b / n, s / n, out);
    }

    /** The light map of the game (1.21.1), overworld, brightness at its default. */
    void map(float b, float s, float[] o) {
        float fb = b / 15, fs = s / 15;
        fb = fb / (4 - 3 * fb) * 1.45F; fs = fs / (4 - 3 * fs);
        float r = fb, g = fb * ((fb * 0.6F + 0.4F) * 0.6F + 0.4F), bl = fb * (fb * fb * 0.6F + 0.4F), k = fs * (day * 0.95F + 0.05F), cool = Math.lerp(day, 1, 0.35F);
        r += k * cool; g += k * cool; bl += k;
        o[0] = tone(r); o[1] = tone(g); o[2] = tone(bl);
    }

    static float tone(float c) {
        c = Math.min(1, Math.lerp(c, 0.75F, 0.04F));
        float d = 1 - c;
        c = Math.lerp(c, 1 - d * d * d * d, 0.5F);
        return Math.min(1, Math.lerp(c, 0.75F, 0.04F));
    }

    static float side(float x, float y, float z) { return x * x * 0.6F + z * z * 0.8F + (y > 0 ? y * y : y * y * 0.5F); }

    // ---------------------------------------------------------------------------------------------- what is drawn: 4 corners of x y z u v r g b
    static final class Batch { final Tex t; final float alpha; float[] v = new float[4096]; int n; Batch(Tex t, float alpha) { this.t = t; this.alpha = alpha; }
        void put(float... q) { if (n + q.length > v.length) v = Arrays.copyOf(v, v.length * 2); System.arraycopy(q, 0, v, n, q.length); n += q.length; } }

    static final int[][][] SIDES = {      // corners seen from outside, counter-clockwise from the lower left; u v of each follow
        {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}, {{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}}, {{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}},
        {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}}, {{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}}, {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}}};
    static final int[][] LOOKS = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    static final float[][] UV = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};

    boolean opaque(int x, int y, int z) { int i = at(x, y, z); return i >= 0 && solid[i]; }

    /** cut: blocks whose middle is beyond it are left out {axis, limit, +1 or -1}. */
    List<Batch> blocks(State w, List<float[]> cuts) {
        Map<String, Batch> out = new LinkedHashMap<>();
        float[] l = new float[3];
        for (int y = oy; y < oy + ny; y++) for (int z = oz; z < oz + nz; z++) for (int x = ox; x < ox + nx; x++) {
            int c = cell[at(x, y, z)] & 255;
            if (c == 0 || gone(cuts, x + .5F, y + .5F, z + .5F)) continue;
            if (cubes[at(x, y, z)] != 0) continue;
            String[] t = palette.get(c).split("\\|");      // side[|top[|bottom]]; *: lets light through
            for (int s = 0; s < 6; s++) {
                int[] n = LOOKS[s];
                int j = at(x + n[0], y + n[1], z + n[2]);
                if (j >= 0 && cell[j] != 0 && solid[j] && !gone(cuts, x + n[0] + .5F, y + n[1] + .5F, z + n[2] + .5F)) continue;
                String name = s < 4 ? t[0] : s == 4 ? t[Math.min(1, t.length - 1)] : t[t.length - 1];
                boolean own = name.startsWith("~");      // a sheet of the mod: 4 x 4 blocks, each shows the piece of its place
                Batch b = out.computeIfAbsent(name, k -> new Batch(tex(k.replace("*", "").replace("~", "")), k.startsWith("*") ? .999F : 1));
                float[] q = new float[32];
                boolean bare = j >= 0 && solid[j];
                for (int k = 0; k < 4; k++) {
                    int[] p = SIDES[s][k];
                    float ao = 1;
                    if (!bare) {      // the soft corner: three neighbours of each corner, as the game does it
                        int a1 = n[0] != 0 ? 1 : 0, a2 = n[2] != 0 ? 1 : 2;
                        int[] u = new int[3], v = new int[3];
                        u[a1] = p[a1] * 2 - 1; v[a2] = p[a2] * 2 - 1;
                        boolean e1 = opaque(x + n[0] + u[0], y + n[1] + u[1], z + n[2] + u[2]), e2 = opaque(x + n[0] + v[0], y + n[1] + v[1], z + n[2] + v[2]), e3 = e1 && e2 || opaque(x + n[0] + u[0] + v[0], y + n[1] + u[1] + v[1], z + n[2] + u[2] + v[2]);
                        ao = (4 - (e1 ? .8F : 0) - (e2 ? .8F : 0) - (e3 ? .8F : 0)) / 4;
                    }
                    if (bare) map(0, 15, l); else light(w, x + p[0] + n[0] * .5F, y + p[1] + n[1] * .5F, z + p[2] + n[2] * .5F, l);
                    float f = side(n[0], n[1], n[2]) * ao * (bare ? .55F : 1);
                    q[k * 8] = x + p[0]; q[k * 8 + 1] = y + p[1]; q[k * 8 + 2] = z + p[2]; q[k * 8 + 3] = UV[k][0]; q[k * 8 + 4] = UV[k][1];
                    q[k * 8 + 5] = l[0] * f; q[k * 8 + 6] = l[1] * f; q[k * 8 + 7] = l[2] * f;
                    if (!own) continue;
                    float u0 = n[0] != 0 ? z * -n[0] : n[2] != 0 ? x * n[2] : x, v0 = n[1] != 0 ? z * n[1] : -y;
                    u0 = ((u0 % 4) + 4) % 4; v0 = ((v0 % 4) + 4) % 4;
                    q[k * 8 + 3] = (u0 + UV[k][0]) / 4; q[k * 8 + 4] = (v0 + UV[k][1]) / 4;
                    if (gleam && !bare) { gleam(w, x + n[0], y + n[1], z + n[2], x + p[0], y + p[1], z + p[2], n[0], n[1], n[2], ao, l); q[k * 8 + 5] = l[0]; q[k * 8 + 6] = l[1]; q[k * 8 + 7] = l[2]; }
                }
                b.put(q);
            }
        }
        modules(w, out, cuts);
        cubes(w, out, cuts);
        return new ArrayList<>(out.values());
    }

    // ---------------------------------------------------------------------------------------------- the modules, as the game will mesh them
    boolean gleam = true;             // false: the light of the game alone
    static final Map<Kit.Layout, Slices> SLICES = new java.util.concurrent.ConcurrentHashMap<>();
    static Slices slices(Kit.Layout y) {
        return SLICES.computeIfAbsent(y, k -> {
            try { return Slices.of(model(k.kind().name()), Files.readAllBytes(Path.of(DIRS[0], k.kind().name() + ".open")), k); } catch (IOException x) { throw new UncheckedIOException(x); }
        });
    }

    private final Map<State, Map<Long, Gleam>> gleams = new java.util.concurrent.ConcurrentHashMap<>();
    long spent; int corners;
    /** One for each section, as in the game. */
    void gleam(State w, int cx, int cy, int cz, float x, float y, float z, float nx, float ny, float nz, float open, float[] l) {
        long t = System.nanoTime();
        int sx = cx >> 4, sy = cy >> 4, sz = cz >> 4;
        Gleam g = gleams.computeIfAbsent(w, k -> new HashMap<>()).computeIfAbsent((long) (sx & 0xFFFF) << 32 | (long) (sy & 0xFFFF) << 16 | sz & 0xFFFF, k -> new Gleam(place(w), sources(sx * 16 + 8, sy * 16 + 8, sz * 16 + 8, 8)));
        float[] o = new float[5];
        int c0 = at(cx, cy, cz), c1 = at(cx + Math.round(nx), cy + Math.round(ny), cz + Math.round(nz));      // what the game would give a quad of this cell by itself
        g.at(x, y, z, nx, ny, nz, open, Math.max(c0 < 0 ? 0 : w.block[c0], c1 < 0 ? 0 : w.block[c1]), Math.max(c0 < 0 ? 15 : w.sky[c0], c1 < 0 ? 15 : w.sky[c1]), o);
        map(o[3], o[4], l);
        for (int i = 0; i < 3; i++) l[i] *= o[i];
        spent += System.nanoTime() - t; corners++;
    }

    /** All lamps that reach into a box around a place. */
    List<Gleam.Source> sources(float mx, float my, float mz, float half) {
            float burns = scene.has("burns") ? scene.get("burns").getAsFloat() : 1;
            List<Gleam.Source> from = new ArrayList<>();
            for (Object[] m : modules) {
                Kit.Layout y0 = (Kit.Layout) m[1];
                if (y0.kind().power() == 0) continue;
                Slices.Lamp[][] lamps = slices(y0).lamps;
                for (int p = 0; p < lamps.length; p++) for (Slices.Lamp a : lamps[p]) {
                    Gleam.Source s = Gleam.Source.of(a, y0.kind(), (int) m[2] + y0.cells()[p][0], (int) m[3] + y0.cells()[p][1], (int) m[4] + y0.cells()[p][2]).at(burns);
                    float dx = Math.max(0, Math.abs(s.x() - mx) - half), dy = Math.max(0, Math.abs(s.y() - my) - half), dz = Math.max(0, Math.abs(s.z() - mz) - half);
                    if (dx * dx + dy * dy + dz * dz < Gleam.REACH * Gleam.REACH) from.add(s);
                }
            }
            int r = (int) Math.ceil(half) + Gleam.REACH;
            for (int y = (int) my - r; y <= my + r; y++) for (int z = (int) mz - r; z <= mz + r; z++) for (int x = (int) mx - r; x <= mx + r; x++) {
                int i = at(x, y, z);
                if (i < 0 || Cell.what(cubes[i]) != Cell.LAMP) continue;
                int f = Cell.face(cubes[i]), sx = Cell.step(f, 0), sy = Cell.step(f, 1), sz = Cell.step(f, 2);
                if (Cell.hides(field.at(x + sx, y + sy, z + sz))) continue;
                Gleam.Source s = new Gleam.Source(x + .5F + sx * .5F, y + .5F + sy * .5F, z + .5F + sz * .5F, sx, sy, sz, LAMP * (Cell.gap(cubes[i]) == Cell.PLAIN ? 1 : .12F), .93F, .97F, 1F).at(burns);
                float dx = Math.max(0, Math.abs(s.x() - mx) - half), dy = Math.max(0, Math.abs(s.y() - my) - half), dz = Math.max(0, Math.abs(s.z() - mz) - half);
                if (dx * dx + dy * dy + dz * dz < Gleam.REACH * Gleam.REACH) from.add(s);
            }
            for (JsonElement e : scene.getAsJsonArray("things")) if (e.getAsJsonObject().has("lamp")) from.addAll(lamps(e.getAsJsonObject()));
            return from;
    }

    Gleam.Place place(State w) {
        return new Gleam.Place() {
            public int shut(int a, int b, int c) { int i = at(a, b, c); return i < 0 ? 0 : w.shut[i] ? Kit.ALL : sides[i]; }
            public int block(int a, int b, int c) { int i = at(a, b, c); return i < 0 ? 0 : w.block[i]; }
            public int sky(int a, int b, int c) { int i = at(a, b, c); return i < 0 ? 15 : w.sky[i]; }
        };
    }

    /** The lamps of a thing where it stands: they light what stands near it. */
    List<Gleam.Source> lamps(JsonObject o) {
        ArmsModel m = model(o.get("m").getAsString());
        float[] p = nums(o.get("at"));
        float s = (o.has("size") ? o.get("size").getAsFloat() : 1) * (m.data.containsKey("size") ? m.data.get("size")[0] : 1) / 16;
        Matrix4f base = new Matrix4f().translate(p[0], p[1], p[2]).rotateY(Math.toRadians(o.has("yaw") ? o.get("yaw").getAsFloat() : 0)).scale(s);
        Matrix4f[] rest = new Matrix4f[m.parts.size()];
        m.pose(Hull.still(), rest);
        List<Gleam.Source> out = new ArrayList<>();
        float[] n = nums(o.get("lamp"));      // how bright, red green blue
        for (ArmsModel.Part q : m.parts) for (int k = 0; k < q.faces.length; k++) if ((q.flags[k] & ArmsModel.GLOW) != 0) {
            float[] f = q.faces[k];
            Matrix4f t = new Matrix4f(base).mul(rest[q.index]);
            Vector3f a = t.transformPosition(new Vector3f(f[0], f[1], f[2])), b = t.transformPosition(new Vector3f(f[5], f[6], f[7])), c = t.transformPosition(new Vector3f(f[10], f[11], f[12])), d = t.transformPosition(new Vector3f(f[15], f[16], f[17]));
            Vector3f v = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
            float size = v.length();
            if (size < .05F) continue;
            v.div(size); a.add(b).add(c).add(d).mul(.25F);
            out.add(new Gleam.Source(a.x, a.y, a.z, v.x, v.y, v.z, n[0] * size, n[1], n[2], n[3]));
        }
        return out;
    }
    private final Map<String, Gleam.Probe> probes = new java.util.concurrent.ConcurrentHashMap<>();
    Gleam.Probe probe(State w, float x, float y, float z) {
        return probes.computeIfAbsent(w.on + "/" + Math.round(x * 4) + "/" + Math.round(y * 4) + "/" + Math.round(z * 4), k -> {
            List<Gleam.Source> from = sources(x, y + 1, z, 1);
            return new Gleam(place(w), from).probe(x, y + .25F, z, 2, 5);
        });
    }

    /** What the screen shows of it. */
    void seen(Gleam.Probe p, float y, float nx, float ny, float nz, float[] l) {
        float[] m = new float[3];
        map(p.level, p.sky, m);
        p.at(y, nx, ny, nz, l);
        for (int i = 0; i < 3; i++) l[i] *= m[i];
    }
    /** In the middle of a block, as the game asks for units. */
    Gleam.Probe spot(State w, int x, int y, int z) {
        return probes.computeIfAbsent(w.on + "/cell/" + x + "/" + y + "/" + z, k -> new Gleam(place(w), sources(x + .5F, y + .5F, z + .5F, 1)).probe(x + .5F, y + .5F, z + .5F, 0, 1));
    }

    /** The blocks of the fourth base, as their mesh is made in the game. */
    void cubes(State w, Map<String, Batch> out, List<float[]> cuts) {
        Field seen = cuts.isEmpty() ? field : (x, y, z) -> gone(cuts, x + .5F, y + .5F, z + .5F) ? Cell.AIR : field.at(x, y, z);
        int[] n = new int[1], at = new int[3];
        float[] l = new float[3];
        Skin skin = new Skin(seen, f -> {
            n[0]++;
            int[] d = {f.side() == 5 ? 1 : f.side() == 4 ? -1 : 0, f.side() == 1 ? 1 : f.side() == 0 ? -1 : 0, f.side() == 3 ? 1 : f.side() == 2 ? -1 : 0};
            Batch b = out.computeIfAbsent(CUBE + (f.what() == Face.CLEAR ? "|glass" : ""), k -> new Batch(tex(CUBE), f.what() == Face.CLEAR ? .28F : 1));
            float[] q = new float[32];
            for (int k = 0; k < 4; k++) {
                corner(w, f, k, q);
                if (f.what() == Face.LIT) { q[k * 8 + 5] = q[k * 8 + 6] = q[k * 8 + 7] = 1; continue; }
                gleam(w, at[0], at[1], at[2], q[k * 8], q[k * 8 + 1], q[k * 8 + 2], d[0], d[1], d[2], Math.min(1, f.open()[k]), l);
                for (int i = 0; i < 3; i++) q[k * 8 + 5 + i] = Math.max(l[i], f.open()[k] - 1);
            }
            b.put(q);
        });
        for (int y = oy; y < oy + ny; y++) for (int z = oz; z < oz + nz; z++) for (int x = ox; x < ox + nx; x++) {
            if (cubes[at(x, y, z)] == 0 || gone(cuts, x + .5F, y + .5F, z + .5F)) continue;
            at[0] = x; at[1] = y; at[2] = z;
            skin.draw(x, y, z);
        }
        if (n[0] > 0) System.out.println(n[0] + " faces of cubes");
    }

    private static void corner(State w, Face f, int k, float[] q) {
        for (int i = 0; i < 3; i++) q[k * 8 + i] = f.p()[k * 3 + i];
        q[k * 8 + 3] = f.uv()[k * 2]; q[k * 8 + 4] = f.uv()[k * 2 + 1];
    }

    /** What moves: lit by the cell it is in, as a renderer does it. */
    /** 0.1.11.492: where a face was when it was a part of a wall, and how much of the light it had there it has still: what WallLight does in the game. */
    record Rest(Face at, float share) { }

    private final Map<State, Map<Face, float[]>> fronts = new java.util.concurrent.ConcurrentHashMap<>();
    private synchronized float[] front(State w, Face f) {
        return fronts.computeIfAbsent(w, k -> new java.util.IdentityHashMap<>()).computeIfAbsent(f, k -> {
            int nx = f.side() == 5 ? 1 : f.side() == 4 ? -1 : 0, ny = f.side() == 1 ? 1 : f.side() == 0 ? -1 : 0, nz = f.side() == 3 ? 1 : f.side() == 2 ? -1 : 0;
            float[] l = new float[3], all = new float[12];
            for (int c = 0; c < 4; c++) {
                gleam(w, (int) Math.floor(f.mid(0) - nx * .3F), (int) Math.floor(f.mid(1) - ny * .3F), (int) Math.floor(f.mid(2) - nz * .3F), f.p()[c * 3], f.p()[c * 3 + 1], f.p()[c * 3 + 2], nx, ny, nz, Math.min(1, f.open()[c]), l);
                for (int i = 0; i < 3; i++) all[c * 3 + i] = Math.max(l[i], f.open()[c] - 1);
            }
            return all;
        });
    }

    void live(State w, List<Face> faces, Map<Face, Rest> rests, List<Batch> out, List<Batch> clear) {
        if (faces == null || faces.isEmpty()) return;
        Batch b = new Batch(tex(CUBE), 1), g = new Batch(tex(CUBE), .28F);
        float[] l = new float[3];
        for (Face f : faces) {
            float[] q = new float[32], p = f.p();
            float ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[9] - p[0], by = p[10] - p[1], bz = p[11] - p[2];
            float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx, s = (float) Math.sqrt(x * x + y * y + z * z);
            if (s < 1e-9F) continue;
            x /= s; y /= s; z /= s;
            float mx = f.mid(0) + x * .3F, my = f.mid(1) + y * .3F, mz = f.mid(2) + z * .3F;
            int i = at((int) Math.floor(mx), (int) Math.floor(my), (int) Math.floor(mz));
            boolean in = i >= 0 && w.shut[i];
            Rest rest = rests == null ? null : rests.get(f);
            float[] wall = rest == null || rest.share <= 0 ? null : front(w, rest.at);
            Gleam.Probe probe = in ? null : spot(w, (int) Math.floor(mx), (int) Math.floor(my), (int) Math.floor(mz));
            for (int k = 0; k < 4; k++) {
                corner(w, f, k, q);
                if (f.what() == Face.LIT) { q[k * 8 + 5] = q[k * 8 + 6] = q[k * 8 + 7] = 1; continue; }
                if (in) l[0] = l[1] = l[2] = .16F * side(x, y, z); else seen(probe, q[k * 8 + 1], x, y, z, l);
                for (int j = 0; j < 3; j++) q[k * 8 + 5 + j] = Math.max(l[j] * (.55F + .45F * Math.min(1, f.open()[k])), f.open()[k] - 1);
                if (wall != null) for (int j = 0; j < 3; j++) q[k * 8 + 5 + j] += (wall[k * 3 + j] - q[k * 8 + 5 + j]) * rest.share;
            }
            (f.what() == Face.CLEAR ? g : b).put(q);
        }
        out.add(b);
        if (g.n > 0) clear.add(g);
    }

    void modules(State w, Map<String, Batch> out, List<float[]> cuts) {
        float[] l = new float[3], o = new float[5];
        for (Object[] m : modules) {
            Kit.Layout y = (Kit.Layout) m[1];
            Slices s = slices(y);
            for (int p = 0; p < s.parts.length; p++) {
                int cx = (int) m[2] + y.cells()[p][0], cy = (int) m[3] + y.cells()[p][1], cz = (int) m[4] + y.cells()[p][2];
                if (gone(cuts, cx + .5F, cy + .5F, cz + .5F)) continue;
                for (Slices.Face f : s.parts[p]) {
                    Batch b = out.computeIfAbsent(y.kind().name() + (f.glass() ? "|glass" : ""), k -> new Batch(tex(y.kind().name()), f.glass() ? .42F : 1));
                    float[] q = new float[32];
                    for (int k = 0; k < 4; k++) {
                        float x0 = cx + f.v()[k * 6], y0 = cy + f.v()[k * 6 + 1], z0 = cz + f.v()[k * 6 + 2], a = f.v()[k * 6 + 5];
                        q[k * 8] = x0; q[k * 8 + 1] = y0; q[k * 8 + 2] = z0; q[k * 8 + 3] = f.v()[k * 6 + 3]; q[k * 8 + 4] = f.v()[k * 6 + 4];
                        if (f.glow()) { Gleam.lamp(y.kind().colour(), o); float burn = scene.has("burns") ? com.miophas.singularity_iteration.common.bastion.view.Lamps.face(scene.get("burns").getAsFloat()) : 1; l[0] = o[0] * burn; l[1] = o[1] * burn; l[2] = o[2] * burn; }
                        else if (gleam) gleam(w, cx, cy, cz, x0, y0, z0, f.nx(), f.ny(), f.nz(), a, l);
                        else { light(w, x0 + f.nx() * .5F, y0 + f.ny() * .5F, z0 + f.nz() * .5F, l); float e = side(f.nx(), f.ny(), f.nz()); for (int i = 0; i < 3; i++) l[i] *= e; }
                        for (int i = 0; i < 3; i++) q[k * 8 + 5 + i] = l[i];
                    }
                    b.put(q);
                }
            }
        }
    }

    static boolean gone(List<float[]> cuts, float x, float y, float z) {
        for (float[] c : cuts) { float v = c[0] == 0 ? x : c[0] == 1 ? y : z; if ((v - c[1]) * c[2] > 0) return true; }
        return false;
    }

    /** The bones of a body: {bone: [pitch yaw roll in degrees]}, 'root': [x y z]. What is worn goes with them. */
    static Matrix4f[] body(JsonObject o) {
        Matrix4f[] b = new Matrix4f[Bone.ALL.length];
        for (Bone e : Bone.ALL) {
            String n = e.name().toLowerCase(Locale.ROOT);
            Matrix4f m = e.parent == null ? new Matrix4f() : new Matrix4f(b[e.parent.ordinal()]);
            if (e.parent == null && o.has("root")) { float[] v = nums(o.get("root")); m.translate(v[0], v[1], v[2]); }
            if (o.has(n)) { float[] v = nums(o.get(n)); m.translate(e.pivot).rotateYXZ(Math.toRadians(v[1]), Math.toRadians(v[0]), Math.toRadians(v[2])).translate(-e.pivot.x, -e.pivot.y, -e.pivot.z); }
            b[e.ordinal()] = m;
        }
        return b;
    }

    /** A thing of components. pose: what each does on top of its place, {part: [move x y z, turn x y z in degrees]} about its pivot. */
    void thing(State q0, float[] level, float[][] rims, JsonObject o, List<Batch> out, List<Batch> clear, List<float[]> cuts) {
        ArmsModel m = model(o.get("m").getAsString());
        float[] p = nums(o.get("at"));
        if (gone(cuts, p[0], p[1] + (o.has("free") ? 0 : .5F), p[2])) return;
        float s = o.has("size") ? o.get("size").getAsFloat() : 1;
        Matrix4f base = new Matrix4f().translate(p[0], p[1], p[2]);
        if (o.has("turn")) { float[] t = nums(o.get("turn")); base.rotateYXZ(Math.toRadians(t[1]), Math.toRadians(t[0]), Math.toRadians(t[2])); }
        else if (o.has("yaw")) base.rotateY(Math.toRadians(o.get("yaw").getAsFloat()));
        if (o.has("mat")) base.set(nums(o.get("mat")));      // all of it, pixels to blocks
        else base.scale(s * (m.data.containsKey("size") ? m.data.get("size")[0] : 1) / 16);      // a large model is written smaller and says so
        if (o.has("mid")) { float[] t = nums(o.get("mid")); base.translate(-t[0], -t[1], -t[2]); }
        float[] ch = Hull.still();
        ch[Gear.ENERGY.ordinal()] = ch[Gear.READY.ordinal()] = ch[Gear.POWER.ordinal()] = 1;
        JsonObject pose = o.has("pose") ? o.getAsJsonObject("pose") : new JsonObject();
        for (var e : pose.entrySet()) if (e.getKey().equals(e.getKey().toUpperCase())) ch[Gear.of(e.getKey()).ordinal()] = e.getValue().getAsFloat();
        Set<String> drop = o.has("drop") ? Set.of(o.get("drop").getAsString().split(",")) : Set.of(), only = o.has("only") ? Set.of(o.get("only").getAsString().split(",")) : null;
        float glow = o.has("glow") ? o.get("glow").getAsFloat() : 1;
        Matrix4f[] bones = o.has("body") ? body(o.getAsJsonObject("body")) : null;
        Matrix4f[] at = new Matrix4f[m.parts.size()];
        Batch b = new Batch(tex(m.name), 1), g = new Batch(tex(m.name), .42F);
        Vector3f w = new Vector3f(), n = new Vector3f();
        float[] l = new float[3];
        boolean[] off = new boolean[at.length];
        float by = level != null && o.has("g") && o.get("g").getAsInt() < level.length ? level[o.get("g").getAsInt()] : 1;      // the lamps of its part of the hall
        float wash = (o.has("wash") ? o.get("wash").getAsFloat() : 1) * by;
        if (!o.has("glow")) glow = by;
        float[][] own = wash > 0 ? baked(m) : null;       // its own lamps, worked out when the model is baked
        if (o.has("rim")) rims = new float[0][];      // it makes the light itself
        else if (!o.has("shade")) rims = Arrays.stream(rims).filter(r -> r[5] > 0).toArray(float[][]::new);      // a negative one is a shadow: only for what lies under it
        float[] key = o.has("key") ? nums(o.get("key")) : null;      // display light: a base, then directions (they turn with the thing) and strengths
        if (key != null) for (int i = 1; i + 3 < key.length; i += 4) { n.set(key[i], key[i + 1], key[i + 2]).normalize().rotateY(Math.toRadians(o.has("light") ? o.get("light").getAsFloat() : o.has("yaw") ? o.get("yaw").getAsFloat() : 0)); key[i] = n.x; key[i + 1] = n.y; key[i + 2] = n.z; }
        if (key != null) for (int i = 0; i < key.length; i += i == 0 ? 4 : 4) key[i] *= by;
        int no = -1;
        Gleam.Probe probe = gleam && (!modules.isEmpty() || cubes.length > 0) && key == null && !o.has("bare") ? probe(q0, p[0], p[1], p[2]) : null;
        for (ArmsModel.Part q : m.parts) {
            Matrix4f t = ArmsModel.local(q, ch, new Matrix4f());
            if (pose.has(q.name)) {
                float[] d = nums(pose.get(q.name));
                Matrix4f e = new Matrix4f().translate(d[0], d[1], d[2]);
                if (d.length == 7) e.translate(q.pivot).rotate(Math.toRadians(d[3]), new Vector3f(d[4], d[5], d[6]).normalize()).translate(-q.pivot.x, -q.pivot.y, -q.pivot.z);      // degrees, axis
                else if (d.length > 3) e.translate(q.pivot).rotateYXZ(Math.toRadians(d[4]), Math.toRadians(d[3]), Math.toRadians(d[5])).translate(-q.pivot.x, -q.pivot.y, -q.pivot.z);
                t = e.mul(t);
            }
            at[q.index] = q.parent < 0 ? (bones == null || Bone.of(q.bone) == null ? new Matrix4f(base) : new Matrix4f(base).mul(bones[Bone.of(q.bone).ordinal()])).mul(t) : new Matrix4f(at[q.parent]).mul(t);
            off[q.index] = drop.contains(q.name) || drop.contains(q.bone) || q.parent >= 0 && off[q.parent];
            if (off[q.index] || only != null && !only.contains(q.name) && !only.contains(q.bone)) continue;
            boolean glass = q.kind.equals("glass");
            for (int k = 0; k < q.faces.length; k++) {
                float[] f = q.faces[k];
                no = first(m, q.index) + k;
                at[q.index].transformDirection(f[20], f[21], f[22], n).normalize();
                float[] v = new float[32];
                boolean lit = (q.flags[k] & ArmsModel.GLOW) != 0;
                for (int c = 0; c < 4; c++) {
                    at[q.index].transformPosition(f[c * 5], f[c * 5 + 1], f[c * 5 + 2], w);
                    light(q0, w.x + n.x * .3F, w.y + n.y * .3F, w.z + n.z * .3F, l);
                    float e = side(n.x, n.y, n.z);
                    v[c * 8] = w.x; v[c * 8 + 1] = w.y; v[c * 8 + 2] = w.z; v[c * 8 + 3] = f[c * 5 + 3]; v[c * 8 + 4] = f[c * 5 + 4];
                    if (key != null) {
                        float a = key[0] * (.72F + .28F * n.y);
                        for (int i = 1; i + 3 < key.length; i += 4) a += Math.max(0, n.x * key[i] + n.y * key[i + 1] + n.z * key[i + 2]) * key[i + 3];
                        for (int i = 0; i < 3; i++) v[c * 8 + 5 + i] = lit ? Math.max(glow, a * .5F) : Math.min(1, a);
                        if (!lit) rim(rims, w, n, v, c * 8 + 5);
                        continue;
                    }
                    if (o.has("fixed") && gleam) {      // it rests: each corner for itself
                        gleam(q0, (int) Math.floor(w.x + n.x * .1F), (int) Math.floor(w.y + n.y * .1F), (int) Math.floor(w.z + n.z * .1F), w.x, w.y, w.z, n.x, n.y, n.z, 1, l);
                        for (int i = 0; i < 3; i++) v[c * 8 + 5 + i] = lit ? Math.max(glow, l[i]) : l[i];
                        continue;
                    }
                    if (probe != null) {
                        seen(probe, w.y, n.x, n.y, n.z, l);
                        for (int i = 0; i < 3; i++) v[c * 8 + 5 + i] = lit ? Math.max(glow, l[i]) : l[i];
                        continue;
                    }
                    float a = own == null ? 0 : own[no][c] * Math.min(1, wash);
                    for (int i = 0; i < 3; i++) v[c * 8 + 5 + i] = lit ? Math.max(glow, l[i] * e * .5F) : own == null ? l[i] * e : l[i] * e * (1 - Math.min(1, wash)) + a * (wash > 1 ? Math.min(1 / Math.max(a, .01F), wash) : 1);
                    if (!lit) rim(rims, w, n, v, c * 8 + 5);
                }
                (glass ? g : b).put(v);
            }
        }
        out.add(b);
        if (g.n > 0) clear.add(g);
    }

    /** Rings of light that move, lying flat: {middle x y z, radius, how far, how strong, colour}. */
    static void rim(float[][] rims, Vector3f at, Vector3f n, float[] v, int i) {
        for (float[] r : rims) {
            float x = at.x - r[0], z = at.z - r[2], q = Math.max(1e-4F, (float) Math.sqrt(x * x + z * z));
            float dx = r[0] + x / q * r[3] - at.x, dy = r[1] - at.y, dz = r[2] + z / q * r[3] - at.z, len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len >= r[4]) continue;
            float near = 1 - len / r[4], a = r[5] * near * near * (len < .02F ? 1 : Math.max(0, .12F + .88F * (n.x * dx + n.y * dy + n.z * dz) / len));
            for (int k = 0; k < 3; k++) v[i + k] = Math.max(v[i + k] * .12F, Math.min(1.15F, v[i + k] + a * r[6 + k]));
        }
    }

    /** A block model of the mod: {picture: [12 places, 8 uv, normal, glow]}. */
    void machine(State w, JsonArray o, List<Batch> out, List<float[]> cuts) {
        float x = o.get(1).getAsFloat(), y = o.get(2).getAsFloat(), z = o.get(3).getAsFloat();
        if (gone(cuts, x, y + .5F, z)) return;
        Matrix4f at = new Matrix4f().translate(x, y, z).rotateY(Math.toRadians(o.get(4).getAsFloat())).translate(-.5F, 0, -.5F);
        Vector3f p = new Vector3f(), n = new Vector3f();
        float[] l = new float[3];
        for (var e : scene.getAsJsonObject("meshes").getAsJsonObject(o.get(0).getAsString()).entrySet()) {
            Batch b = new Batch(tex(e.getKey()), 1);
            for (JsonElement f : e.getValue().getAsJsonArray()) {
                float[] v = nums(f), q = new float[32];
                at.transformDirection(v[20], v[21], v[22], n).normalize();
                for (int i = 0; i < 4; i++) {
                    int k = (3 - i) * 8;
                    at.transformPosition(v[i * 3], v[i * 3 + 1], v[i * 3 + 2], p);
                    light(w, p.x + n.x * .5F, p.y + n.y * .5F, p.z + n.z * .5F, l);
                    float s = side(n.x, n.y, n.z);
                    q[k] = p.x; q[k + 1] = p.y; q[k + 2] = p.z; q[k + 3] = v[12 + i * 2]; q[k + 4] = v[13 + i * 2];
                    for (int j = 0; j < 3; j++) q[k + 5 + j] = v[23] > 0 ? 1 : l[j] * s;
                }
                b.put(q);
            }
            out.add(b);
        }
    }

    static int first(ArmsModel m, int part) { int n = 0; for (ArmsModel.Part p : m.parts) { if (p.index == part) return n; n += p.faces.length; } return n; }

    /** What the lamps of a module do to its own sheets: one number for each corner, as a model loader writes it into the corners of its quads. */
    static final Map<String, float[][]> BAKED = new java.util.concurrent.ConcurrentHashMap<>();
    static final float[][] NONE = {};
    static float[][] baked(ArmsModel m) {
        float[][] b = BAKED.computeIfAbsent(m.name, k -> {
            Path f = Path.of("build/bastion/assets", k + ".json");
            if (!Files.exists(f)) return NONE;
            JsonObject d;
            try { d = JsonParser.parseReader(Files.newBufferedReader(f)).getAsJsonObject(); } catch (IOException x) { throw new UncheckedIOException(x); }
            if (!d.has("wash")) return NONE;
            float[] w = nums(d.get("wash"));      // base, then lamps: from x y z to x y z, how far, how strong
            List<float[]> out = new ArrayList<>();
            for (ArmsModel.Part p : m.parts) for (float[] q : p.faces) {
                float[] c = new float[4];
                float nx = q[20], ny = q[21], nz = q[22];
                for (int i = 0; i < 4; i++) {
                    float x = q[i * 5], y = q[i * 5 + 1], z = q[i * 5 + 2], a = w[0] * (.80F + .20F * ny + .08F * Math.abs(nz));
                    for (int j = 1; j + 7 < w.length; j += 8) {
                        float ux = w[j + 3] - w[j], uy = w[j + 4] - w[j + 1], uz = w[j + 5] - w[j + 2], l2 = ux * ux + uy * uy + uz * uz;
                        float t = l2 < 1e-6F ? 0 : Math.max(0, Math.min(1, ((x - w[j]) * ux + (y - w[j + 1]) * uy + (z - w[j + 2]) * uz) / l2));
                        float dx = w[j] + ux * t - x, dy = w[j + 1] + uy * t - y, dz = w[j + 2] + uz * t - z, len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                        float face = len < .5F ? 1 : Math.max(0, .15F + .85F * (nx * dx + ny * dy + nz * dz) / len), near = Math.max(0, 1 - len / w[j + 6]);
                        a += w[j + 7] * face * near * near * (3 - 2 * near);
                    }
                    c[i] = Math.min(1, a);
                }
                out.add(c);
            }
            return out.toArray(new float[0][]);
        });
        return b == NONE ? null : b;
    }

    /** Light that is added: quads of a place and a strength for each corner. */
    static Batch sheets(JsonObject... from) {
        Batch b = new Batch(WHITE, -1);
        for (JsonObject o : from) if (o.has("glows")) for (JsonElement e : o.getAsJsonArray("glows")) {
            float[] g = nums(e);      // 4 x (x y z), a colour, 4 strengths
            float[] v = new float[32], w = new float[32];
            for (int i = 0; i < 4; i++) for (int k = 0; k < 2; k++) {
                float[] t = k == 0 ? v : w;
                int c = (k == 0 ? i : 3 - i) * 8;
                System.arraycopy(g, i * 3, t, c, 3);
                for (int j = 0; j < 3; j++) t[c + 5 + j] = g[12 + j] * (g.length > 15 ? g[15 + i] : 1);
            }
            b.put(v); b.put(w);
        }
        return b;
    }
    static final Tex WHITE = new Tex(1, 1, new int[]{-1});

    static float[] nums(JsonElement e) { JsonArray a = e.getAsJsonArray(); float[] f = new float[a.size()]; for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat(); return f; }

    // ---------------------------------------------------------------------------------------------- the picture
    static Matrix4f both(JsonObject cam, float asp) {
        float[] e = nums(cam.get("eye")), a = nums(cam.get("at"));
        float fov = cam.has("fov") ? cam.get("fov").getAsFloat() : 70, size = cam.has("size") ? cam.get("size").getAsFloat() : 0;
        Matrix4f m = size > 0 ? new Matrix4f().ortho(-size * asp, size * asp, -size, size, .05F, 400) : new Matrix4f().perspective(Math.toRadians(fov), asp, .05F, 400);
        return m.mul(new Matrix4f().lookAt(new Vector3f(e[0], e[1], e[2]), new Vector3f(a[0], a[1], a[2]), new Vector3f(0, 1, 0)));
    }

    static final class Shot {
        final int W, H;
        final float[] z, r, g, b;
        final Matrix4f both = new Matrix4f();
        final boolean wide;
        final List<Tri> tris = new ArrayList<>();
        record Tri(float[] v, Tex t, float alpha) { }      // 3 corners of sx sy z/w 1/w u/w v/w r/w g/w b/w

        Shot(int W, int H, JsonObject cam, boolean wide) {
            this.W = W; this.H = H; this.wide = wide;
            z = new float[W * H]; r = new float[W * H]; g = new float[W * H]; b = new float[W * H];
            both.set(both(cam, W / (float) H));
        }

        void back(int top, int low) {
            for (int y = 0; y < H; y++) { float k = y / (float) (H - 1); for (int x = 0; x < W; x++) { int i = y * W + x; z[i] = Float.MAX_VALUE;
                r[i] = Math.lerp(top >> 16 & 255, low >> 16 & 255, k) / 255; g[i] = Math.lerp(top >> 8 & 255, low >> 8 & 255, k) / 255; b[i] = Math.lerp(top & 255, low & 255, k) / 255; } }
        }

        void add(Batch a) {
            Vector4f c = new Vector4f();
            float[][] in = new float[4][10];
            for (int q = 0; q < a.n; q += 32) {
                int ins = 0, l = 0, rr = 0, u = 0, d = 0;
                for (int k = 0; k < 4; k++) {
                    int o = q + k * 8;
                    both.transform(a.v[o], a.v[o + 1], a.v[o + 2], 1, c);
                    float[] p = in[k];
                    p[0] = c.x; p[1] = c.y; p[2] = c.z; p[3] = c.w;
                    System.arraycopy(a.v, o + 3, p, 4, 5);
                    if (c.w > .05F) ins++;
                    if (c.x < -c.w) l++; if (c.x > c.w) rr++; if (c.y < -c.w) u++; if (c.y > c.w) d++;
                }
                if (ins == 0 || l == 4 || rr == 4 || u == 4 || d == 4) continue;
                tri(in[0], in[1], in[2], a); tri(in[0], in[2], in[3], a);
            }
        }

        private void tri(float[] p, float[] q, float[] s, Batch a) {
            if (p[3] > .05F && q[3] > .05F && s[3] > .05F) { emit(p, q, s, a); return; }
            float[][] in = {p, q, s};
            List<float[]> o = new ArrayList<>();
            for (int k = 0; k < 3; k++) {
                float[] e = in[k], f = in[(k + 1) % 3];
                if (e[3] > .05F) o.add(e);
                if (e[3] > .05F != f[3] > .05F) { float t = (.05F - e[3]) / (f[3] - e[3]); float[] n = new float[10]; for (int j = 0; j < 10; j++) n[j] = e[j] + (f[j] - e[j]) * t; o.add(n); }
            }
            for (int k = 1; k + 1 < o.size(); k++) emit(o.get(0), o.get(k), o.get(k + 1), a);
        }

        private void emit(float[] p, float[] q, float[] s, Batch a) {
            float[] v = new float[27];
            int o = 0;
            for (float[] e : new float[][]{p, q, s}) { float i = 1 / e[3]; v[o] = (e[0] * i + 1) * W / 2; v[o + 1] = (1 - e[1] * i) * H / 2; v[o + 2] = e[2] * i; v[o + 3] = i; for (int k = 0; k < 5; k++) v[o + 4 + k] = e[4 + k] * i; o += 9; }
            if ((v[9] - v[0]) * (v[19] - v[1]) - (v[18] - v[0]) * (v[10] - v[1]) >= 0) return;      // its back
            tris.add(new Tri(v, a.t, a.alpha));
        }

        void draw() {
            int n = wide ? java.lang.Runtime.getRuntime().availableProcessors() : 1;
            IntStream s = IntStream.range(0, n);
            (wide ? s.parallel() : s).forEach(k -> { for (Tri t : tris) fill(t, H * k / n, H * (k + 1) / n); });
        }

        private void fill(Tri t, int from, int to) {
            float[] v = t.v;
            float x0 = v[0], y0 = v[1], x1 = v[9], y1 = v[10], x2 = v[18], y2 = v[19], det = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
            if (Math.abs(det) < 1e-6F) return;
            int ay = Math.max(from, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), by = Math.min(to - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
            if (ay > by) return;
            int ax = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), bx = Math.min(W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
            float inv = 1 / det, d1 = (y2 - y0) * inv, d2 = -(y1 - y0) * inv;
            for (int y = ay; y <= by; y++) {
                float py = y + .5F, b1 = ((ax + .5F - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) * inv, b2 = ((x1 - x0) * (py - y0) - (ax + .5F - x0) * (y1 - y0)) * inv;
                for (int x = ax, i = y * W + ax; x <= bx; x++, i++, b1 += d1, b2 += d2) {
                    float b0 = 1 - b1 - b2;
                    if (b0 < 0 || b1 < 0 || b2 < 0) continue;
                    float d = b0 * v[2] + b1 * v[11] + b2 * v[20];
                    if (d >= z[i]) continue;
                    float w = 1 / (b0 * v[3] + b1 * v[12] + b2 * v[21]);
                    int c = t.t.at((b0 * v[4] + b1 * v[13] + b2 * v[22]) * w, (b0 * v[5] + b1 * v[14] + b2 * v[23]) * w);
                    if (c >>> 24 < 26) continue;
                    float cr = (c >> 16 & 255) / 255F * (b0 * v[6] + b1 * v[15] + b2 * v[24]) * w, cg = (c >> 8 & 255) / 255F * (b0 * v[7] + b1 * v[16] + b2 * v[25]) * w, cb = (c & 255) / 255F * (b0 * v[8] + b1 * v[17] + b2 * v[26]) * w;
                    if (t.alpha < 0) { r[i] += cr; g[i] += cg; b[i] += cb; continue; }
                    float a = t.alpha >= 1 ? 1 : t.alpha >= .99F ? (c >>> 24) / 255F : t.alpha;
                    if (a >= .99F) { z[i] = d; r[i] = cr; g[i] = cg; b[i] = cb; } else { r[i] += (cr - r[i]) * a; g[i] += (cg - g[i]) * a; b[i] += (cb - b[i]) * a; }
                }
            }
        }

        BufferedImage image(int ss) {
            int w = W / ss, h = H / ss;
            BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            float n = 255F / (ss * ss);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                float cr = 0, cg = 0, cb = 0;
                for (int j = 0; j < ss; j++) for (int i = 0; i < ss; i++) { int k = (y * ss + j) * W + x * ss + i; cr += Math.min(1, r[k]); cg += Math.min(1, g[k]); cb += Math.min(1, b[k]); }
                im.setRGB(x, y, (int) (cr * n) << 16 | (int) (cg * n) << 8 | (int) (cb * n));
            }
            return im;
        }
    }

    // ---------------------------------------------------------------------------------------------- a scene
    final JsonObject scene;
    final Map<Integer, String> taken = new HashMap<>();
    final List<String> clash = new ArrayList<>();
    Hall(JsonObject s) {
        scene = s;
        float[] lo = nums(s.get("lo")), hi = nums(s.get("hi"));
        ox = (int) lo[0]; oy = (int) lo[1]; oz = (int) lo[2]; nx = (int) hi[0] - ox; ny = (int) hi[1] - oy; nz = (int) hi[2] - oz;
        int n = nx * ny * nz;
        cell = new byte[n]; solid = new boolean[n]; cubes = new int[n];
        for (JsonElement e : s.getAsJsonArray("blocks")) {
            JsonArray a = e.getAsJsonArray();
            String k = a.get(6).getAsString();
            if (!palette.contains(k)) palette.add(k);
            int p = palette.indexOf(k);
            for (int y = a.get(1).getAsInt(); y < a.get(4).getAsInt(); y++) for (int z = a.get(2).getAsInt(); z < a.get(5).getAsInt(); z++) for (int x = a.get(0).getAsInt(); x < a.get(3).getAsInt(); x++) {
                int i = at(x, y, z);
                if (i < 0) continue;
                cell[i] = (byte) p; solid[i] = p != 0 && !k.startsWith("*");
            }
        }
        sides = new byte[n];
        if (s.has("cubes")) for (JsonElement e : s.getAsJsonArray("cubes")) {      // [from x y z, to x y z, a Cell]
            float[] a = nums(e);
            for (int y = (int) a[1]; y < a[4]; y++) for (int z = (int) a[2]; z < a[5]; z++) for (int x = (int) a[0]; x < a[3]; x++) {
                int i = at(x, y, z), c = (int) a[6];
                if (i < 0) continue;
                cubes[i] = c; solid[i] = Cell.hides(c);
                if (!palette.contains(CUBE)) palette.add(CUBE);
                cell[i] = (byte) (c == 0 ? 0 : palette.indexOf(CUBE));
            }
        }
        if (s.has("modules")) for (JsonElement e : s.getAsJsonArray("modules")) {      // [name, x, y, z, turn]: x z the lowest corner of its box
            JsonArray a = e.getAsJsonArray();
            Kit.Kind k = Kit.of(a.get(0).getAsString());
            Kit.Layout y = Kit.layout(k, a.get(4).getAsInt());
            Object[] m = {k, y, a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt()};
            modules.add(m);
            for (int p = 0; p < y.cells().length; p++) {
                int i = at((int) m[2] + y.cells()[p][0], (int) m[3] + y.cells()[p][1], (int) m[4] + y.cells()[p][2]);
                if (i < 0) continue;
                if (taken.put(i, k.name()) != null || solid[i]) clash.add(k.name() + " @ " + ((int) m[2] + y.cells()[p][0]) + " " + ((int) m[3] + y.cells()[p][1]) + " " + ((int) m[4] + y.cells()[p][2]) + " with " + (solid[i] ? "a block" : "a module"));
                sides[i] = (byte) y.shut(p);
            }
        }
        if (!clash.isEmpty()) System.out.println(clash.size() + " cells taken twice, e.g. " + clash.subList(0, Math.min(6, clash.size())));
        gleam = !s.has("plain");
        if (s.has("solid")) for (JsonElement e : s.getAsJsonArray("solid")) { float[] c = nums(e); int i = at((int) c[0], (int) c[1], (int) c[2]); if (i >= 0) solid[i] = true; }
        day = s.has("day") ? s.get("day").getAsFloat() : 1;
    }

    BufferedImage shoot(JsonObject f, int w, int h, int ss, boolean wide) { return shoot(f, w, h, ss, wide, null, null, null); }

    /** live: what moves in this picture. */
    BufferedImage shoot(JsonObject f, int w, int h, int ss, boolean wide, List<Face> live, Map<Face, Rest> rests, com.miophas.singularity_iteration.common.bastion.view.Ink units) {
        JsonObject cam = f.getAsJsonObject("cam");
        List<float[]> cuts = new ArrayList<>();
        if (f.has("cut")) for (JsonElement e : f.getAsJsonArray("cut")) cuts.add(nums(e));
        Shot s = new Shot(w * ss, h * ss, cam, wide);
        int top = cam.has("top") ? Integer.parseInt(cam.get("top").getAsString(), 16) : 0x7BA4E8, low = cam.has("low") ? Integer.parseInt(cam.get("low").getAsString(), 16) : 0xC4D8F4;
        s.back(top, low);
        float[] level = f.has("level") ? nums(f.get("level")) : null;
        float[][] rims = f.has("rims") ? f.getAsJsonArray("rims").asList().stream().map(Hall::nums).toArray(float[][]::new) : new float[0][];
        long on = f.has("on") ? f.get("on").getAsLong() : -1;
        State q = states.computeIfAbsent(on, State::new);
        List<Batch> out = q.walls.computeIfAbsent(String.valueOf(f.get("cut")), k -> blocks(q, cuts)), clear = new ArrayList<>();
        for (Batch b : out) if (b.alpha >= 1) s.add(b); else clear.add(b);
        List<Batch> things = new ArrayList<>();
        for (String k : new String[]{"things"}) for (JsonElement e : scene.getAsJsonArray(k)) thing(q, level, rims, e.getAsJsonObject(), things, clear, cuts);
        if (f.has("things")) for (JsonElement e : f.getAsJsonArray("things")) thing(q, level, rims, e.getAsJsonObject(), things, clear, cuts);
        if (scene.has("machines")) for (JsonElement e : scene.getAsJsonArray("machines")) machine(q, e.getAsJsonArray(), things, cuts);
        if (f.has("machines")) for (JsonElement e : f.getAsJsonArray("machines")) machine(q, e.getAsJsonArray(), things, cuts);      // those that change
        if (f.has("gear")) for (JsonElement e : f.getAsJsonArray("gear")) {
            List<JsonObject> more = new ArrayList<>();
            var ink = GearShow.show(e.getAsJsonObject(), more);
            for (JsonObject o : more) thing(q, level, rims, o, things, clear, cuts);
            InkShow.draw(ink, nums(cam.get("eye")), nums(cam.get("at")), cam.has("fov") ? cam.get("fov").getAsFloat() : 70, h, this, q, things, clear);
        }
        if (f.has("held")) for (JsonElement e : f.getAsJsonArray("held")) thing(q, level, rims, GearShow.held(e.getAsJsonObject()), things, clear, cuts);
        if (f.has("parts")) for (JsonElement e : f.getAsJsonArray("parts")) thing(q, level, rims, GearShow.part(e.getAsJsonObject()), things, clear, cuts);
        if (f.has("leaves")) for (JsonElement e : f.getAsJsonArray("leaves")) thing(q, level, rims, GearShow.leaves(e.getAsJsonObject()), things, clear, cuts);
        if (f.has("ink")) for (JsonElement e : f.getAsJsonArray("ink"))
            InkShow.draw(InkShow.read(e.getAsJsonArray()), nums(cam.get("eye")), nums(cam.get("at")), cam.has("fov") ? cam.get("fov").getAsFloat() : 70, h, this, q, things, clear);
        live(q, live, rests, things, clear);
        if (units != null && !units.empty()) InkShow.draw(units, nums(cam.get("eye")), nums(cam.get("at")), cam.has("fov") ? cam.get("fov").getAsFloat() : 70, h, this, q, things, clear);
        for (Batch b : things) s.add(b);
        for (Batch b : clear) s.add(b);
        s.add(sheets(scene, f));
        s.draw();
        JsonObject sight = f.has("sight") ? f.getAsJsonObject("sight") : null;
        float[] eye = nums(cam.get("eye"));
        if (sight != null) {
            float fov = cam.has("fov") ? cam.get("fov").getAsFloat() : 70;
            SightShow.world(s, sight, eye, nums(cam.get("at")), fov);
            s.tris.clear();
            List<Batch> over = new ArrayList<>(), ink = new ArrayList<>();
            if (sight.has("colour")) {      // where they are already: what is as near as what is there counts
                for (JsonElement e : sight.getAsJsonArray("colour")) thing(q, level, rims, e.getAsJsonObject().has("what") ? GearShow.held(e.getAsJsonObject()) : e.getAsJsonObject(), over, over, cuts);
                for (int i = 0; i < s.z.length; i++) s.z[i] += 2e-5F;
                for (Batch b : over) s.add(b);
                s.draw();
                s.tris.clear();
            }
            java.util.Arrays.fill(s.z, Float.MAX_VALUE);
            InkShow.draw(SightShow.ink(sight, eye), eye, nums(cam.get("at")), fov, h, this, q, ink, ink);
            for (Batch b : ink) s.add(b);
            s.draw();
        }
        BufferedImage im = s.image(ss);
        if (sight != null) SightShow.words(im, sight, s, eye);
        if (cam.has("label")) {
            Graphics2D g = im.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(new Font("PingFang SC", Font.PLAIN, Math.max(13, h / 36)));
            String t = cam.get("label").getAsString();
            int pad = h / 60, tw = g.getFontMetrics().stringWidth(t), th = g.getFontMetrics().getHeight();
            g.setColor(new Color(0, 0, 0, 150)); g.fillRect(0, h - th - pad * 2, tw + pad * 4, th + pad * 2);
            g.setColor(Color.WHITE); g.drawString(t, pad * 2, h - pad - g.getFontMetrics().getDescent());
        }
        if (scene.has("note")) {
            Graphics2D g = im.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(new Font("PingFang SC", Font.PLAIN, Math.max(10, h / 56)));
            String t = scene.get("note").getAsString();
            int x = w - g.getFontMetrics().stringWidth(t) - h / 60, y = h - h / 60;
            g.setColor(new Color(0, 0, 0, 150)); g.drawString(t, x + 1, y + 1);
            g.setColor(new Color(255, 255, 255, 170)); g.drawString(t, x, y);
        }
        return im;
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        JAR = new ZipFile(System.getProperty("mc"));
        JsonObject s = JsonParser.parseReader(Files.newBufferedReader(Path.of(a[0]))).getAsJsonObject();
        Path dir = Path.of(a[1]);
        Files.createDirectories(dir);
        Hall hall = new Hall(s);
        int w = s.get("w").getAsInt(), h = s.get("h").getAsInt();
        JsonArray f = s.getAsJsonArray("frames");
        boolean film = s.has("film");
        int ss = s.has("ss") ? s.get("ss").getAsInt() : film ? 2 : 3;
        int lead = s.has("lead") ? s.get("lead").getAsInt() : 0;      // frames before the first one: only for the places of the words
        if (film) SightShow.lay(f, w, h, s.has("rate") ? s.get("rate").getAsInt() : 30);
        IntStream n = IntStream.range(a.length > 2 ? Integer.parseInt(a[2]) : lead, a.length > 3 ? Integer.parseInt(a[3]) : f.size());
        if (s.has("modules")) {
            long t = System.nanoTime();
            State q = hall.states.computeIfAbsent(-1L, k -> hall.new State(k));
            hall.blocks(q, List.of());      // once to warm up, once to look at the clock
            hall.gleams.clear(); hall.spent = 0; hall.corners = 0;
            hall.blocks(q, List.of());
            int sections = hall.gleams.getOrDefault(q, Map.of()).size();
            System.out.printf("%d modules, %d corners in %d sections: %.1f ms, %.2f ms a section%n", hall.modules.size(), hall.corners, sections, hall.spent / 1e6, hall.spent / 1e6 / Math.max(1, sections));
        }
        (film ? n.parallel() : n).forEach(i -> {
            JsonObject o = f.get(i).getAsJsonObject();
            String name = o.has("name") ? o.get("name").getAsString() : String.format("%05d", i);
            try { ImageIO.write(hall.shoot(o, w, h, ss, !film), "png", dir.resolve(name + ".png").toFile()); } catch (IOException x) { throw new UncheckedIOException(x); }
        });
    }
}
