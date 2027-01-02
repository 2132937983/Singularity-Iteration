import com.google.gson.*;
import com.miophas.singularity_iteration.common.bastion.cube.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.*;
import java.util.stream.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * PROJECT BASTION IV: places built of whole blocks, and what moves in them, drawn with the classes of the mod ({@code common/bastion/cube}) by {@link Hall}. A scene is a method of
 * {@link Scenes}. No game is started.
 */
public class Yard {
    public static final String GRASS = "grass_block_side|grass_block_top#91BD59|dirt", STONE = "stone";

    /** Something that moves. phase: as long as it stays the same the blocks stay as they are. */
    interface Show {
        default int phase(float t) { return 0; }
        default void blocks(int phase, Cells c) { }
        void live(float t, Live out);
    }

    interface Cells { void set(int x, int y, int z, UnaryOperator<Integer> cell); }

    static final class Live {
        final List<Face> faces = new ArrayList<>();
        final Map<Face, Hall.Rest> rests = new IdentityHashMap<>();
        /** A plate of a wall: what looked out of it keeps the light it had. */
        void leaf(Leaf l, Opening o, float q) {
            float[] d = new float[3];
            l.at(q, d);
            int n = faces.size();
            add(l.faces(), d[0], d[1], d[2]);
            int side = Cell.side(o.normal(), l.face() > 0);
            for (int i = 0; i < l.faces().size(); i++) if (l.faces().get(i).side() == side) rests.put(faces.get(n + i), new Hall.Rest(l.faces().get(i), 1));
        }
        /** The same for what turns: shut: the same faces where they are in the wall, null where one does not see them. */
        void turn(List<Face> f, List<Face> shut, Matrix4f m, float share) {
            int n = faces.size();
            add(f, m);
            for (int i = 0; i < f.size(); i++) if (shut.get(i) != null) rests.put(faces.get(n + i), new Hall.Rest(shut.get(i), share));
        }
        final JsonArray things = new JsonArray(), held = new JsonArray();
        /** Units and strokes, counted from the corner of the world. */
        final com.miophas.singularity_iteration.common.bastion.view.Ink ink = new com.miophas.singularity_iteration.common.bastion.view.Ink(0, 0, 0);
        void add(List<Face> f, float dx, float dy, float dz) {
            for (Face q : f) { float[] p = q.p().clone(); for (int i = 0; i < 4; i++) { p[i * 3] += dx; p[i * 3 + 1] += dy; p[i * 3 + 2] += dz; } faces.add(new Face(p, q.uv(), q.open(), q.side(), q.what())); }
        }
        void add(List<Face> f, Matrix4f m) {
            Vector3f v = new Vector3f();
            for (Face q : f) { float[] p = q.p().clone(); for (int i = 0; i < 4; i++) { m.transformPosition(v.set(p[i * 3], p[i * 3 + 1], p[i * 3 + 2])); p[i * 3] = v.x; p[i * 3 + 1] = v.y; p[i * 3 + 2] = v.z; } faces.add(new Face(p, q.uv(), q.open(), q.side(), q.what())); }
        }
        JsonObject thing(String m, float x, float y, float z, float yaw) { JsonObject o = new JsonObject(); o.addProperty("m", m); o.add("at", list(x, y, z)); o.addProperty("yaw", yaw); things.add(o); return o; }
        void suit(String kind, float x, float y, float z, float yaw) { JsonObject o = thing("suit_" + kind, x, y, z, yaw); o.addProperty("size", .9375F); o.addProperty("free", 1); }
        void man(float x, float y, float z, float yaw) { JsonObject o = thing("player", x, y, z, yaw); o.addProperty("size", .9375F); o.addProperty("free", 1); }
    }

    static JsonArray list(float... f) { JsonArray a = new JsonArray(); for (float v : f) a.add(v); return a; }

    final int lx, ly, lz, hx, hy, hz;
    int w = 1280, h = 720, ss = 2;
    float day = 1;
    final JsonArray blocks = new JsonArray(), lights = new JsonArray(), things = new JsonArray();
    final int[] cells;
    final List<Show> shows = new ArrayList<>();
    String note;

    Yard(int lx, int ly, int lz, int hx, int hy, int hz) { this.lx = lx; this.ly = ly; this.lz = lz; this.hx = hx; this.hy = hy; this.hz = hz; cells = new int[(hx - lx) * (hy - ly) * (hz - lz)]; }

