import com.miophas.singularity_iteration.common.advent.*;
import com.google.gson.*;
import com.sun.net.httpserver.*;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * 0.1.11.463: the offline armoury. It runs the choreography classes of the mod itself (no game, no copy of the maths) on a figure that
 * moves as a player can move, and gives every frame to the page. GET /frames?suit=&formation=&tempo=&scene=&seed=...; POST /shot/NAME
 * keeps a picture in build/advent.
 */
public final class Lab {
    static final Path ROOT = Path.of("").toAbsolutePath(), MODELS = ROOT.resolve("src/main/resources/assets/mio_icif/armor_models"), PAGE = ROOT.resolve("tools/advent/page"), OUT = ROOT.resolve("build/advent");
    static final String[] PIECES = {"boots", "leggings", "chestplate", "helmet"};
    static final Map<String, Assembly> CACHE = new HashMap<>();

    static synchronized Assembly assembly(String model) {
        return CACHE.computeIfAbsent(model, m -> {
            try (Reader plan = Files.newBufferedReader(MODELS.resolve("assembly/" + m + ".json"))) {
                return Assembly.read(plan, meshes(m));
            } catch (IOException x) {
                throw new UncheckedIOException(x);
            }
        });
    }

    /** The faces of a model by its parts: 4 x (x y z u v). */
    static Map<String, float[][]> meshes(String model) {
        try (Reader mesh = Files.newBufferedReader(MODELS.resolve(model + ".json"))) {
            Map<String, float[][]> parts = new HashMap<>();
            for (var e : JsonParser.parseReader(mesh).getAsJsonObject().getAsJsonObject("parts").entrySet()) {
                JsonArray a = e.getValue().getAsJsonArray();
                float[][] q = new float[a.size()][20];
                for (int i = 0; i < q.length; i++) for (int k = 0; k < 20; k++) q[i][k] = a.get(i).getAsJsonObject().getAsJsonArray("v").get(k).getAsFloat();
                parts.put(e.getKey(), q);
            }
            return parts;
        } catch (IOException x) {
            throw new UncheckedIOException(x);
        }
    }

    /** What the figure does: feet, yaw, lean and the swing of its limbs at a time in ticks. */
    record Move(Vector3d feet, float yaw, float pitch, float roll, float[] limbs) { }

    /** Scenes: where the wearer is and how it moves. Each tick is one step of the movement of the game. */
    static final class Scene {
        final String name;
        final Random random = new Random(7);
        final List<Move> ticks = new ArrayList<>();
        Vector3d start = new Vector3d(-11, 1.4, -8);

