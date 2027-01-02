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
        try {
            java.nio.file.Path in = Files.createTempFile("sight", ".in"), out = Files.createTempFile("sight", ".out");
            int n = s.W * s.H;
            ByteBuffer b = ByteBuffer.allocate(n * 16).order(ByteOrder.nativeOrder());
            for (int i = 0; i < n; i++) b.putFloat(java.lang.Math.min(1, s.r[i])).putFloat(java.lang.Math.min(1, s.g[i])).putFloat(java.lang.Math.min(1, s.b[i]));
            for (int i = 0; i < n; i++) b.putFloat(s.z[i] == Float.MAX_VALUE ? 1 : s.z[i] * .5F + .5F);
            Files.write(in, b.array());
            float asp = s.W / (float) s.H, tan = (float) java.lang.Math.tan(java.lang.Math.toRadians(fov) / 2);
            Matrix4f p = new Matrix4f().perspective((float) java.lang.Math.toRadians(fov), asp, .05F, 400);
            Vector3f look = new Vector3f(at[0] - eye[0], at[1] - eye[1], at[2] - eye[2]).normalize(), right = new Vector3f(look).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(look);
            List<String> c = new ArrayList<>(List.of("build/bastion/pass", shader(o), "" + s.W, "" + s.H, in.toString(), out.toString()));
            Object[] u = {"Strength", o.has("strength") ? o.get("strength").getAsFloat() : 1, "Front", o.get("front").getAsFloat(), "DepthA", p.m22(), "DepthB", p.m32(), "TanX", tan * asp, "TanY", tan,
                "LookX", look.x, "LookY", look.y, "LookZ", look.z, "UpX", up.x, "UpY", up.y, "UpZ", up.z, "EyeX", eye[0] - java.lang.Math.floor(eye[0]), "EyeY", eye[1] - java.lang.Math.floor(eye[1]), "EyeZ", eye[2] - java.lang.Math.floor(eye[2]),
                "CellX", java.lang.Math.floor(eye[0]), "CellY", java.lang.Math.floor(eye[1]), "CellZ", java.lang.Math.floor(eye[2])};
            for (int i = 0; i < (o.has("look") ? u.length : 4); i += 2) c.add(u[i] + "=" + u[i + 1]);
            if (!o.has("look")) now(c, o, eye, new Matrix4f(p).mul(new Matrix4f().lookAt(new Vector3f(eye), new Vector3f(at), new Vector3f(0, 1, 0))), p, 2 * tan / s.H);
            // what is known: [x0, y0, z0, x1, y1, z1, how much of its colour it keeps, 1: it does not work]
            if (o.has("known") && o.has("look")) {
                float[] m = new float[128]; int k = 0;
                for (JsonElement e : o.getAsJsonArray("known")) {
                    float[] f = Hall.nums(e);
                    for (int i = 0; i < 3; i++) { m[k * 8 + i] = f[i] - (float) java.lang.Math.floor(eye[i]); m[k * 8 + 4 + i] = f[3 + i] - (float) java.lang.Math.floor(eye[i]); }
                    m[k * 8 + 3] = f[6]; m[k * 8 + 7] = f[7];
                    if (++k == 16) break;
                }
                for (int g = 0; g < 8; g++) { StringBuilder t = new StringBuilder("Box" + g + "="); for (int i = 0; i < 16; i++) t.append(i == 0 ? "" : ",").append(m[g * 16 + i]); c.add(t.toString()); }
            }
            int code = new ProcessBuilder(c).inheritIO().start().waitFor();
            if (code != 0) throw new IllegalStateException("the shader: " + code);
            FloatBuffer f = ByteBuffer.wrap(Files.readAllBytes(out)).order(ByteOrder.nativeOrder()).asFloatBuffer();
            for (int i = 0; i < n; i++) { s.r[i] = f.get(i * 3); s.g[i] = f.get(i * 3 + 1); s.b[i] = f.get(i * 3 + 2); }
            Files.delete(in); Files.delete(out);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** What LatticeWorld tells the shader of the mod. */
    private static void now(List<String> c, JsonObject o, float[] eye, Matrix4f clip, Matrix4f p, float foot) throws java.io.IOException {
        var names = new Names();
        names.begin(eye[0], eye[1], eye[2]);
        if (o.has("known")) for (JsonElement e : o.getAsJsonArray("known")) { float[] f = Hall.nums(e); names.add(f[0], f[1], f[2], f[3], f[4], f[5], java.lang.Math.round(f[6] * 255), f[7] > 0); }
        names.end();
        ByteBuffer t = ByteBuffer.allocate(512 * 512 * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int y = 0; y < 512; y++) for (int x = 0; x < 512; x++) t.putInt(names.point(x, y));
        java.nio.file.Path file = java.nio.file.Path.of("build/bastion/names.bin");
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
        c.add("Speak=" + (o.has("speak") ? o.get("speak").getAsFloat() : o.get("front").getAsFloat() < 1e5F ? 1 : 0));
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
        if (o.has("grid")) GridShow.draw(ink, o.getAsJsonObject("grid"), eye);
        if (o.has("ahead")) for (JsonElement e : o.getAsJsonArray("ahead")) ahead(ink, e.getAsJsonObject());
        for (JsonElement e : o.getAsJsonArray("marks")) {
            JsonObject m = e.getAsJsonObject();
            boolean on = m.has("on"), stop = m.has("stop");
            int colour = stop ? Ink.STOP : m.has("narrow") ? GridInk.NARROW : Ink.WHITE;
            Vector3f foot = v(m.get("at")), lo = v(m.get("lo")), hi = v(m.get("hi"));
            Matrix4f at = new Matrix4f().translate(foot).rotateY((float) java.lang.Math.toRadians(m.has("turn") ? m.get("turn").getAsFloat() : 0));
            if (on || !m.has("crowd")) ink.corners(at, lo, hi, on ? 1 : m.has("idle") ? .28F : stop && o.has("grid") || m.has("narrow") ? .9F : .55F, 1, on ? .3F : .16F, on ? 2.2F : 1.3F, colour);
            if (m.has("charge")) {
                Vector3f a = at.transformPosition(new Vector3f(lo.x, lo.y - .07F, hi.z)), b = at.transformPosition(new Vector3f(hi.x, lo.y - .07F, hi.z));
                ink.stroke(a, b, .25F, 1.2F, Ink.WHITE, 0);
                ink.stroke(a, new Vector3f(a).lerp(b, m.get("charge").getAsFloat()), on ? 1 : .8F, 2.4F, colour, 0);
            }
            if (!m.has("home")) continue;
            Vector3f a = v(m.get("home")).add(0, .06F, 0), b = new Vector3f(foot).add(0, .06F, 0);
            Path way = Path.steps(.25F, a, b, java.lang.Math.abs(a.x - b.x) > java.lang.Math.abs(a.z - b.z) ? "xzy" : "zxy", a.y);
            ink.way(way, 0, 1, on ? .8F : .3F, on ? 1.6F : 1.1F, Ink.WHITE, 0);
            if (m.has("busy")) ink.cross(way.on(m.get("busy").getAsFloat(), new Vector3f()), .09F, 1, 2, Ink.WHITE);
        }
        return ink;
    }

    /**
     * What moves, by the lines of the mod (AheadInk): {"leaves": [kind, x, y, z, turn], "gone": 0..1, "opens": true}, {"room": [x, y, z, yaw, reach]}, {"deck": [lo, hi], "up": blocks},
     * {"drum": [x, y, z, yaw, degrees left]}, {"way": [[x, y, z], ...], "stands": [x, y, z, yaw], "on": 1}, {"curve": [[x, y, z], ...]}.
     */
    private static void ahead(Ink ink, JsonObject o) {
        if (o.has("leaves")) {
            JsonArray a = o.getAsJsonArray("leaves");
            Stand s = new Stand(Kit.of(a.get(0).getAsString()), a.get(4).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt());
            Leaves l = Leaves.of(s.kind().name());
            if (o.has("floor")) AheadInk.passage(ink, s, l.roof(), Way.of(s), o.get("floor").getAsFloat() - s.y(), 1);
            if (o.has("gone")) AheadInk.leaves(ink, s, l, Way.of(s), o.get("gone").getAsFloat(), o.get("opens").getAsBoolean(), 1);
        }
        if (o.has("room")) { float[] f = Hall.nums(o.get("room")); AheadInk.room(ink, new Vector3f(f[0], f[1], f[2]), f[3], f[4], 1); }
        if (o.has("deck")) AheadInk.deck(ink, v(o.getAsJsonArray("deck").get(0)), v(o.getAsJsonArray("deck").get(1)), o.get("up").getAsFloat(), 1);
        if (o.has("drum")) { float[] f = Hall.nums(o.get("drum")); AheadInk.drum(ink, new Vector3f(f[0], f[1], f[2]), f[3], f[4], 1); }
        if (o.has("stands")) { float[] f = Hall.nums(o.get("stands")); AheadInk.person(ink, new Vector3f(f[0], f[1], f[2]), f[3], 1); }
        if (o.has("way")) AheadInk.course(ink, o.getAsJsonArray("way").asList().stream().map(SightShow::v).toList(), .3, o.has("on"), 1);
        if (o.has("curve")) AheadInk.curve(ink, o.getAsJsonArray("curve").asList().stream().map(SightShow::v).toArray(Vector3f[]::new), 1);
    }

    /** The words, as large as in a window at twice the size. */
    static void words(BufferedImage im, JsonObject o, Hall.Shot s, float[] eye) {
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int h = im.getHeight(), line = h / 32;
        g.setFont(new Font("PingFang SC", Font.PLAIN, h / 42));
        int pad = h / 80;
        List<TagLayout.Wish> wishes = new ArrayList<>();
        List<JsonObject> all = o.getAsJsonArray("marks").asList().stream().map(JsonElement::getAsJsonObject).filter(m -> m.has("words")).toList();
        for (int k = 0; k < all.size(); k++) {
            JsonObject m = all.get(k);
            Vector3f foot = v(m.get("at")), lo = v(m.get("lo")), hi = v(m.get("hi")), mid = new Matrix4f().rotateY((float) java.lang.Math.toRadians(m.has("turn") ? m.get("turn").getAsFloat() : 0)).transformPosition(new Vector3f(lo).add(hi).div(2)).add(foot);
            Vector4f p = s.both.transform(new Vector4f(mid.x, mid.y, mid.z, 1));
            if (p.w <= 0) continue;
            int wide = 0;
            for (JsonElement w : m.getAsJsonArray("words")) wide = java.lang.Math.max(wide, g.getFontMetrics().stringWidth(w.getAsString()));
            wishes.add(new TagLayout.Wish(k, (p.x / p.w + 1) * im.getWidth() / 2, (1 - p.y / p.w) * h / 2, wide + 2 * pad, line * m.getAsJsonArray("words").size() + pad, m.has("on") ? -1 : k));
        }
        for (TagLayout.Place at : new TagLayout().place(wishes, im.getWidth(), h, h / 40F, 20, 1)) {      // where the game puts them
            TagLayout.Wish w = wishes.stream().filter(q -> q.key().equals(at.key())).findFirst().orElseThrow();
            JsonObject m = all.get((int) at.key());
            JsonArray t = m.getAsJsonArray("words");
            int x = (int) at.x(), y = (int) at.y(), wide = (int) w.wide(), tall = (int) w.high(), side = w.x() > x + wide / 2F ? x + wide : x, end = w.y() < y ? y : y + tall;
            Color own = m.has("stop") ? new Color(Ink.STOP) : Color.WHITE;
            g.setColor(new Color(10, 14, 18, 170)); g.fillRect(x, y, wide, tall);
            g.setColor(own); g.fillRect(side - (side > x ? 2 : 0), y, 2, tall);
            g.setStroke(new BasicStroke(1.5F)); g.drawLine(side, end, (int) w.x(), (int) w.y());
            for (int i = 0; i < t.size(); i++) {
                g.setColor(i == 0 ? Color.WHITE : i == 1 ? m.has("stop") ? own : new Color(0x9AA6AE) : new Color(0xD5DCE0));
                g.drawString(t.get(i).getAsString(), x + pad, y + line * i + line * 7 / 8);
            }
        }
    }
}
