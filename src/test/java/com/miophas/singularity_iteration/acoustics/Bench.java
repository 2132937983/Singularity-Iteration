// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.google.gson.Gson;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kind;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 0.1.11.452: the acoustic lab: a page with sliders that plays the engine of the game itself, block by block, without the game:
 * {@code ./gradlew acousticLab}, then http://localhost:8452. Only this computer can open it. See tools/acoustic_lab/README.md.
 */
public final class Bench {
    private static final Path PAGE = Path.of("tools/acoustic_lab/bench.html"), RENDERED = Path.of("build/acoustics"), AUDIT = Path.of("docs/dev/resonance/audio_audit.tsv");
    private static final int X = 0, Z = 8;
    private static final double EAR = Audition.EAR;

    /** What stands there and where one stands; it lives until another thing or another place is asked for. */
    private static final class Session {
        final Studio studio;
        final List<Machine> machines = new ArrayList<>();
        final Headphones ears = new Headphones(true);
        final String what, place;
        double time;
        boolean shut;

        Session(String what, int count, String place) throws IOException {
            this.what = what;
            this.place = place;
            studio = new Studio(place(place));
            if (what.startsWith("machine:")) {
                String block = studio.kinds.blocks().entrySet().stream().filter(e -> e.getValue().equals("mio_icif:" + what.substring(8))).map(Map.Entry::getKey).sorted().findFirst().orElseThrow();
                for (int i = 0; i < count; i++) machines.add(studio.machine(block.substring(block.indexOf(':') + 1), X - i / 4 * 2, 1, Z + (i % 4 * 2 + 4) % 8 - 4, false));
            }
        }

        private static Building place(String name) {
            Building b = new Building().box(-12, -1, -10, 60, 0, 26, Substance.EARTH);
            return switch (name) {
                case "hall" -> b.room(-10, 0, -4, 50, 10, 20, Substance.MASONRY);
                case "metal" -> b.room(-10, 0, -4, 50, 10, 20, Substance.METAL);
                case "wool" -> b.room(-10, 0, -4, 50, 10, 20, Substance.WOOL);
                case "cave" -> b.box(-12, 0, -10, 60, 12, 26, Substance.EARTH).box(-11, 1, 3, 59, 5, 13, Substance.AIR);
                case "wall" -> b.box(2, 1, -10, 2, 10, 26, Substance.MASONRY);
                case "door" -> b.room(-10, 0, -4, 2, 8, 20, Substance.MASONRY).room(2, 0, -4, 50, 8, 20, Substance.MASONRY).door(2, 1, Z, Substance.WOOD, false);
                case "water" -> b.box(-12, 1, -10, 60, 10, 26, Substance.WATER);
                default -> b;
            };
        }

        /** Half a second. */
        byte[] next(Map<String, String> ask, Map<String, Object> told) {
            studio.originals = ask.getOrDefault("original", "0").equals("1");
            boolean shut = ask.getOrDefault("shut", "0").equals("1"), on = ask.getOrDefault("on", "1").equals("1");
            if (place.equals("door") && shut != this.shut) {
                this.shut = shut;
                studio.building.door(2, 1, Z, Substance.WOOD, shut);
                studio.changed = true;
            }
            double away = number(ask, "distance", 4);
            Machine.Cause cause = switch (ask.getOrDefault("cause", "")) { case "no_power" -> Machine.Cause.NO_POWER; case "blocked" -> Machine.Cause.BLOCKED; default -> Machine.Cause.NONE; };
            for (Machine m : machines) {
                m.running = on;
                m.cause = cause;
                m.load = (float) number(ask, "load", 1);
                m.speed = (float) number(ask, "speed", -1);
                m.heat = (float) number(ask, "heat", -1);
                m.flow = (float) number(ask, "flow", -1);
                m.variant = (int) number(ask, "variant", 0);
            }
            List<float[][]> blocks = new ArrayList<>();
            for (int i = 0; i < 10; i++, time += Studio.STEP) {
                boolean own = what.startsWith("craft:") && ask.getOrDefault("own", "0").equals("1");
                studio.stand(X + 0.5 + away, EAR, Z + 0.5, Math.toRadians(180 + number(ask, "turn", 0)));
                if (what.startsWith("craft:")) {
                    // To and fro past the ear, slower at both ends.
                    double pace = number(ask, "pace", 0), way = Math.max(6, pace * 1.6), t = time * pace / way * Math.PI / 2;
                    Craft c = studio.craft(5, what.substring(6), own ? studio.x : X + 0.5, own ? EAR : 4, own ? studio.z : Z + 0.5 + (pace > 0 ? way * Math.sin(t) : 0));
                    c.own = own;
                    c.running = on;
                    c.starved = cause == Machine.Cause.NO_POWER;
                    c.variant = (int) number(ask, "variant", 0);
                    c.thrust = (float) number(ask, "load", 0.6);
                    c.boost = (float) number(ask, "boost", 0);
                    c.wear = c.bearing = c.core = c.shell = (float) number(ask, "wear", 0);
                    c.speed = own ? pace : -1;
                }
                blocks.clear();
                studio.step(blocks);
                ears.hear(blocks, studio.yaw);
            }
            short[] heard = ears.take();
            told.put("voices", studio.mixer.playing());
            told.put("scores", studio.mixer.performing());
            told.put("loudness", studio.mixer.loudness(what.startsWith("machine:") ? Mixer.PLANT : Mixer.LIVE));
            told.put("cost", 100 * studio.mixing / 1e9 / Math.max(1e-9, studio.blocks * Dsp.BLOCK / (double) Dsp.RATE));
            ByteBuffer out = ByteBuffer.allocate(heard.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            out.asShortBuffer().put(heard);
            return out.array();
        }
    }

