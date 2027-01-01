// SPDX-License-Identifier: Apache-2.0
import com.google.gson.*;
import com.miophas.singularity_iteration.common.client.machine.rig.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * Moves machines for the offline pictures with the classes that move them in the game. One question a line, one answer a line:
 * {@code {"rig": {...}, "id": 1, "script": [[0, {"run": true, "load": 1}], ...], "times": [0, 0.05, ...]}} gives for each time what
 * is seen of each part: null, or twelve numbers of its place, its colour and its own light (and for goods: their shape and their tones). {@code {"rig": .., "still": true}}
 * gives the part as it stands in the chunk mesh of the running machine (false: of the resting one).
 */
public final class RigLab {
    public static void main(String[] args) throws IOException {
        var in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        var out = new PrintStream(new FileOutputStream(FileDescriptor.out), false, StandardCharsets.UTF_8);
        for (String line; (line = in.readLine()) != null; ) {
            JsonObject job = JsonParser.parseString(line).getAsJsonObject();
            RigDef rig = RigDef.parse(job.getAsJsonObject("rig"));
            JsonArray frames = new JsonArray();
            if (job.has("still")) {
                frames.add(frame(rig, RigBody.still(rig, job.get("still").getAsBoolean()), true, true));
            } else {
                RigBody body = new RigBody(rig, job.has("id") ? job.get("id").getAsLong() : 1);
                JsonArray script = job.getAsJsonArray("script");
                int next = 0;
                for (JsonElement e : job.getAsJsonArray("times")) {
                    double t = e.getAsDouble();
                    for (; next < script.size() && script.get(next).getAsJsonArray().get(0).getAsDouble() <= t; next++) {
                        body.advance(script.get(next).getAsJsonArray().get(0).getAsDouble());
                        JsonObject s = script.get(next).getAsJsonArray().get(1).getAsJsonObject();
                        String fault = s.has("fault") ? s.get("fault").getAsString() : "NONE";
                        body.tell(s.has("run") && s.get("run").getAsBoolean(), RigBody.Fault.valueOf(fault), num(s, "load"), num(s, "speed"), num(s, "heat"), num(s, "flow"), num(s, "level"));
                        body.tellGoods(look(s, "piece"), look(s, "product"), look(s, "fluid"), num(s, "done"));
                        JsonArray cells = s.has("cells") ? s.getAsJsonArray("cells") : new JsonArray();
                        for (int i = 0; i < 9; i++) body.tellCell(i, i < cells.size() && !cells.get(i).isJsonNull() ? look(cells.get(i).getAsJsonObject()) : null);
                    }
                    body.advance(t);
                    frames.add(frame(rig, body, false, !job.has("far")));
                }
            }
            out.println(frames);
            out.flush();
        }
    }

    private static JsonObject frame(RigDef rig, RigBody body, boolean still, boolean near) {
        JsonObject frame = new JsonObject();
        frame.addProperty("clock", body.clock());
        frame.addProperty("speed", body.speed());
        frame.addProperty("heat", body.heat());
        frame.addProperty("rests", body.rests());
        JsonArray parts = new JsonArray();
        float[] m = new float[12], light = new float[4], tones = new float[3 * Goods.TONES];
        for (RigDef.Part p : rig.parts()) {
            if (still && !p.still() || !body.shows(p, near)) {
                parts.add(JsonNull.INSTANCE);
                continue;
            }
            body.pose(p, m);
            body.light(p, light);
            JsonArray a = new JsonArray();
            for (float v : m) a.add(v);
            for (float v : light) a.add(v);
            if (p.shaped()) {
                a.add(body.form(p).name().toLowerCase(java.util.Locale.ROOT));
                body.tones(p, tones);
                for (float v : tones) a.add(v);
            }
            parts.add(a);
        }
        frame.add("parts", parts);
        return frame;
    }

    /** {@code {"form": "lump", "pixels": [0xRRGGBB, ...], "food": false}} */
    private static Goods.Look look(JsonObject o, String key) {
        return !o.has(key) || o.get(key).isJsonNull() ? null : look(o.getAsJsonObject(key));
    }

    private static Goods.Look look(JsonObject l) {
        JsonArray list = l.getAsJsonArray("pixels");
        int[] pixels = new int[list.size()];
        for (int i = 0; i < pixels.length; i++) pixels[i] = list.get(i).getAsInt();
        return new Goods.Look(Goods.Form.valueOf(l.has("form") ? l.get("form").getAsString().toUpperCase(java.util.Locale.ROOT) : "LUMP"), Goods.tones(pixels), l.has("food") && l.get("food").getAsBoolean(), Math.max(0, (float) num(l, "shine")));
    }

    private static double num(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsDouble() : -1; }
}
