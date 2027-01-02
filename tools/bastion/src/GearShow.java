// SPDX-License-Identifier: Apache-2.0
import com.google.gson.*;
import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.bastion.view.*;
import java.util.*;
import org.joml.*;

/**
 * A wall of weapons in an offline picture: the same places, the same shutters and the same handover as in the game.
 * {"at": [x, y, z], "yaw": degrees, "open": 0..1, "gear": ["electric_rifle:rifle", ...], "job": {"take": 1, "trade": 0, "ticks": 18, "place": 1, "t": 9, "what": "...", "hand": [x, y, z, yaw, pitch]}}
 */
final class GearShow {
    /** Frames of things and, in ink, the units. */
    static Ink show(JsonObject o, List<JsonObject> out) {
        float[] at = Hall.nums(o.get("at"));
        float open = o.get("open").getAsFloat(), yaw = (float) java.lang.Math.toRadians(o.get("yaw").getAsFloat());
        Matrix4f wall = new Matrix4f().translate(at[0], at[1], at[2]).rotateY(yaw);
        JsonArray gear = o.getAsJsonArray("gear");
        JsonObject job = o.has("job") ? o.getAsJsonObject("job") : null;
        Ink ink = new Ink(0, 0, 0);
        float[] carriers = new float[GearWall.PLACES];
        int busy = -1;
        if (job != null) {
            busy = job.get("place").getAsInt();
            String what = job.get("what").getAsString();
            Vector3f lo = new Vector3f(), hi = new Vector3f();
            box(what, lo, hi);
            float[] h = Hall.nums(job.get("hand"));
            Matrix4f hand = new Matrix4f().translate(h[0], h[1], h[2]).rotateY((float) java.lang.Math.toRadians(h[3])).rotateX((float) java.lang.Math.toRadians(h[4]));
            boolean take = job.get("take").getAsInt() > 0;
            Handover go = new Handover(take, job.has("trade"), job.get("ticks").getAsFloat(), busy, lo, hi).at(job.get("t").getAsFloat(), wall, hand);
            go.ink(ink, true);
            carriers[busy] = go.out;
            if (go.carried) out.add(thing(what, go.thing));
            else if (take) out.add(thing(what, hand));
            if (!take && !go.carried) busy = -1;
        } else for (int c = 0; c < 8; c++) {
            float[] h = GearWall.homes(wall, c);
            for (int i = 0; i < Grip.CORNER; i++) ink.unit(h[i * 3], h[i * 3 + 1], h[i * 3 + 2], wall.getNormalizedRotation(new Quaternionf()), Grip.SIZE, 0, .25F);
        }
        StringBuilder moves = new StringBuilder();
        JsonObject pose = new JsonObject();
        for (int p = 0; p < GearWall.PLACES; p++) {
            String what = p < gear.size() && !gear.get(p).isJsonNull() && p != busy ? gear.get(p).getAsString() : null;
            boolean deep = false;
            if (what != null) {
                Vector3f lo = new Vector3f(), hi = new Vector3f();
                box(what, lo, hi);
                deep = GearWall.deep(lo, hi);
                if (open > 0 || deep) out.add(thing(what, new Matrix4f(wall).mul(GearWall.lies(p, lo, hi, carriers[p])).scale(GearWall.size(lo, hi))));
            }
            for (int b = 0; b < GearWall.BLADES; b++) { pose.add("move_s" + p + b, row(0, GearWall.drawn(deep ? 1 : open, b) * 16, 0)); moves.append("move_s").append(p).append(b).append(','); }
            pose.add("move_c" + p, row(0, 0, carriers[p] * GearWall.OUT * 16));
            moves.append("move_c").append(p).append(',');
        }
        JsonObject w = new JsonObject();
        w.addProperty("m", "gear_wall");
        w.add("mat", mat(new Matrix4f(wall).scale(1 / 16F)));
        w.add("at", row(at[0] + .6F * (float) java.lang.Math.sin(yaw), at[1] + 2, at[2] + .6F * (float) java.lang.Math.cos(yaw)));
        w.add("pose", pose);
        w.addProperty("only", moves.toString());
        out.add(w);
        return ink;
    }