    private int at(int x, int y, int z) { return x < lx || y < ly || z < lz || x >= hx || y >= hy || z >= hz ? -1 : ((y - ly) * (hz - lz) + z - lz) * (hx - lx) + x - lx; }

    /** A block of somebody else; also takes away what was there. */
    Yard fill(String what, int x0, int y0, int z0, int x1, int y1, int z1) {
        JsonArray a = list(x0, y0, z0, x1, y1, z1); a.add(what); blocks.add(a);
        return cube(0, x0, y0, z0, x1, y1, z1);
    }
    Yard air(int x0, int y0, int z0, int x1, int y1, int z1) { return fill("air", x0, y0, z0, x1, y1, z1); }
    Yard cube(int cell, int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) { int i = at(x, y, z); if (i >= 0) cells[i] = cell; } return this; }
    Yard cube(int cell, int x, int y, int z) { return cube(cell, x, y, z, x + 1, y + 1, z + 1); }
    Yard light(int x, int y, int z, int v) { lights.add(list(x + .5F, y + .5F, z + .5F, v)); return this; }
    Yard thing(String m, float x, float y, float z, float yaw) { JsonObject o = new JsonObject(); o.addProperty("m", m); o.add("at", list(x, y, z)); o.addProperty("yaw", yaw); things.add(o); return this; }
    Yard suit(String kind, float x, float y, float z, float yaw) { thing("suit_" + kind, x, y, z, yaw); JsonObject o = things.get(things.size() - 1).getAsJsonObject(); o.addProperty("size", .9375F); o.addProperty("free", 1); return this; }
    Yard man(float x, float y, float z, float yaw) { thing("player", x, y, z, yaw); JsonObject o = things.get(things.size() - 1).getAsJsonObject(); o.addProperty("size", .9375F); o.addProperty("free", 1); return this; }
    Yard show(Show s) { shows.add(s); return this; }

    /** What stands there, for the classes of the mod. */
    final Field field = this::cell;
    private int cell(int x, int y, int z) { int i = at(x, y, z); return i < 0 ? Cell.AIR : cells[i]; }

    // ------------------------------------------------------------------------------------------ an opening
    /** Makes an opening of these blocks. when: how far it is at a time, 0 to 1. */
    Opening opening(int x, int y, int z, int normal, int axis, int wide, int high, DoubleUnaryOperator when) {
        Opening o = Opening.plan(field, x, y, z, normal, axis, wide, high);
        if (o == null) throw new IllegalStateException("no room for an opening at " + x + " " + y + " " + z + ", lacks " + Opening.lacks(field, x, y, z, normal, axis, wide, high));
        gap(o, Cell.SHUT, (a, b, c, f) -> { int i = at(a, b, c); cells[i] = f.apply(cells[i]); });
        List<Leaf>[] leaves = new List[1];
        show(new Show() {
            @Override public int phase(float t) { double q = when.applyAsDouble(t); return q <= 0 ? 0 : 1; }
            @Override public void blocks(int phase, Cells c) { if (phase > 0) gap(o, Cell.OPEN, c); }
            @Override public void live(float t, Live out) {
                float q = (float) when.applyAsDouble(t);
                if (q <= 0) return;
                synchronized (leaves) { if (leaves[0] == null) leaves[0] = Leaf.of(field, o); }
                for (Leaf l : leaves[0]) out.leaf(l, o, q);
            }
        });
        return o;
    }

    /** A building: all its openings are shut first; then those a place is given for move. when: by the place of a drive in the plan. */
    Map<Opening, int[]> works(Works.Plan p, int x, int y, int z) {
        for (int j = 0; j < p.high(); j++) for (int k = 0; k < p.deep(); k++) for (int i = 0; i < p.wide(); i++) if (!p.keeps(i, j, k)) { if (p.at(i, j, k) == 0) air(x + i, y + j, z + k, x + i + 1, y + j + 1, z + k + 1); else cube(p.at(i, j, k), x + i, y + j, z + k); }
        Map<Opening, int[]> out = new LinkedHashMap<>();
        for (int[] d : Works.find(p, Cell.DRIVE)) {
            Finder f = Finder.of(field, x + d[0], y + d[1], z + d[2]);
            if (f.opening() == null) throw new IllegalStateException(p.id() + ": " + f.why() + " at " + Arrays.toString(d));
            if (out.keySet().stream().anyMatch(o -> o.x() == f.opening().x() && o.y() == f.opening().y() && o.z() == f.opening().z())) continue;
            gap(f.opening(), Cell.SHUT, (a, b, c, g) -> { int i = at(a, b, c); cells[i] = g.apply(cells[i]); });
            out.put(f.opening(), d);
        }
        return out;
    }

    /** One of them moves. */
    void moves(Opening o, DoubleUnaryOperator when) { Opening n = Opening.of(field, o.x(), o.y(), o.z()); if (n == null) throw new IllegalStateException("no room any more: " + o); opening(n.x(), n.y(), n.z(), n.normal(), n.axis(), n.wide(), n.high(), when); }

    /** A floor that travels up and down with what stands on it: lower and upper: its two landings; when: how far up it is, 0..1; cover: how open the upper one is. */
    void lift(int x, int y, int z, int wide, int deep, int y2, DoubleUnaryOperator when, DoubleUnaryOperator cover) {
        Opening low = new Opening(x, y, z, 1, 0, wide, deep, 1, 3), up = Finder.of(field, x + wide / 2, y2, z - 1).opening();
        if (up == null) up = Opening.plan(field, x, y2, z, 1, 0, wide, deep);
        Opening upper = up;
        if (up == null) throw new IllegalStateException("no room for the cover, lacks " + Opening.lacks(field, x, y2, z, 1, 0, wide, deep));
        gap(low, Cell.SHUT, (a, b, c, f) -> { int i = at(a, b, c); cells[i] = f.apply(cells[i]); });
        gap(upper, Cell.SHUT, (a, b, c, f) -> { int i = at(a, b, c); cells[i] = f.apply(cells[i]); });
        Object[] made = new Object[2];
        show(new Show() {
            @Override public int phase(float t) { return (when.applyAsDouble(t) > 0 ? 1 : 0) | (cover.applyAsDouble(t) > 0 ? 2 : 0); }
            @Override public void blocks(int phase, Cells c) { if ((phase & 1) > 0) gap(low, Cell.OPEN, c); if ((phase & 2) > 0) gap(upper, Cell.OPEN, c); }
            @SuppressWarnings("unchecked") @Override public void live(float t, Live out) {
                float q = (float) when.applyAsDouble(t), o = (float) cover.applyAsDouble(t);
                synchronized (made) { if (made[0] == null) { made[0] = Plate.of(field, low); made[1] = Leaf.of(field, upper); } }
                if (q > 0) out.add((List<Face>) made[0], 0, q * (y2 - y), 0);
                if (o > 0) for (Leaf l : (List<Leaf>) made[1]) out.leaf(l, upper, o);
            }
        });
    }

    /** Faces where they are while it is shut; null: they do not look out of the wall. */
    private static List<Face> shut(List<Face> f, Matrix4f m, int front, int side) {
        List<Face> out = new ArrayList<>();
        Vector3f v = new Vector3f();
        for (Face q : f) {
            if (q.side() != front || q.what() != Face.PLAIN) { out.add(null); continue; }
            float[] p = q.p().clone();
            for (int i = 0; i < 4; i++) { m.transformPosition(v.set(p[i * 3], p[i * 3 + 1], p[i * 3 + 2])); p[i * 3] = v.x; p[i * 3 + 1] = v.y; p[i * 3 + 2] = v.z; }
            out.add(new Face(p, q.uv(), q.open(), side, q.what()));
        }
        return out;
    }

    private interface Put { void set(int x, int y, int z, UnaryOperator<Integer> f); }
    private static void gap(Opening o, int gap, Cells c) {
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++)
            c.set(o.cell(i, j, 0), o.cell(i, j, 1), o.cell(i, j, 2), v -> Cell.of(Cell.what(v), Cell.side(o.normal(), true), gap, o.axis()));
    }

    /** 0 until from, 1 from to to back, 0 again when shut; the times of a stroke come from the opening itself. */
    static DoubleUnaryOperator stroke(float from, float ticks, float back) {
        return t -> t < back ? Math.max(0, Math.min(1, (t - from) * 20 / ticks)) : Math.max(0, 1 - (t - back) * 20 / ticks);
    }

    // ------------------------------------------------------------------------------------------ a row of racks
    /** what: "model:pose" for each block of the row, null: nothing there. open: how far its flaps are. job: ticks since the first of them is asked for (below 0: not yet); hx hy hz yaw: where a hand holds it. */
    void rack(int x, int y, int z, String[] what, DoubleUnaryOperator open, DoubleUnaryOperator job, float hx, float hy, float hz, float yaw) {
        int side = Cell.face(field.at(x, y, z)), n = what.length;
        int[] u = {side == Cell.SOUTH ? 1 : side == Cell.NORTH ? -1 : 0, side == Cell.EAST ? -1 : side == Cell.WEST ? 1 : 0};
        Matrix4f row = Rack.space(x, y, z, side);
        float[] long0 = new float[n];
        Vector3f[] lo = new Vector3f[n], hi = new Vector3f[n];
        for (int i = 0; i < n; i++) if (what[i] != null) { lo[i] = new Vector3f(); hi[i] = new Vector3f(); GearShow.box(what[i], lo[i], hi[i]); long0[i] = hi[i].z - lo[i].z; }
        Rack.Lay lay = Rack.lay(long0);
        Rack.Flaps flaps = Rack.flaps(field, x, y, z);
        List<Face> tray = shut(flaps.tray(), row, Cell.SOUTH, side), roof = shut(flaps.roof(), row, Cell.SOUTH, side);
        show(new Show() {
            @Override public int phase(float t) { return open.applyAsDouble(t) > 0 ? 1 : 0; }
            @Override public void blocks(int phase, Cells c) { if (phase > 0) for (int i = 0; i < n; i++) c.set(x + u[0] * i, y, z + u[1] * i, v -> Cell.of(Cell.RACK, side, Cell.OPEN, 0)); }
            @Override public void live(float t, Live out) {
                float q = (float) open.applyAsDouble(t);
                if (q <= 0) return;
                out.turn(flaps.tray(), tray, new Matrix4f(row).mul(Rack.swings(q, false)), 1 - q);
                out.turn(flaps.roof(), roof, new Matrix4f(row).mul(Rack.swings(q, true)), 1 - q);
                float k = job == null ? -1 : (float) job.applyAsDouble(t);
                for (int i = 0; i < n; i++) {
                    if (what[i] == null) continue;
                    float size = Rack.size(lay, lo[i], hi[i]);
                    if (i == 0 && k >= 0) {
                        Matrix4f hand = new Matrix4f().translate(hx, hy, hz).rotateY((float) Math.toRadians(yaw)).rotateX((float) Math.toRadians(-6));
                        com.miophas.singularity_iteration.common.bastion.view.Handover go = new com.miophas.singularity_iteration.common.bastion.view.Handover(true, false, 18, Rack.rest(n, lay.middles()[0], size, lo[0], hi[0]), lo[0], hi[0]).at(k, row, hand);
                        go.ink(out.ink, true);
                        out.things.add(GearShow.thing(what[0], go.carried ? go.thing : hand));
                        continue;
                    }
                    JsonObject o = GearShow.thing(what[i], new Matrix4f(row).mul(Rack.lies(lay.middles()[i], size, lo[i], hi[i], 0)).scale(size)); o.add("key", list(.62F, 0, .9F, .5F, .4F)); out.things.add(o);
                }
                if (k < 0) for (int g = 0; g < 8; g++) { float[] h = Rack.homes(row, n, g); for (int i = 0; i < h.length; i += 3) out.ink.unit(h[i], h[i + 1], h[i + 2], new org.joml.Quaternionf(), com.miophas.singularity_iteration.common.bastion.view.Grip.SIZE, 0, .25F); }
            }
        });
    }

    // ------------------------------------------------------------------------------------------ a bay and its units
    /** An Armory: its roof. open: how far. */
    void vault(int x, int y, int z, int side, DoubleUnaryOperator open) {
        cube(Cell.of(Cell.CORE, side), x, y, z);
        Matrix4f at = new Matrix4f().translate(x + .5F, y + 1, z + .5F).rotateY(side == Cell.SOUTH ? 0 : side == Cell.EAST ? (float) Math.PI / 2 : side == Cell.NORTH ? (float) Math.PI : (float) -Math.PI / 2);
        List<Face> l = Vault.lid(false), r = Vault.lid(true), k = Vault.lock();
        show(new Show() {
            @Override public int phase(float t) { return open.applyAsDouble(t) > 0 ? 1 : 0; }
            @Override public void blocks(int phase, Cells c) { if (phase > 0) c.set(x, y, z, v -> Cell.of(Cell.CORE, side, Cell.OPEN, 0)); }
            @Override public void live(float t, Live out) {
                float q = (float) open.applyAsDouble(t);
                for (int i = 0; i < 6; i++) if (i != 4) out.add(Vault.bar(i, new float[]{1, .6F, .08F, .8F, 0, .4F}[i]), at);
                if (q <= 0) return;
                out.add(l, new Matrix4f(at).mul(Vault.lidAt(false, q)));
                out.add(r, new Matrix4f(at).mul(Vault.lidAt(true, q)));
                if (q < .3F) out.add(k, new Matrix4f(at).mul(Vault.lockAt(q)));
            }
        });
    }

    /** A bay, its states one after the other, seconds, and a suit that is there while it is held. */
    void berth(float x, float y, float z, float yaw, String suit, int kind, Object... when) { berth(false, x, y, z, yaw, suit, kind, when); }
    void berth(boolean wall, float x, float y, float z, float yaw, String suit, int kind, Object... when) {
        show((t, out) -> {
            Berth b = new Berth(wall);      // again from the beginning: pictures are taken in any order
            for (int i = 0; i < when.length; i += 2) { float s = ((Number) when[i]).floatValue(); if (t >= s) b.set((Berth.State) when[i + 1], kind, s * 20 - (s == 0 ? 1000 : 0)); }
            b.ink(out.ink, new Matrix4f().translate(x, y, z).rotateY((float) Math.toRadians(yaw)), t * 20);
            Berth.State s = b.state();
            if (suit != null && s.ordinal() >= 2) { float a = (float) Math.toRadians(yaw); float d = wall ? Berth.REACH : Berth.FORE; out.suit(suit, x + d * (float) Math.sin(a), y + Berth.FLOATS - (wall ? Berth.BELOW : 0), z + d * (float) Math.cos(a), yaw); }
        });
    }

    /** What the units of a bay are, one figure after the other: {when it begins, when it is done, figure}. */
    record Beat(float from, float to, float[] figure, float heart) { }
    void units(float x, float y, float z, float yaw, Beat... beats) {
        Swarm.Morph[] m = new Swarm.Morph[beats.length];
        for (int i = 1; i < beats.length; i++) m[i] = new Swarm.Morph(beats[i - 1].figure, beats[i].figure, .5F);
        show((t, out) -> {
            Matrix4f at = new Matrix4f().translate(x, y, z).rotateY((float) Math.toRadians(yaw));
            int i = 0;
            while (i + 1 < beats.length && t >= beats[i + 1].from) i++;
            if (i == 0) Swarm.still(out.ink, at, beats[0].figure, beats[0].heart);
            else m[i].ink(out.ink, at, Curve.span(t, beats[i].from, beats[i].to), beats[i].heart);
        });
    }

    // ------------------------------------------------------------------------------------------ pictures
    private final Map<List<Integer>, Hall> halls = new HashMap<>();
    private synchronized Hall hall(float t) {
        List<Integer> key = shows.stream().map(s -> s.phase(t)).toList();
        return halls.computeIfAbsent(key, k -> {
            int[] now = cells.clone();
            for (int i = 0; i < k.size(); i++) shows.get(i).blocks(k.get(i), (x, y, z, f) -> { int j = at(x, y, z); if (j >= 0) now[j] = f.apply(now[j]); });
            JsonObject d = new JsonObject();
            d.add("lo", list(lx, ly, lz)); d.add("hi", list(hx, hy, hz)); d.addProperty("day", day); d.addProperty("ss", ss);
            d.add("blocks", blocks); d.add("lights", lights); d.add("things", things);
            JsonArray c = new JsonArray();
            for (int y = ly; y < hy; y++) for (int z = lz; z < hz; z++) for (int x = lx; x < hx; ) {
                int v = now[at(x, y, z)], e = x + 1;
                while (e < hx && now[at(e, y, z)] == v) e++;
                if (v != 0) c.add(list(x, y, z, e, y + 1, z + 1, v));
                x = e;
            }
            d.add("cubes", c);
            if (note != null) d.addProperty("note", note);
            return new Hall(d);
        });
    }

    record Cam(float ex, float ey, float ez, float ax, float ay, float az, float fov) {
        Cam to(Cam o, float k) { return new Cam(m(ex, o.ex, k), m(ey, o.ey, k), m(ez, o.ez, k), m(ax, o.ax, k), m(ay, o.ay, k), m(az, o.az, k), m(fov, o.fov, k)); }
        static float m(float a, float b, float k) { return a + (b - a) * k; }
    }
    static Cam cam(double ex, double ey, double ez, double ax, double ay, double az, double fov) { return new Cam((float) ex, (float) ey, (float) ez, (float) ax, (float) ay, (float) az, (float) fov); }

    BufferedImage shoot(float t, Cam c, String label, boolean wide, float[]... cut) {
        Live l = new Live();
        for (Show s : shows) s.live(t, l);
        JsonObject f = new JsonObject(), cam = new JsonObject();
        cam.add("eye", list(c.ex, c.ey, c.ez)); cam.add("at", list(c.ax, c.ay, c.az)); cam.addProperty("fov", c.fov);
        if (label != null) cam.addProperty("label", label);
        f.add("cam", cam); f.add("things", l.things); f.add("held", l.held);
        if (cut.length > 0) { JsonArray a = new JsonArray(); for (float[] q : cut) a.add(list(q)); f.add("cut", a); }
        return hall(t).shoot(f, w, h, ss, wide, l.faces, l.rests, l.ink);
    }

    static final Path OUT = Path.of("build/bastion/show");
    static void save(BufferedImage im, String name) { try { Files.createDirectories(OUT); ImageIO.write(im, "png", OUT.resolve(name + ".png").toFile()); } catch (IOException x) { throw new UncheckedIOException(x); } }

    /** Several pictures on one sheet. */
    static void sheet(String name, int across, List<BufferedImage> all) {
        int w = all.get(0).getWidth(), h = all.get(0).getHeight(), n = (all.size() + across - 1) / across;
        BufferedImage s = new BufferedImage(w * across + 4 * (across - 1), h * n + 4 * (n - 1), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = s.createGraphics();
        for (int i = 0; i < all.size(); i++) g.drawImage(all.get(i), i % across * (w + 4), i / across * (h + 4), null);
        save(s, name);
    }

    /** The same place at several times. */
    void strip(String name, int across, Cam c, double... times) { if (FPS > 0) return; List<BufferedImage> l = new ArrayList<>(); for (double t : times) l.add(shoot((float) t, c, String.format("%.2f 秒", t), true)); sheet(name, across, l); }

    /** Pictures of a film, each second: 0: the sheets are drawn instead. Only the film of this name, if one is given. */
    static final int FPS = Integer.getInteger("fps", 0);

    /** One film, a picture after the other; films.sh makes a film of them. Pictures that are there already are left: it can be stopped and go on. */
    void film(String name, Function<Float, Cam> cam, float from, float to, float[]... cut) {
        if (FPS == 0) return;
        w = Integer.getInteger("wide", 1280); h = w * 9 / 16;
        Path dir = Path.of("build/bastion/film", name);
        try { Files.createDirectories(dir); } catch (IOException x) { throw new UncheckedIOException(x); }
        int n = Math.round((to - from) * FPS);
        long began = System.nanoTime();
        IntStream.range(0, n).parallel().filter(i -> Files.notExists(dir.resolve(String.format("%05d.png", i)))).forEach(i -> {
            float t = from + i / (float) FPS;
            try {
                Path p = dir.resolve(i + ".part");
                ImageIO.write(shoot(t, cam.apply(t), null, false, cut), "png", p.toFile());
                Files.move(p, dir.resolve(String.format("%05d.png", i)));
            } catch (IOException x) { throw new UncheckedIOException(x); }
        });
        System.out.println(name + ": " + n + " pictures, " + (System.nanoTime() - began) / 1000000000 + " s");
    }

    /** From one place to another between two times. */
    static Function<Float, Cam> pan(Cam a, Cam b, float from, float to) { return t -> a.to(b, Curve.glide(t, from, to)); }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Hall.JAR = new ZipFile(System.getProperty("mc"));
        for (String n : a) Scenes.class.getDeclaredMethod(n).invoke(null);
    }
}