    private static Session session;

    private static double number(Map<String, String> ask, String name, double other) {
        String value = ask.get(name);
        double number = value == null || value.isEmpty() ? other : Double.parseDouble(value);
        return Double.isFinite(number) ? number : other;
    }

    private static Map<String, String> ask(HttpExchange exchange) {
        Map<String, String> ask = new HashMap<>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null) for (String part : query.split("&")) {
            int at = part.indexOf('=');
            if (at > 0) ask.put(URLDecoder.decode(part.substring(0, at), StandardCharsets.UTF_8), URLDecoder.decode(part.substring(at + 1), StandardCharsets.UTF_8));
        }
        return ask;
    }

    private static void answer(HttpExchange exchange, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(200, body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    /** The name of the first machine of a kind. */
    private static String block(Map<String, String> blocks, Kind kind, com.google.gson.JsonObject words) {
        String id = blocks.entrySet().stream().filter(e -> e.getValue().equals(kind.name())).map(Map.Entry::getKey).sorted().findFirst().orElseThrow();
        id = id.substring(id.indexOf(':') + 1);
        for (String key : new String[] {id, id.replace('/', '.'), id.substring(id.lastIndexOf('/') + 1)}) if (words.has("block.mio_icif." + key)) return words.get("block.mio_icif." + key).getAsString();
        return kind.name();
    }

    /** All that can be heard: machines with their materials, bodies in flight, and the single sounds. */
    private static Object list() throws IOException {
        var kinds = new Studio(new Building()).kinds;
        Map<String, Object> out = new LinkedHashMap<>(), machines = new TreeMap<>(), scenes = new TreeMap<>();
        var words = com.google.gson.JsonParser.parseString(Files.readString(Studio.ASSETS.resolve("lang/zh_cn.json"))).getAsJsonObject();
        for (Kind kind : kinds.all()) {
            if (!kinds.blocks().containsValue(kind.name())) continue;
            List<String> by = new ArrayList<>();
            List<String> variants = List.of();
            for (Kind.Layer layer : kind.layers()) {
                by.add(layer.by().name().toLowerCase(java.util.Locale.ROOT));
                if (layer.sounds().size() > variants.size()) variants = layer.sounds();
            }
            machines.put(kind.name().substring(kind.name().indexOf(':') + 1), Map.of("by", by, "variants", variants, "layers", kind.layers().stream().map(l -> l.sound(0)).toList(), "name", block(kinds.blocks(), kind, words)));
        }
        out.put("machines", machines);
        out.put("crafts", kinds.crafts().stream().map(c -> c.name().substring(c.name().indexOf(':') + 1)).sorted().toList());
        for (String folder : new String[] {"new", "original"})
            if (Files.isDirectory(RENDERED.resolve(folder))) try (var files = Files.list(RENDERED.resolve(folder))) {
                files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".wav")).sorted().forEach(f -> scenes.merge(f, folder, (a, b) -> a + " " + b));
            }
        out.put("scenes", scenes);
        return out;
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 && !args[0].isEmpty() ? Integer.parseInt(args[0]) : 8452;
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", exchange -> {
            try {
                String path = exchange.getRequestURI().getPath();
                Map<String, String> ask = ask(exchange);
                if (path.equals("/")) answer(exchange, "text/html; charset=utf-8", Files.readAllBytes(PAGE));
                else if (path.equals("/list")) answer(exchange, "application/json; charset=utf-8", new Gson().toJson(list()).getBytes(StandardCharsets.UTF_8));
                else if (path.equals("/audit")) answer(exchange, "text/plain; charset=utf-8", Files.exists(AUDIT) ? Files.readAllBytes(AUDIT) : new byte[0]);
                else if (path.equals("/scene")) {
                    // A name of a file, never a path.
                    String name = ask.getOrDefault("name", ""), folder = ask.getOrDefault("of", "new").equals("original") ? "original" : "new";
                    if (!name.matches("[a-z_]+\\.wav") || !Files.exists(RENDERED.resolve(folder).resolve(name))) throw new IllegalArgumentException("no scene " + name);
                    answer(exchange, "audio/wav", Files.readAllBytes(RENDERED.resolve(folder).resolve(name)));
                } else if (path.equals("/next")) {
                    String what = ask.getOrDefault("what", "machine:macerator"), place = ask.getOrDefault("place", "hall");
                    int count = (int) Math.clamp(number(ask, "count", 1), 1, 24);
                    if (session == null || !session.what.equals(what) || !session.place.equals(place) || !session.machines.isEmpty() && session.machines.size() != count || ask.getOrDefault("fresh", "0").equals("1")) {
                        if (session != null) session.ears.close();
                        session = null;
                        session = new Session(what, count, place);
                    }
                    Map<String, Object> told = new LinkedHashMap<>();
                    byte[] sound = session.next(ask, told);
                    exchange.getResponseHeaders().set("X-Told", new Gson().toJson(told));
                    answer(exchange, "application/octet-stream", sound);
                } else {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                }
            } catch (RuntimeException | IOException e) {
                System.err.println(exchange.getRequestURI() + ": " + e);
                try { exchange.sendResponseHeaders(500, -1); } catch (IOException gone) { /* the answer had begun */ }
                exchange.close();
            }
        });
        server.start();   // no executor: one thread for everything, as the audio context belongs to one
        System.out.println("acoustic lab: http://localhost:" + port + "  (stop it with Ctrl+C)");
    }
}
