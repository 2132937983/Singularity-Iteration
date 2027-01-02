import com.google.gson.*;
import com.miophas.singularity_iteration.common.bastion.build.*;
import com.miophas.singularity_iteration.common.bastion.view.*;
import com.miophas.singularity_iteration.common.lattice.view.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.*;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import org.joml.*;

/**
 * The lattice view in an offline picture: the shader of the mod itself over the finished picture (build/bastion/pass, from tools/bastion/gl/pass.c), then the marks with the same Ink and Nib
 * as in the game. A frame says "sight": {"front": blocks, "marks": [{"at": foot, "turn": degrees, "lo": .., "hi": .., "on": 0/1, "stop": 0/1, "charge": 0..1, "home": [x, y, z],
 * "words": [name, how it is, rows...]}], "colour": [things that keep their colours]}.
 */
final class SightShow {
    private SightShow() { }

    static void world(Hall.Shot s, JsonObject o, float[] eye, float[] at, float fov) {
        Entry e = entry(o);
        long t = now(o);
        float front = e == null ? o.get("front").getAsFloat() : e.front(t, false), strength = e != null ? e.strength(t, false) : o.has("strength") ? o.get("strength").getAsFloat() : 1;
        if (front <= 0 || strength <= .002F) return;
        int n = s.W * s.H;
        float asp = s.W / (float) s.H, tan = (float) java.lang.Math.tan(java.lang.Math.toRadians(fov) / 2);
        Matrix4f p = new Matrix4f().perspective((float) java.lang.Math.toRadians(fov), asp, .05F, 400);
        Vector3f look = new Vector3f(at[0] - eye[0], at[1] - eye[1], at[2] - eye[2]).normalize(), right = new Vector3f(look).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(look);
        java.nio.file.Path names = null;
        try {
            names = Files.createTempFile("names", ".bin");
            List<String> c = new ArrayList<>(List.of("build/bastion/pass", shader(o), "" + s.W, "" + s.H, "/dev/stdin", "/dev/stdout"));
            Object[] u = {"Strength", strength, "Front", front, "DepthA", p.m22(), "DepthB", p.m32(), "TanX", tan * asp, "TanY", tan,
                "LookX", look.x, "LookY", look.y, "LookZ", look.z, "UpX", up.x, "UpY", up.y, "UpZ", up.z, "EyeX", eye[0] - java.lang.Math.floor(eye[0]), "EyeY", eye[1] - java.lang.Math.floor(eye[1]), "EyeZ", eye[2] - java.lang.Math.floor(eye[2]),
                "CellX", java.lang.Math.floor(eye[0]), "CellY", java.lang.Math.floor(eye[1]), "CellZ", java.lang.Math.floor(eye[2])};
            for (int i = 0; i < (o.has("look") ? u.length : 4); i += 2) c.add(u[i] + "=" + u[i + 1]);
            if (!o.has("look")) now(c, o, eye, new Matrix4f(p).mul(new Matrix4f().lookAt(new Vector3f(eye), new Vector3f(at), new Vector3f(0, 1, 0))), p, 2 * tan / s.H, e != null ? e.speak(t) : o.has("speak") ? o.get("speak").getAsFloat() : front < 1e5F ? 1 : 0, names);
            // what is known: [x0, y0, z0, x1, y1, z1, how much of its colour it keeps, 1: it does not work]
            if (o.has("known") && o.has("look")) {
                float[] m = new float[128]; int k = 0;
                for (JsonElement q : o.getAsJsonArray("known")) {
                    float[] f = Hall.nums(q);
                    for (int i = 0; i < 3; i++) { m[k * 8 + i] = f[i] - (float) java.lang.Math.floor(eye[i]); m[k * 8 + 4 + i] = f[3 + i] - (float) java.lang.Math.floor(eye[i]); }
                    m[k * 8 + 3] = f[6]; m[k * 8 + 7] = f[7];
                    if (++k == 16) break;
                }
                for (int g = 0; g < 8; g++) { StringBuilder l = new StringBuilder("Box" + g + "="); for (int i = 0; i < 16; i++) l.append(i == 0 ? "" : ",").append(m[g * 16 + i]); c.add(l.toString()); }
            }
            Process run = new ProcessBuilder(c).redirectError(ProcessBuilder.Redirect.INHERIT).start();      // through pipes: a film would write hundreds of gigabytes to the disk
            ByteBuffer b = ByteBuffer.allocate(PIECE * 12).order(ByteOrder.nativeOrder());      // in pieces: a whole picture is a hundred megabytes, three times
            FloatBuffer f = b.asFloatBuffer();
            try (var to = run.getOutputStream()) {
                for (int i = 0; i < n; i += PIECE) {
                    int k = java.lang.Math.min(PIECE, n - i);
                    f.clear();
                    for (int j = i; j < i + k; j++) f.put(java.lang.Math.min(1, s.r[j])).put(java.lang.Math.min(1, s.g[j])).put(java.lang.Math.min(1, s.b[j]));
                    to.write(b.array(), 0, k * 12);
                }
                for (int i = 0; i < n; i += PIECE) {
                    int k = java.lang.Math.min(PIECE, n - i);
                    f.clear();
                    for (int j = i; j < i + k; j++) f.put(s.z[j] == Float.MAX_VALUE ? 1 : s.z[j] * .5F + .5F);
                    to.write(b.array(), 0, k * 4);
                }
            }
            try (var from = run.getInputStream()) {
                for (int i = 0; i < n; i += PIECE) {
                    int k = java.lang.Math.min(PIECE, n - i);
                    if (from.readNBytes(b.array(), 0, k * 12) != k * 12) throw new IllegalStateException("the shader gave only a part of the picture");
                    for (int j = 0; j < k; j++) { s.r[i + j] = f.get(j * 3); s.g[i + j] = f.get(j * 3 + 1); s.b[i + j] = f.get(j * 3 + 2); }
                }
            }
            if (run.waitFor() != 0) throw new IllegalStateException("the shader: " + run.exitValue());
        } catch (Exception x) { throw new RuntimeException(x); }
        finally { if (names != null) names.toFile().delete(); }
    }