        Scene(String name, int before, int after, float amount) {
            this.name = name;
            Vector3d p = new Vector3d(), v = new Vector3d();
            float yaw = 0, pitch = 0, roll = 0, walk = 0, swing = 0;
            if (name.equals("fall")) { p.y = 900; v.y = -1.2; start = new Vector3d(-26, 914, -14); }
            if (name.equals("fly") || name.equals("turn")) { p.y = 40; v.z = 1.6 * amount; start = new Vector3d(-30, 52, -26); }
            if (name.equals("rack")) start = new Vector3d(0, 1.2, 3.4);
            if (name.equals("close")) start = new Vector3d(-1.5, 0.5, -14);
            for (int t = -before; t <= after; t++) {
                float l = 0;
                switch (name) {
                    case "walk" -> v.set(0, 0, 0.21 * amount);
                    case "run" -> v.set(0, 0, 0.28 * amount);
                    case "dodge" -> { int leg = Math.floorDiv(t, 11); double a = new Random(leg * 31L + 5).nextDouble() * 6.28; v.lerp(new Vector3d(Math.sin(a) * 0.5 * amount, 0, Math.cos(a) * 0.5 * amount), 0.45); }
                    case "jump" -> { v.y = (v.y - 0.08) * 0.98; if (p.y + v.y <= 0) { v.y = 0; p.y = 0; if (Math.floorMod(t, 16) == 0) v.y = 0.42; } v.z = 0.22 * amount; }
                    case "fall" -> { v.y = (v.y - 0.08) * 0.98; v.x = 0.05; }
                    case "fly" -> v.set(0.15 * Math.sin(t * 0.03) * amount, 0.1 * Math.cos(t * 0.05), 1.6 * amount);
                    case "turn" -> { double a = t < 0 ? 0 : t < 7 ? t * 0.3 : t < 24 ? 2.1 : 2.1 - Math.min(1, (t - 24) / 7.0) * 3.4; v.set(Math.sin(a) * 1.6 * amount, t > 24 && t < 40 ? 0.6 : 0, Math.cos(a) * 1.6 * amount); }
                    case "teleport" -> { if (t == 0) p.add(40, 12, 0); v.zero(); }
                    default -> v.zero();
                }
                p.add(v);
                double flat = Math.hypot(v.x, v.z);
                boolean air = name.equals("fly") || name.equals("turn") || name.equals("fall");
                if (flat > 0.02 && !name.equals("fall")) yaw += Curve.turn(yaw, (float) Math.atan2(v.x, v.z)) * (air ? 0.5F : 0.35F);
                float wantPitch = name.equals("fall") ? 0.55F : air ? (float) Math.min(1.15, flat * 0.72) : 0;
                pitch += (wantPitch - pitch) * 0.2F;
                swing += (air ? 0 : (float) Math.min(1, flat * 4)) * 0.4F - swing * 0.4F;
                walk += (float) flat * 4 * 0.6662F;
                float s = (float) Math.sin(walk) * swing, flail = name.equals("fall") ? 1 : 0;
                float[] limbs = new float[18];
                limbs[6] = -s * 1.0F - flail * 0.5F; limbs[8] = flail * 1.1F + (air && flail == 0 ? 0.25F : 0.04F);
                limbs[9] = s * 1.0F - flail * 0.5F; limbs[11] = -limbs[8];
                limbs[12] = s * 1.3F + flail * 0.35F; limbs[14] = flail * 0.12F;
                limbs[15] = -s * 1.3F + flail * 0.1F; limbs[17] = -flail * 0.12F;
                limbs[0] = air ? -pitch * 0.7F : 0.03F * (float) Math.sin(t * 0.1);
                ticks.add(new Move(new Vector3d(p), yaw, pitch, roll, limbs));
            }
            if (name.equals("walk") || name.equals("run") || name.equals("dodge") || name.equals("jump")) start = new Vector3d(p.x * 0.2 - 12, 1.4, p.z * 0.2 - 8);
        }

        void body(float at, Body b) {
            int i = Math.max(0, Math.min(ticks.size() - 2, (int) Math.floor(at)));
            float f = Math.max(0, Math.min(1, at - i));
            Move m = ticks.get(i), n = ticks.get(i + 1);
            float yaw = m.yaw + Curve.turn(m.yaw, n.yaw) * f, pitch = Curve.mix(m.pitch, n.pitch, f);
            float[][] pivot = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};
            for (int k = 0; k < 6; k++) {
                b.joint[k].identity().translate(0, 1, 0).rotateY(yaw).rotateX(pitch).translate(0, -1, 0).rotateY((float) Math.PI).scale(-Body.SCALE, -Body.SCALE, Body.SCALE).translate(0, -1.501F, 0)
                    .translate(pivot[k][0] / 16, pivot[k][1] / 16, pivot[k][2] / 16)
                    .rotateZYX(Curve.mix(m.limbs[k * 3 + 2], n.limbs[k * 3 + 2], f), Curve.mix(m.limbs[k * 3 + 1], n.limbs[k * 3 + 1], f), Curve.mix(m.limbs[k * 3], n.limbs[k * 3], f));
            }
            b.settle();
        }

