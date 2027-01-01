// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.advent.hand.Channel;
import com.miophas.singularity_iteration.common.advent.hand.Hold;
import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.464: the things in the hand for the page hand.html: the same Rig, Motion and Hold as in the game, driven by a written part
 * instead of a player. GET /hand?name=&scene=&side=&length= : the faces once, then every frame.
 */
final class HandLab {
    private HandLab() {}

    static final Path HELD = Path.of("").toAbsolutePath().resolve("src/main/resources/assets/mio_icif/handheld");
    /** Pictures a second; a blow needs more than the rest. */
    private static int rate(Map<String, String> q) { return Integer.parseInt(q.getOrDefault("rate", "30")); }

    static Rig rig(String name) throws IOException {
        return new Rig(name, JsonParser.parseString(Files.readString(HELD.resolve(name + ".json"))).getAsJsonObject());
    }

    /** What the player does in second {@code s}. */
    static void play(String scene, float s, Motion.Input in) {
        in.works = in.bites = in.uses = in.open = in.aims = false;
        in.draw = in.wide = in.mode = in.yawRate = in.pitchRate = 0;
        in.energy = 0.8F;
        switch (scene) {
            case "work" -> { in.works = s > 0.6F && s < 3; in.bites = s > 0.9F && s < 2.8F; }
            case "wide" -> { in.wide = s > 0.7F ? 1 : 0; in.works = s > 1.3F; in.bites = s > 1.6F; }
            case "use" -> { in.aims = in.uses = s > 0.6F && s < 2.8F; in.draw = Math.max(0, Math.min(1, in.uses ? (s - 0.6F) / 1.2F : 0)); }
            case "stroke" -> in.strokes = s < 0.6F ? 0 : 1 + (int) ((s - 0.6F) / 0.8F);
            case "shoot" -> { in.aims = s > 0.6F && s < 3; in.shots = s < 0.9F ? 0 : Math.min(3, 1 + (int) ((s - 0.9F) / 0.5F)); in.open = in.aims; }
            case "swing" -> { in.strokes = s < 0.6F ? 0 : Math.min(4, 1 + (int) ((s - 0.6F) / 0.4F)); in.open = true; }
            case "toggle" -> in.open = s > 0.6F && s < 3;
            case "modes" -> in.mode = (float) Math.floor(s / 0.8F);
            case "turn" -> { in.yawRate = s > 0.6F && s < 1 ? 500 : s > 1.6F && s < 2 ? -500 : 0; in.pitchRate = s > 2.4F && s < 2.7F ? 300 : 0; }
            case "drain" -> in.energy = Math.max(0, 1 - s / 3);
            default -> { }
        }
    }

    static byte[] hand(Map<String, String> q) throws IOException {
        Rig rig = rig(q.getOrDefault("name", "item_tool_iron_driller"));
        String scene = q.getOrDefault("scene", "idle");
        boolean right = !"left".equals(q.get("side")), drawn = "1".equals(q.get("draw"));
        int rate = rate(q);
        float length = Float.parseFloat(q.getOrDefault("length", "3.6"));
        JsonObject out = new JsonObject();
        Gson gson = new Gson();
        JsonArray groups = new JsonArray();
        for (Rig.Group g : rig.groups) {
            JsonObject o = new JsonObject();
            o.addProperty("name", g.name);
            o.addProperty("links", g.belt == null ? 0 : g.belt.count);
            o.add("quads", gson.toJsonTree(flat(g.quads)));
            JsonArray lamps = new JsonArray();
            for (Rig.Lamp l : g.lamps) lamps.add(gson.toJsonTree(flat(l.quads)));
            o.add("lamps", lamps);
            groups.add(o);
        }
        out.add("groups", groups);
        out.add("lo", gson.toJsonTree(rig.lo));
        out.add("hi", gson.toJsonTree(rig.hi));
        out.addProperty("rate", rate);
        out.addProperty("hands", rig.hold.hands);
        out.addProperty("right", right);
        Motion m = new Motion();
        if (drawn) m.draw();
        Motion.Input in = new Motion.Input();
        JsonArray frames = new JsonArray();
        Matrix4f[] at = null;
        Matrix4f link = new Matrix4f();
        for (int f = 0; f <= length * rate; f++) {
            play(scene, f / (float) rate, in);
            in.crosses = rig.hold.strikes;
            m.step(f == 0 ? 0 : 1F / rate, rig.motor, in);
            at = rig.pose(m.ch, at);
            JsonObject o = new JsonObject();
            JsonArray g = new JsonArray(), lamps = new JsonArray();
            for (int i = 0; i < rig.groups.length; i++) {
                Rig.Group grp = rig.groups[i];
                JsonArray here = new JsonArray();
                if (grp.shown(m.ch)) {
                    if (grp.belt == null) here.add(mat(at[i]));
                    else for (int k = 0; k < grp.belt.count; k++) here.add(mat(rig.link(at[i], grp, m.ch, k, link)));
                }
                g.add(here);
                JsonArray c = new JsonArray();
                for (Rig.Lamp l : grp.lamps) c.add(l.color(l.level(m.ch)) & 0xFFFFFF);
                lamps.add(c);
            }
            o.add("g", g);
            o.add("lamps", lamps);
            o.addProperty("heat", m.ch[Channel.HEAT.ordinal()]);
            Matrix4f first = rig.hold.first(m, 0, right ? 1 : -1);
            o.add("first", mat(first));
            int side = right ? 1 : -1;
            JsonObject ends = new JsonObject();
            for (String end : rig.sockets.keySet()) { Vector3f p = rig.socket(end, at); ends.add(end, gson.toJsonTree(new float[]{p.x, p.y, p.z})); }
            o.add("ends", ends);
            o.addProperty("cuts", m.cuts(rig.motor));
            o.add("main", mat(rig.hold.reach(first.transformPosition(rig.hold.palm(side)), right, true, false)));
            Vector3f fore = rig.hold.fore(rig, at, side);
            float grips = rig.hold.grips(m.ch);
            if (fore != null && grips > 0) o.add("other", mat(new Matrix4f().translate(0, grips - 1, 0).mul(rig.hold.reach(first.transformPosition(fore), !right, false, false))));
            o.add("third", mat(rig.hold.third(m.ch, right ? 1 : -1)));
            float yaw = rig.hold.body(m.ch, side, true), c5 = 5 * (float) Math.cos(yaw), s5 = side * 5 * (float) Math.sin(yaw);
            float[] shoulders = {-side * c5, 2, s5, side * c5, 2, -s5};
            float[] arms = rig.hold.arms(rig, m.ch, at, Float.parseFloat(q.getOrDefault("look", "0")), 0, right, shoulders, new float[6]);
            o.addProperty("carries", rig.hold.carries(m.ch));
            o.addProperty("swing", rig.hold.steady || rig.hold.strikes ? 0 : m.ch[Channel.SWING.ordinal()]);
            o.addProperty("twist", yaw);
            JsonArray a = new JsonArray();
            for (int i = 0; i < 6; i++) a.add(Float.isNaN(arms[i]) ? -99 : i < 3 ? arms[i] : arms[i] * grips);
            o.add("arms", a);
            frames.add(o);
        }
        out.add("frames", frames);
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static float[] flat(float[][] quads) {
        float[] out = new float[quads.length * 23];
        for (int i = 0; i < quads.length; i++) System.arraycopy(quads[i], 0, out, i * 23, 23);
        return out;
    }

    private static JsonArray mat(Matrix4f m) {
        JsonArray a = new JsonArray();
        for (float v : m.get(new float[16])) a.add(Math.round(v * 1e5F) / 1e5F);
        return a;
    }
}