    /** "clock": {"t": ms since it was opened, "first": the first time, "shut": the t at which it was shut}: the times of the mod itself. Without one the picture says "front". */
    static Entry entry(JsonObject o) {
        if (!o.has("clock")) return null;
        JsonObject c = o.getAsJsonObject("clock");
        Entry e = new Entry();
        if (!c.has("first")) { e.open(0, Entry.EVERYWHERE, false); e.end(false); }
        e.open(OPENED, Entry.EVERYWHERE, false);
        if (c.has("shut") && c.get("t").getAsDouble() >= c.get("shut").getAsDouble()) e.shut(OPENED + c.get("shut").getAsLong());
        return e;
    }
    private static final long OPENED = 1_000_000;
    private static final int PIECE = 1 << 17;
    private static long now(JsonObject o) { return o.has("clock") ? OPENED + (long) o.getAsJsonObject("clock").get("t").getAsDouble() : 0; }

    /** How much there is of something at p, as LatticeSight.shown. */
    static float shown(JsonObject o, float[] eye, float x, float y, float z) {
        Entry e = entry(o);
        return e == null ? 1 : e.shown(now(o), java.lang.Math.max(java.lang.Math.abs(x - eye[0]), java.lang.Math.max(java.lang.Math.abs(y - eye[1]), java.lang.Math.abs(z - eye[2]))), false);
    }