        Vector3d feet(float at) {
            int i = Math.max(0, Math.min(ticks.size() - 2, (int) Math.floor(at)));
            return new Vector3d(ticks.get(i).feet).lerp(ticks.get(i + 1).feet, Math.max(0, Math.min(1, at - i)));
        }
    }

    static final int ROW = 14;

    /** One call, worked out from the first tick to the last: a header in JSON, a zero byte to a multiple of four, and the numbers. */
    static byte[] frames(Map<String, String> q) {
        String suit = q.getOrDefault("suit", "quantum"), sceneName = q.getOrDefault("scene", "stand"), old = q.getOrDefault("old", "");
        Tempo tempo = Tempo.valueOf(q.getOrDefault("tempo", "STANDARD"));
        Route route = suit.equals("nano") ? Route.NANO : suit.equals("apex") ? Route.ECLIPSE : Route.QUANTUM;
        if (q.containsKey("route")) route = Route.valueOf(q.get("route"));
        Formation formation = Formation.valueOf(q.getOrDefault("formation", "FLIGHT"));
        int seed = Integer.parseInt(q.getOrDefault("seed", "1")), detail = Integer.parseInt(q.getOrDefault("detail", "2")), rate = Integer.parseInt(q.getOrDefault("rate", "2"));
        Plan plan = new Plan(route, formation, tempo, seed, tempo.settle);
        int[] order = plan.formation().order();
        int after = tempo.lead + tempo.longest + 6 * tempo.stagger + tempo.settle + 40;
        Scene scene = new Scene(sceneName, 20, after, Float.parseFloat(q.getOrDefault("amount", "1")));
        double length = scene.start.distance(scene.feet(20));
        if (sceneName.equals("walk") || sceneName.equals("run")) length = 14;
        int flight = tempo.flight(length);
        float[] contact = new float[4], last = new float[4];
        Choreography[] c = new Choreography[4], gone = new Choreography[4];
        float end = 0;
        for (int i = 0, turn = 0; i < 6; i++) {
            int piece = order[i];
            if (piece > 3) continue;
            contact[piece] = tempo.lead + turn++ * tempo.stagger + flight;
        }
        float close = 0;
        for (int k = 0; k < 4; k++) close = Math.max(close, contact[k] + tempo.settle);
        for (int k = 0; k < 4; k++) {
            int settle = k == Formation.CHEST && plan.formation().order()[0] == Formation.CHEST ? (int) Math.max(tempo.settle, close - tempo.settle * 0.5F - contact[k]) : tempo.settle;      // the chest stays open until the legs are on
            c[k] = new Choreography(assembly((suit.equals("apex") ? "quantum_apex" : suit) + "_" + PIECES[k]), plan.settle(settle), detail);
            last[k] = contact[k] + c[k].schedule.last;
            if (!old.isEmpty()) gone[k] = new Choreography(assembly((old.equals("apex") ? "quantum_apex" : old) + "_" + PIECES[k]), new Plan(old.equals("nano") ? Route.NANO : old.equals("apex") ? Route.ECLIPSE : Route.QUANTUM, Formation.FLIGHT, tempo, seed + 9, tempo.settle), detail);
            end = Math.max(end, last[k]);
        }
        int count = (int) ((end + 16) * rate), parts = 0, before = 0;
        for (Choreography k : c) parts += k.assembly.parts.size();
        for (Choreography k : gone) if (k != null) before += k.assembly.parts.size();
        int width = 3 + 42 + 4 * 7 + (parts + before) * ROW;
        ByteBuffer out = ByteBuffer.allocate(count * width * 4).order(ByteOrder.LITTLE_ENDIAN);
        FloatBuffer f = out.asFloatBuffer();
        Follow follow = new Follow();
        Body b = new Body();
        Choreography.Place place = new Choreography.Place();
        int stepped = -1;
        Vector3f from = new Vector3f();
        Quaternionf turn = new Quaternionf();
        Vector3d start = new Vector3d(scene.start);
        for (int frame = 0; frame < count; frame++) {
            float t = frame / (float) rate, at = t + 20;
            while (stepped < (int) Math.floor(at) + 1) {
                Vector3d p = scene.feet(Math.max(0, ++stepped));
                follow.step(p.x, p.y, p.z);
                start.add(follow.jump.x, follow.jump.y, follow.jump.z);
            }
            Vector3d feet = scene.feet(at);
            scene.body(at, b);
            b.floor = feet.y < 1e-3 || sceneName.equals("teleport") ? 0 : feet.y < 3 ? (float) -feet.y : Float.NEGATIVE_INFINITY;
            float partial = at - (float) Math.floor(at);
            follow.trail(partial, b.trail);
            follow.flow(partial, b.flow);
            f.put((float) feet.x).put((float) feet.y).put((float) feet.z);
            for (int k = 0; k < 6; k++) {
                Body.turn(b.joint[k], turn);
                f.put(b.joint[k].m30()).put(b.joint[k].m31()).put(b.joint[k].m32()).put(turn.x).put(turn.y).put(turn.z).put(turn.w);
            }
            from.set(start.x - feet.x, start.y - feet.y, start.z - feet.z);
            FloatBuffer bundles = f.slice();
            f.position(f.position() + 28);
            for (int k = 0; k < 4; k++) {
                float fly = Course.fly((int) (contact[k] - tempo.lead), c[k].plan.settle()), since = t - (contact[k] - fly), u = since / fly;
                Course.bundle(plan, k, b, from, fly, u, b.bundle, b.bundleTurn);
                bundles.put(b.bundle.x).put(b.bundle.y).put(b.bundle.z).put(b.bundleTurn.x).put(b.bundleTurn.y).put(b.bundleTurn.z).put(b.bundleTurn.w);
                for (int i = 0; i < c[k].assembly.parts.size(); i++) row(f, c[k].at(i, t - contact[k], b, place), since > -6);
            }
            for (int k = 0; k < 4; k++) if (gone[k] != null) {
                float since = t - contact[k], ticks = 13 * Math.max(0.5F, gone[k].schedule.scale) + 5;
                float u = Curve.span(since, 5, 5 + 28);
                new Vector3f(from).normalize(1.9F).add(0, 1.9F, 0).lerp(from, u * u, b.bundle);
                b.bundleTurn.set(b.stage);
                for (int i = 0; i < gone[k].assembly.parts.size(); i++) {
                    if (since < 0) { gone[k].at(i, 999, b, place); } else gone[k].leaving(i, since, ticks, b, place);
                    row(f, place, since < 32);
                }
            }
        }
        JsonObject head = new JsonObject();
        head.addProperty("rate", rate); head.addProperty("frames", count); head.addProperty("width", width); head.addProperty("row", ROW); head.addProperty("end", end);
        head.addProperty("suit", suit); head.addProperty("old", old); head.addProperty("route", route.name()); head.addProperty("formation", formation.name()); head.addProperty("scene", sceneName); head.addProperty("tempo", tempo.name());
        head.add("contact", new Gson().toJsonTree(contact)); head.add("last", new Gson().toJsonTree(last));
        JsonArray locks = new JsonArray();
        for (int k = 0; k < 4; k++) for (Assembly.Part p : c[k].assembly.parts) {
            JsonObject o = new JsonObject();
            o.addProperty("piece", PIECES[k]); o.addProperty("id", p.id); o.addProperty("leave", contact[k] + c[k].schedule.leave[p.index]); o.addProperty("swing", contact[k] + c[k].schedule.swing[p.index]); o.addProperty("lock", contact[k] + c[k].schedule.lock[p.index]); o.addProperty("grows", p.kind == Assembly.Kind.LINING || route == Route.NANO && !c[k].carries(p));
            o.add("source", new Gson().toJsonTree(new float[]{c[k].source(p).x, c[k].source(p).y, c[k].source(p).z}));
            locks.add(o);
        }
        head.add("parts", locks);
        byte[] h = head.toString().getBytes(StandardCharsets.UTF_8);
        int pad = (4 - (h.length + 4) % 4) % 4;
        ByteBuffer all = ByteBuffer.allocate(4 + h.length + pad + out.capacity()).order(ByteOrder.LITTLE_ENDIAN);
        all.putInt(h.length + pad).put(h);
        for (int i = 0; i < pad; i++) all.put((byte) ' ');
        all.put(out);
        return all.array();
    }

    static void row(FloatBuffer f, Choreography.Place p, boolean there) {
        f.put(p.pos.x).put(p.pos.y).put(p.pos.z).put(p.turn.x).put(p.turn.y).put(p.turn.z).put(p.turn.w).put(p.size).put(p.stock).put(p.open).put(p.spread)
            .put(Math.min(p.front, 999)).put(p.blow).put((p.there && there ? 1 : 0) + (p.home ? 2 : 0));
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 0) {      // one call into a file
            Files.createDirectories(OUT);
            Files.write(OUT.resolve(args[0]), frames(query(args[1])));
            return;
        }
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8463), 0);
        server.createContext("/", x -> {
            String path = x.getRequestURI().getPath();
            byte[] body;
            int code = 200;
            try {
                if (path.equals("/fx")) {
                    body = light(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
                } else if (x.getRequestMethod().equals("POST")) {
                    Files.createDirectories(OUT);
                    Path to = OUT.resolve(path.startsWith("/shot/film/") ? path.substring(6) : Path.of(path).getFileName().toString()).normalize();
                    if (!to.startsWith(OUT)) throw new IOException(path);
                    Files.createDirectories(to.getParent());
                    Files.write(to, x.getRequestBody().readAllBytes());
                    body = new byte[0];
                } else if (path.equals("/frames")) {
                    body = frames(query(x.getRequestURI().getQuery()));
                } else if (path.equals("/hand")) {
                    body = HandLab.hand(query(x.getRequestURI().getQuery()));
                } else if (path.equals("/hands")) {
                    try (var all = Files.list(HandLab.HELD)) { body = new Gson().toJson(all.map(f -> f.getFileName().toString().replace(".json", "")).sorted().toList()).getBytes(StandardCharsets.UTF_8); }
                } else {
                    Path home = path.startsWith("/data/") ? OUT : path.startsWith("/textures/") || path.startsWith("/shaders/") ? MODELS.getParent() : PAGE, file = home.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
                    if (!file.startsWith(home) || !Files.isRegularFile(file)) { code = 404; body = new byte[0]; } else {
                        body = Files.readAllBytes(file);
                        x.getResponseHeaders().set("Content-Type", path.endsWith(".js") ? "text/javascript; charset=utf-8" : path.endsWith(".png") ? "image/png" : "text/html; charset=utf-8");
                    }
                }
            } catch (RuntimeException | IOException e) {
                e.printStackTrace();
                code = 500;
                body = String.valueOf(e).getBytes(StandardCharsets.UTF_8);
            }
            x.getResponseHeaders().set("Cache-Control", "no-store");
            x.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
            if (body.length > 0) x.getResponseBody().write(body);
            x.close();
        });
        server.start();
        System.out.println("http://127.0.0.1:8463/");
    }

    /** The light of the weapons, drawn by the mod (tools/advent/fx); nothing, when the mod has not been compiled. */
    private static String light(String asked) {
        try {
            return (String) Class.forName("FxLab").getMethod("draw", String.class).invoke(null, asked);
        } catch (ClassNotFoundException e) {
            return "[]";
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException(e.getCause() == null ? e : e.getCause());
        }
    }

    static Map<String, String> query(String q) {
        Map<String, String> m = new HashMap<>();
        if (q != null) for (String s : q.split("&")) { int i = s.indexOf('='); if (i > 0) m.put(s.substring(0, i), s.substring(i + 1)); }
        return m;
    }
}