    /** Parts of a module where they are: {"k": "landing", "at": [x, y, z], "yaw": degrees, "only": "move_p", "lit": [x, y, z]}. */
    static JsonObject part(JsonObject o) {
        float[] at = Hall.nums(o.get("at"));
        ArmsModel model = Hall.model(o.get("k").getAsString());
        float size = model.data.containsKey("size") ? model.data.get("size")[0] : 1;
        JsonObject w = new JsonObject();
        w.addProperty("m", o.get("k").getAsString());
        w.add("mat", mat(new Matrix4f().translate(at[0], at[1], at[2]).rotateY((float) java.lang.Math.toRadians(o.get("yaw").getAsFloat())).scale(size / 16)));
        w.add("at", o.has("lit") ? o.get("lit") : o.get("at"));
        w.add("only", o.get("only"));
        return w;
    }

    /** The leaves of a way through: {"k": "gate", "at": [x, y, z], "yaw": degrees, "open": 0..1}. */
    static JsonObject leaves(JsonObject o) {
        String kind = o.get("k").getAsString();
        float[] at = Hall.nums(o.get("at"));
        float open = o.get("open").getAsFloat(), yaw = (float) java.lang.Math.toRadians(o.get("yaw").getAsFloat());
        Leaves l = Leaves.of(kind);
        ArmsModel model = Hall.model(kind);
        float size = model.data.containsKey("size") ? model.data.get("size")[0] : 1;      // a large one is written down small
        JsonObject pose = new JsonObject();
        StringBuilder moves = new StringBuilder();
        for (int p = 0; p < l.plates(); p++) for (int s = -1; s < 2; s += 2) {
            float d = l.gone(open, p) * 16 * s / size;
            String n = "move_" + (s > 0 ? "r" : "l") + p;
            pose.add(n, l.roof() ? row(0, 0, d) : row(d, 0, 0));
            moves.append(n).append(',');
        }
        if (l.pin() > 0) { pose.add("move_k", row(0, l.drawn(open) * 16 / size, 0)); moves.append("move_k,"); }
        JsonObject w = new JsonObject();
        w.addProperty("m", kind);
        w.add("mat", mat(new Matrix4f().translate(at[0], at[1], at[2]).rotateY(yaw).scale(size / 16)));
        float front = l.roof() ? 0 : .7F;
        w.add("at", row(at[0] + front * (float) java.lang.Math.sin(yaw), at[1] + (l.roof() ? -1 : 2), at[2] + front * (float) java.lang.Math.cos(yaw)));
        w.add("pose", pose);
        w.addProperty("only", moves.toString());
        return w;
    }

    /** What somebody holds, or what flies by itself: {"what": "quantum_saber:saber", "hand": [x, y, z, yaw, pitch]}. */
    static JsonObject held(JsonObject o) {
        float[] h = Hall.nums(o.get("hand"));
        return thing(o.get("what").getAsString(), new Matrix4f().translate(h[0], h[1], h[2]).rotateY((float) java.lang.Math.toRadians(h[3])).rotateX((float) java.lang.Math.toRadians(h[4])));
    }

    private static JsonArray row(float... v) { JsonArray a = new JsonArray(); for (float f : v) a.add(f); return a; }
    private static JsonArray mat(Matrix4f m) { return row(m.get(new float[16])); }

    private static JsonObject thing(String what, Matrix4f at) {
        String[] n = what.split(":");
        JsonObject o = new JsonObject();
        Matrix4f m = new Matrix4f(at).scale(1 / 16F).mul(Actor.held(Hall.model(n[0]), n[1]));
        o.addProperty("m", n[0]);
        o.add("mat", mat(m));
        Vector3f p = at.getTranslation(new Vector3f());
        o.add("at", row(p.x, p.y, p.z));
        return o;
    }

    /** As the game measures it ({@code client.armament.Arms}), in blocks. */
    private static void box(String what, Vector3f lo, Vector3f hi) {
        String[] n = what.split(":");
        ArmsModel m = Hall.model(n[0]);
        Matrix4f held = Actor.held(m, n[1]), at = new Matrix4f();
        Matrix4f[] parts = new Matrix4f[m.parts.size()];
        m.pose(new float[Gear.COUNT], parts);
        lo.set(1e9F); hi.set(-1e9F);
        Vector3f v = new Vector3f();
        for (ArmsModel.Part p : m.parts) {
            held.mul(parts[p.index], at);
            if (java.lang.Math.abs(at.determinant3x3()) < 1e-4F) continue;
            for (float[] f : p.faces) for (int i = 0; i < 20; i += 5) { at.transformPosition(v.set(f[i], f[i + 1], f[i + 2])); lo.min(v); hi.max(v); }
        }
        lo.mul(1 / 16F); hi.mul(1 / 16F);
    }
}