    /** What LatticeWorld tells the shader of the mod. */
    private static void now(List<String> c, JsonObject o, float[] eye, Matrix4f clip, Matrix4f p, float foot, float speak, java.nio.file.Path file) throws java.io.IOException {
        var names = new Names();
        names.begin(eye[0], eye[1], eye[2]);
        if (o.has("known")) for (JsonElement e : o.getAsJsonArray("known")) { float[] f = Hall.nums(e); names.add(f[0], f[1], f[2], f[3], f[4], f[5], java.lang.Math.round(f[6] * 255), f[7] > 0); }
        names.end();
        ByteBuffer t = ByteBuffer.allocate(512 * 512 * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int y = 0; y < 512; y++) for (int x = 0; x < 512; x++) t.putInt(names.point(x, y));
        Files.write(file, t.array());
        int[] cell = new int[3];
        for (int i = 0; i < 3; i++) cell[i] = (int) java.lang.Math.floor(eye[i]);
        Matrix4f back = new Matrix4f().translate(-cell[0], -cell[1], -cell[2]).mul(new Matrix4f(clip).invert());
        float[] m = back.get(new float[16]);
        StringBuilder b = new StringBuilder("Back=");
        for (int i = 0; i < 16; i++) b.append(i == 0 ? "" : ",").append(m[i]);
        c.add(b.toString());
        c.add("Eye=" + (eye[0] - cell[0]) + "," + (eye[1] - cell[1]) + "," + (eye[2] - cell[2]));
        c.add("Cell=" + cell[0] + "," + cell[1] + "," + cell[2]);
        c.add("Corner=" + (cell[0] - names.x0()) + "," + (cell[1] - names.y0()) + "," + (cell[2] - names.z0()));
        c.add("Depth=" + p.m22() + "," + p.m32());
        c.add("Foot=" + foot);
        c.add("Speak=" + speak);
        c.add("Nodes=" + (o.has("nodes") ? o.get("nodes").getAsFloat() : 34));
        c.add("Named=@" + file);
    }

    /** The shader of the mod, or a trial look: tools/bastion/looks/common.glsl and the body that "look" names. */
    private static String shader(JsonObject o) throws java.io.IOException {
        if (!o.has("look")) return "src/main/resources/assets/mio_icif/shaders/core/lattice.fsh";
        java.nio.file.Path all = java.nio.file.Path.of("build/bastion/" + o.get("look").getAsString() + ".fsh"), from = java.nio.file.Path.of("tools/bastion/looks");
        Files.writeString(all, Files.readString(from.resolve("common.glsl")) + Files.readString(from.resolve(o.get("look").getAsString() + ".glsl")));
        return all.toString();
    }

    private static Vector3f v(JsonElement e) { float[] f = Hall.nums(e); return new Vector3f(f[0], f[1], f[2]); }

    static Ink ink(JsonObject o, float[] eye) {
        Ink ink = new Ink(0, 0, 0);
        if (shown(o, eye, eye[0], eye[1], eye[2]) <= 0) return ink;
        if (o.has("grid")) GridShow.draw(ink, o.getAsJsonObject("grid"), eye, (x, y, z) -> shown(o, eye, x, y, z));
        if (o.has("ahead")) for (JsonElement e : o.getAsJsonArray("ahead")) ahead(ink, e.getAsJsonObject(), o, eye);
        for (JsonElement e : o.getAsJsonArray("marks")) {
            JsonObject m = e.getAsJsonObject();
            boolean on = m.has("on"), stop = m.has("stop");
            int colour = colour(m);
            Vector3f foot = v(m.get("at")), lo = v(m.get("lo")), hi = v(m.get("hi"));
            float k = shown(o, eye, foot.x, foot.y, foot.z) * (m.has("k") ? m.get("k").getAsFloat() : 1), open = m.has("open") ? m.get("open").getAsFloat() : 1;
            if (k <= 0) continue;
            Matrix4f at = new Matrix4f().translate(foot).rotateY((float) java.lang.Math.toRadians(m.has("turn") ? m.get("turn").getAsFloat() : 0));
            if (on || !m.has("crowd")) ink.corners(at, lo, hi, k * (on ? 1 : m.has("idle") ? .28F : stop && o.has("grid") || m.has("narrow") ? .9F : .55F), on ? open : 1, on ? .3F : .16F, on ? 2.2F : 1.3F, colour);
            if (m.has("charge")) {
                Vector3f a = at.transformPosition(new Vector3f(lo.x, lo.y - .07F, hi.z)), b = at.transformPosition(new Vector3f(hi.x, lo.y - .07F, hi.z));
                ink.stroke(a, b, .25F * k, 1.2F, Ink.WHITE, 0);
                ink.stroke(a, new Vector3f(a).lerp(b, m.get("charge").getAsFloat()), (on ? 1 : .8F) * k, 2.4F, colour, 0);
            }
            if (m.has("ties")) { float gone = 0; for (JsonElement t : m.getAsJsonArray("ties")) gone = tie(ink, t.getAsJsonObject(), k * open, gone, o.has("time") ? o.get("time").getAsFloat() : 0); }
            if (!m.has("home")) continue;
            Vector3f a = v(m.get("home")).add(0, .06F, 0), b = new Vector3f(foot).add(0, .06F, 0);
            Path way = Path.steps(.25F, a, b, java.lang.Math.abs(a.x - b.x) > java.lang.Math.abs(a.z - b.z) ? "xzy" : "zxy", a.y);
            ink.way(way, 0, 1, k * (on ? .8F : .3F), on ? 1.6F : 1.1F, Ink.WHITE, 0);
            if (m.has("busy")) ink.cross(way.on(m.get("busy").getAsFloat(), new Vector3f()), .09F, k, 2, Ink.WHITE);
        }
        return ink;
    }

    private static int colour(JsonObject m) { return m.has("stop") ? Ink.STOP : m.has("narrow") ? GridInk.NARROW : Ink.WHITE; }

    /** A tie to another block, as ReadingLayer.ways: {"points": [[x, y, z], ...], "blocked": 1, "fed": 1, "still": 1}. */
    private static float tie(Ink ink, JsonObject t, float k, float before, float clock) {
        List<Vector3f> p = t.getAsJsonArray("points").asList().stream().map(SightShow::v).toList();
        int colour = t.has("blocked") ? GridInk.NARROW : t.has("stop") ? Ink.STOP : Ink.WHITE;
        boolean still = t.has("still");
        float length = 0, gone = 0;
        for (int i = 1; i < p.size(); i++) length += p.get(i).distance(p.get(i - 1));
        float drawn = k * length;
        for (int i = 1; i < p.size() && gone < drawn; i++) {
            Vector3f a = p.get(i - 1), b = p.get(i);
            float l = a.distance(b);
            if (l < 1e-3F) continue;
            ink.stroke(a, gone + l <= drawn ? b : new Vector3f(a).lerp(b, (drawn - gone) / l), (still ? .45F : .9F) * k, still ? 1.1F : 2.2F, colour, still ? 4 : 0);
            double first = (t.has("fed") ? -clock : clock) * 2.5 - gone;
            if (!still && !t.has("blocked")) for (float q = (float) (first - 2 * java.lang.Math.floor(first / 2)); q < l && gone + q <= drawn; q += 2) ink.cross(new Vector3f(a).lerp(b, q / l), .07F, k, 2, Ink.WHITE);
            gone += l;
        }
        return before + gone;
    }

    /**
     * What moves, by the lines of the mod (AheadInk): {"leaves": [kind, x, y, z, turn], "gone": 0..1, "opens": true}, {"room": [x, y, z, yaw, reach]}, {"deck": [lo, hi], "up": blocks},
     * {"drum": [x, y, z, yaw, degrees left]}, {"way": [[x, y, z], ...], "stands": [x, y, z, yaw], "on": 1}, {"curve": [[x, y, z], ...]}.
     */
    private static void ahead(Ink ink, JsonObject o, JsonObject all, float[] eye) {
        float[] q = o.has("leaves") ? new float[] {o.getAsJsonArray("leaves").get(1).getAsFloat(), o.getAsJsonArray("leaves").get(2).getAsFloat(), o.getAsJsonArray("leaves").get(3).getAsFloat()}
            : Hall.nums(o.has("deck") ? o.getAsJsonArray("deck").get(0) : o.has("way") ? o.getAsJsonArray("way").get(0) : o.has("curve") ? o.getAsJsonArray("curve").get(0) : o.get(o.has("room") ? "room" : o.has("drum") ? "drum" : "stands"));
        float k = shown(all, eye, q[0], q[1], q[2]) * (o.has("k") ? o.get("k").getAsFloat() : 1);
        if (k <= 0) return;
        double clock = all.has("time") ? all.get("time").getAsDouble() : .3;
        if (o.has("leaves")) {
            JsonArray a = o.getAsJsonArray("leaves");
            Stand s = new Stand(Kit.of(a.get(0).getAsString()), a.get(4).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt());
            Leaves l = Leaves.of(s.kind().name());
            if (o.has("floor")) AheadInk.passage(ink, s, l.roof(), Way.of(s), o.get("floor").getAsFloat() - s.y(), k);
            if (o.has("gone")) AheadInk.leaves(ink, s, l, Way.of(s), o.get("gone").getAsFloat(), o.get("opens").getAsBoolean(), k);
        }
        if (o.has("room")) { float[] f = Hall.nums(o.get("room")); AheadInk.room(ink, new Vector3f(f[0], f[1], f[2]), f[3], f[4], k); }
        if (o.has("deck")) AheadInk.deck(ink, v(o.getAsJsonArray("deck").get(0)), v(o.getAsJsonArray("deck").get(1)), o.get("up").getAsFloat(), k);
        if (o.has("drum")) { float[] f = Hall.nums(o.get("drum")); AheadInk.drum(ink, new Vector3f(f[0], f[1], f[2]), f[3], f[4], k); }
        if (o.has("stands")) { float[] f = Hall.nums(o.get("stands")); AheadInk.person(ink, new Vector3f(f[0], f[1], f[2]), f[3], k); }
        if (o.has("way")) AheadInk.course(ink, o.getAsJsonArray("way").asList().stream().map(SightShow::v).toList(), clock, o.has("on"), k);
        if (o.has("curve")) AheadInk.curve(ink, o.getAsJsonArray("curve").asList().stream().map(SightShow::v).toArray(Vector3f[]::new), k);
    }

    private record Line(String left, String right, Color colour, float share, int indent) { }
    private record Tag(Object key, JsonObject m, List<Line> lines, float wide, float high, float x, float y, float alpha, float open) { }
    private static final int LINE = 10, PAD = 4, WIDEST = 190;      // points of a window, as SightTags
    private static final Color QUIET = new Color(0x9AA6AE), TEXT = new Color(0xD5DCE0), DIM = new Color(0x77828A);
    private static final java.util.Map<JsonObject, List<TagLayout.Place>> LAID = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());

    private static float gui(int h) { return h / 340F; }
    private static Font font(float size) { return new Font("PingFang SC", Font.PLAIN, 1).deriveFont(size); }

    /** In a film words keep their places from one picture to the next: all frames are laid out one after the other before the first is drawn. */
    static void lay(JsonArray frames, int w, int h, int rate) {
        TagLayout layout = new TagLayout();
        Graphics2D g = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB).createGraphics();
        for (int i = 0; i < frames.size(); i++) {
            JsonObject f = frames.get(i).getAsJsonObject();
            if (!f.has("sight")) { layout.forget(); continue; }
            JsonObject cam = f.getAsJsonObject("cam");
            LAID.put(f.getAsJsonObject("sight"), place(layout, tags(g, f.getAsJsonObject("sight"), Hall.both(cam, w / (float) h), w, h, Hall.nums(cam.get("eye")), null), w, h, 1 + i * 1000L / rate));
        }
    }

    private static List<TagLayout.Place> place(TagLayout layout, List<Tag> tags, int w, int h, long now) {
        return layout.place(tags.stream().map(t -> new TagLayout.Wish(t.key, t.x, t.y, t.wide, t.high, t.m.has("rank") ? t.m.get("rank").getAsFloat() : t.m.has("on") ? -1 : 5)).toList(), w / gui(h), h / gui(h), 9, 12, now);
    }

    private record Point(float[] at, Color colour, float alpha, String far) { }

    /** points: takes what is not in the picture and wants to be pointed at. */
    private static List<Tag> tags(Graphics2D g, JsonObject o, Matrix4f both, int w, int h, float[] eye, List<Point> points) {
        float gui = gui(h);
        g.setFont(font(8.6F));
        FontMetrics fm = g.getFontMetrics();
        List<Tag> out = new ArrayList<>();
        JsonArray all = o.getAsJsonArray("marks");
        for (int k = 0; k < all.size(); k++) {
            JsonObject m = all.get(k).getAsJsonObject();
            if (!m.has("words")) continue;
            Vector3f foot = v(m.get("at")), lo = v(m.get("lo")), hi = v(m.get("hi")), mid = new Matrix4f().rotateY((float) java.lang.Math.toRadians(m.has("turn") ? m.get("turn").getAsFloat() : 0)).transformPosition(new Vector3f(lo).add(hi).div(2)).add(foot);
            float alpha = shown(o, eye, mid.x, mid.y, mid.z) * (m.has("k") ? m.get("k").getAsFloat() : 1), open = m.has("open") ? m.get("open").getAsFloat() : 1;
            Vector4f p = both.transform(new Vector4f(mid.x, mid.y, mid.z, 1));
            if (p.w <= .05F || alpha * open < .05F || java.lang.Math.abs(p.x) > p.w || java.lang.Math.abs(p.y) > p.w) {
                if (points != null && m.has("outside") && alpha > .05F) points.add(new Point(TagLayout.edge(p.x / java.lang.Math.max(1e-3F, java.lang.Math.abs(p.w)) * w / 2 / gui, -p.y / java.lang.Math.max(1e-3F, java.lang.Math.abs(p.w)) * h / 2 / gui, p.w <= .05F, w / gui, h / gui, 14), new Color(colour(m)), alpha, java.lang.Math.round(mid.distance(eye[0], eye[1], eye[2])) + "m"));
                continue;
            }
            List<Line> lines = new ArrayList<>();
            JsonArray t = m.getAsJsonArray("words");
            float widest = fm.stringWidth(t.get(0).getAsString());
            for (int i = 1; i < t.size(); i++) {
                Line l;
                if (t.get(i).isJsonArray()) {      // [left, right or null, colour: text quiet dim white wait stop, share or -1, indent]
                    JsonArray a = t.get(i).getAsJsonArray();
                    l = new Line(a.get(0).getAsString(), a.size() > 1 && !a.get(1).isJsonNull() ? a.get(1).getAsString() : null, a.size() > 2 ? named(a.get(2).getAsString()) : TEXT, a.size() > 3 ? a.get(3).getAsFloat() : -1, a.size() > 4 ? a.get(4).getAsInt() : 0);
                } else l = new Line(t.get(i).getAsString(), null, i == 1 ? colour(m) == Ink.WHITE ? QUIET : new Color(colour(m)) : TEXT, -1, 0);
                if (l.right != null) { lines.add(l); widest = java.lang.Math.max(widest, fm.stringWidth(l.left) + 10 + fm.stringWidth(l.right) + l.indent); continue; }
                String s = l.left;
                while (!s.isEmpty()) {
                    int n = s.length();
                    while (n > 1 && fm.stringWidth(s.substring(0, n)) > WIDEST - l.indent) n--;
                    lines.add(new Line(s.substring(0, n), null, l.colour, n == s.length() ? l.share : -1, l.indent));
                    widest = java.lang.Math.max(widest, fm.stringWidth(s.substring(0, n)) + l.indent);
                    s = s.substring(n);
                }
            }
            float high = LINE * (1 + lines.size()) + 2 * PAD - 1;
            for (Line l : lines) if (l.share >= 0) high += 2;
            out.add(new Tag(m.has("key") ? m.get("key").getAsString() : (Object) k, m, lines, widest + 2 * PAD, high, (p.x / p.w + 1) * w / 2 / gui, (1 - p.y / p.w) * h / 2 / gui, alpha, open));
        }
        return out;
    }

    private static Color named(String c) { return switch (c) { case "quiet" -> QUIET; case "dim" -> DIM; case "white" -> Color.WHITE; case "wait" -> new Color(GridInk.NARROW); case "stop" -> new Color(Ink.STOP); default -> TEXT; }; }
    private static Color with(Color c, float a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), java.lang.Math.max(0, java.lang.Math.min(255, java.lang.Math.round(a * 255)))); }

    /** The words with the places, the lines and the way they open of SightTags; the letters are not those of the game. */
    static void words(BufferedImage im, JsonObject o, Hall.Shot s, float[] eye) {
        int W = im.getWidth(), H = im.getHeight();
        float gui = gui(H);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        List<Point> points = new ArrayList<>();
        List<Tag> tags = tags(g, o, s.both, W, H, eye, points);
        List<TagLayout.Place> places = LAID.containsKey(o) ? LAID.get(o) : place(new TagLayout(), tags, W, H, 1);
        g.scale(gui, gui);
        for (Point p : points) {      // a small angle at the edge, and how far it is: SightTags.point
            var was = g.getTransform();
            g.translate(p.at[0], p.at[1]);
            g.rotate(p.at[2]);
            for (int i = 0; i < 4; i++) { box(g, 3 - i, -i - 1, 4 - i, -i, with(p.colour, p.alpha)); box(g, 3 - i, i, 4 - i, i + 1, with(p.colour, p.alpha)); }
            g.setTransform(was);
            float c = (float) java.lang.Math.cos(p.at[2]), n = (float) java.lang.Math.sin(p.at[2]), wide = g.getFontMetrics().stringWidth(p.far);
            g.setColor(with(p.colour, p.alpha));
            g.drawString(p.far, p.at[0] - c * (8 + wide / 2) - wide / 2, p.at[1] - n * 10 + 4);
        }
        for (TagLayout.Place at : places) for (Tag t : tags) if (t.key.equals(at.key())) { tag(g, t, at); break; }
    }

    private static void box(Graphics2D g, double x0, double y0, double x1, double y1, Color c) { g.setColor(c); g.fill(new java.awt.geom.Rectangle2D.Double(x0, y0, x1 - x0, y1 - y0)); }

    private static void tag(Graphics2D g, Tag t, TagLayout.Place at) {
        float x = at.x(), y = at.y(), k = t.open, a = t.alpha;
        boolean left = at.slot() == 1 || at.slot() == 3, above = at.slot() == 4;
        Color edge = new Color(colour(t.m));
        float shown = java.lang.Math.max(1, t.wide * java.lang.Math.min(1, k * 1.6F)), x0 = left ? x + t.wide - shown : x;
        float near = above ? java.lang.Math.max(x, java.lang.Math.min(x + t.wide, t.x)) : left ? x + t.wide : x, foot = above ? y + t.high : java.lang.Math.max(y + 4, java.lang.Math.min(y + t.high - 4, t.y));
        box(g, java.lang.Math.min(t.x, near), t.y, java.lang.Math.max(t.x, near) + .7, t.y + .7, with(edge, .7F * a));
        box(g, near, java.lang.Math.min(t.y, foot), near + .7, java.lang.Math.max(t.y, foot) + .7, with(edge, .7F * a));
        box(g, x0, y, x0 + shown, y + t.high, with(new Color(0x0A0E12), .68F * a));
        float side = left ? x + t.wide - 1 : x;
        box(g, side, y, side + 1, y + t.high, with(edge, a));
        float words = java.lang.Math.max(0, java.lang.Math.min(1, k * 2.2F - 1)) * a;
        if (words < .04F) return;
        Shape clip = g.getClip();
        g.clip(new java.awt.geom.Rectangle2D.Float(x0, y, shown, t.high));
        g.setFont(font(8.6F));
        FontMetrics fm = g.getFontMetrics();
        float ty = y + PAD + 7.8F;
        g.setColor(with(Color.WHITE, words));
        g.drawString(t.m.getAsJsonArray("words").get(0).getAsString(), x + PAD, ty);
        ty += LINE;
        for (Line l : t.lines) {
            g.setColor(with(l.right == null ? l.colour : QUIET, words));
            g.drawString(l.left, x + PAD + l.indent, ty);
            if (l.right != null) { g.setColor(with(l.colour, words)); g.drawString(l.right, x + t.wide - PAD - fm.stringWidth(l.right), ty); }
            ty += LINE;
            if (l.share < 0) continue;
            float from = x + PAD + l.indent, to = x + t.wide - PAD;
            box(g, from, ty - 8.4, to, ty - 7.6, with(Color.WHITE, .16F * words));
            box(g, from, ty - 8.4, from + (to - from) * java.lang.Math.min(1, l.share), ty - 7.6, with(l.colour, .9F * words));
            ty += 2;
        }
        g.setClip(clip);
        if (t.m.has("dwell")) { float d = t.m.get("dwell").getAsFloat(); if (d > 0 && d < 1) box(g, x0, y + t.high - 1, x0 + shown * d, y + t.high, with(Color.WHITE, .55F * a)); }
    }
}
