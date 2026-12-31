package lab;

import com.miophas.singularity_iteration.common.armory.mind.Budget;
import com.miophas.singularity_iteration.common.armory.mind.Tactics;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * The Wingman laboratory: runs the squad's real mind ({@code common.armory.mind}) without Minecraft.
 *
 * <pre>
 * run [scene ...] [--seeds n] [--with old,base,new]   policies over the same inputs, the table to stdout (three runs at a time)
 * time [scene ...] [--seeds n]    the same, one run at a time: only then do the times mean anything
 * tune n                          a random search for better weights of the tactics, n tries
 * trace scene new|base|old seed file   one run for the observer
 * squads n                        n squads of six at once: what a tick costs
 * export file [scene,policy,seed ...]   the observer with these runs in it, one page that needs no server
 * serve                           the observer on 127.0.0.1:8976
 * </pre>
 */
public final class Lab {
    private Lab() {}

    public static void main(String[] a) throws Exception {
        switch (a.length == 0 ? "run" : a[0]) {
            case "run" -> run(a, true);
            case "time" -> run(a, false);
            case "tune" -> tune(Integer.parseInt(a[1]));
            case "trace" -> Files.writeString(Path.of(a[4]), one(a[1], a[2], Long.parseLong(a[3]), true).trace.json());
            case "squads" -> squads(Integer.parseInt(a[1]));
            case "export" -> export(Path.of(a[1]), a.length > 2 ? java.util.Arrays.copyOfRange(a, 2, a.length) : SHOWN);
            case "serve" -> serve();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    static Sim one(String scene, String policy, long seed, boolean traced) { return one(scene, policy.equals("old") ? new Old() : new Fresh(!policy.equals("base")), seed, traced); }

    static Sim one(String scene, Policy policy, long seed, boolean traced) {
        Scene s = Scene.ALL.get(scene);
        if (s == null) throw new IllegalArgumentException("no scene " + scene + ", there are " + Scene.ALL.keySet());
        Sim sim = new Sim(s, policy, seed, traced);
        sim.run();
        return sim;
    }

    /** Runs at most three at once: the computer is not only there for this. */
    static <T> List<T> side(List<java.util.concurrent.Callable<T>> work) {
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(3)) {
            List<T> out = new ArrayList<>();
            for (var f : pool.invokeAll(work)) out.add(f.get());
            return out;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static final String[] FIGHTS = {"horde", "brutes", "boss", "archers", "fallen", "room", "calls", "lag", "run", "hurt"};

    /** What a set of weights is worth: the owner's health first, then the time a fight takes, the squad's wounds and its changes of mind. Less is better. */
    static double cost(Tactics.Weights w, int seed, int seeds) { return cost(() -> new Fresh(new Budget(Fresh.POOL), new Budget(Fresh.LOOKS), w), seed, seeds); }

    static double cost(java.util.function.Supplier<Policy> policy, int seed, int seeds) {
        double sum = 0;
        for (String f : FIGHTS) for (int i = 0; i < seeds; i++) {
            Sim s = one(f, policy.get(), seed + i, false);
            double taken = 0, sw = 0, down = 0;
            for (Drone d : s.squad) { taken += d.taken; sw += d.switches + 3 * d.flips; if (d.down) down++; }
            sum += s.ownerLost + (s.clearedAt < 0 ? s.now : s.clearedAt) / 25.0 + taken * 0.25 + down * 2 + sw * 0.12;
        }
        return sum / FIGHTS.length / seeds;
    }

    static void tune(int tries) {
        java.util.Random r = new java.util.Random(11);
        double[] best = parts(Tactics.Weights.TUNED);
        double least = cost(Tactics.Weights.TUNED, 1, 14);
        System.out.printf(Locale.ROOT, "start %.3f%n", least);
        for (int t = 0; t < tries; t += 3) {
            List<java.util.concurrent.Callable<Double>> work = new ArrayList<>();
            List<double[]> sets = new ArrayList<>();
            double wide = t < tries / 2 ? 0.45 : 0.2;
            for (int k = 0; k < 3; k++) {
                double[] p = best.clone();
                for (int i = 0; i < p.length; i++) if (r.nextInt(3) == 0) p[i] *= Math.exp(r.nextGaussian() * wide);
                sets.add(p);
                work.add(() -> cost(of(p), 1, 14));
            }
            List<Double> got = side(work);
            for (int k = 0; k < 3; k++) if (got.get(k) < least - 0.02) { least = got.get(k); best = sets.get(k); System.out.printf(Locale.ROOT, "%d: %.3f %s%n", t + k, least, of(best)); }
        }
        // on seeds the search has not seen
        double[] b = best;
        List<Double> fresh = Lab.<Double>side(List.of(() -> cost(Tactics.Weights.TUNED, 500, 24), () -> cost(of(b), 500, 24), () -> cost(Old::new, 500, 24)));
        System.out.printf(Locale.ROOT, "on other seeds: before %.3f, after %.3f, the old rules %.3f%n", fresh.get(0), fresh.get(1), fresh.get(2));
    }

    private static double[] parts(Tactics.Weights w) { return new double[] {w.enemy(), w.atOwner(), w.nearOwner(), w.struck(), w.archer(), w.weak(), w.fromGuard(), w.travel(), w.guard(), w.danger(), w.keep(), w.pledge(), w.downIn()}; }
    private static Tactics.Weights of(double[] p) { return new Tactics.Weights(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11], p[12]); }

    /** What a policy did in one scene, over all seeds. */
    static final class Row {
        int n, switches, flips, bumps, near, ownerIn, stuck, killed, spawned, friendly, blasts, down, stopped, dodges, hits, taken, cleared;
        int fell, caught, saved, darkHits;
        double fed, lostDark;
        double ownerLost, clear, idle, spent, bytes, sweeps, rays, ticks, drones, doubled;
        final List<Double> form = new ArrayList<>(), away = new ArrayList<>(), answer = new ArrayList<>(), first = new ArrayList<>();
        final List<Long> ns = new ArrayList<>();
        long worst;

        void add(Sim s) {
            n++;
            lostDark += s.lostDark; darkHits += s.darkHits;
            for (Drone d : s.squad) { if (d.fellAt >= 0) fell++; if (d.caught) caught++; if (d.home) saved++; fed += d.given / 1000; }
            near += s.near; ownerIn += s.ownerIn; killed += s.killed; spawned += s.spawned; blasts += s.blasts; ownerLost += s.ownerLost; doubled += s.doubled;
            if (s.clearedAt >= 0) { cleared++; clear += s.clearedAt; } else clear += s.now;
            for (Drone d : s.squad) { switches += d.switches; flips += d.flips; bumps += d.bumps; stuck += d.stuck; friendly += d.friendly; stopped += d.stopped; dodges += d.dodges; hits += d.hits; taken += d.taken; idle += d.chaseIdle; spent += d.spent; if (d.down) down++; }
            bytes += s.bytes; sweeps += s.sweeps; rays += s.rays; ticks += s.now; drones += (double) s.now * s.squad.size();
            worst = Math.max(worst, s.worst);
            form.addAll(s.form);
            away.addAll(s.away);
            for (int i : s.answer) answer.add((double) i);
            if (!s.answer.isEmpty()) first.add((double) s.answer.get(0));
            ns.addAll(s.tickNs.subList(Math.min(60, s.tickNs.size()), s.tickNs.size()));
        }
    }

    static double at(List<Double> l, double q) { if (l.isEmpty()) return Double.NaN; List<Double> c = new ArrayList<>(l); Collections.sort(c); return c.get((int) Math.min(c.size() - 1, q * c.size())); }

    static void run(String[] a, boolean side) {
        int seeds = 5;
        String[] ps = {"base", "new"};
        List<String> scenes = new ArrayList<>();
        for (int i = 1; i < a.length; i++) if (a[i].equals("--seeds")) seeds = Integer.parseInt(a[++i]); else if (a[i].equals("--with")) ps = a[++i].split(","); else scenes.add(a[i]);
        String[] with = ps;
        if (scenes.isEmpty()) scenes.addAll(Scene.ALL.keySet());
        for (String p : ps) for (int i = 0; i < 3; i++) one("horde", p, 99 + i, false);          // warm up
        System.out.printf("%-8s %-4s | %5s %5s %5s %5s | %5s %5s %5s | %6s %6s %6s | %5s %6s %5s %5s | %4s %4s %5s %5s | %5s %5s %5s | %6s %6s %6s %7s | %5s %5s %5s | %6s | %4s %4s %4s %4s | %5s %4s%n", "scene", "", "switc", "flips", "doubl", "idle",
            "bump", "near", "stuck", "formav", "form95", "away95", "kill%", "clear", "ownHP", "taken", "down", "frnd", "stop", "dodge", "first", "answ", "an95", "us50", "us95", "us99", "usmax", "swp/d", "ray/d", "worst", "kB/t", "fell", "cght", "home", "fed", "dark", "hits");
        Row[] all = new Row[ps.length];
        for (int i = 0; i < all.length; i++) all[i] = new Row();
        for (String name : scenes) for (int p = 0; p < with.length; p++) {
            Row r = new Row();
            String policy = with[p];
            // a dozen at a time: a whole run weighs some megabytes until it is counted
            for (int s = 0; s < seeds; s += side ? 12 : 1) {
                List<java.util.concurrent.Callable<Sim>> work = new ArrayList<>();
                for (int k = s; k < Math.min(seeds, s + (side ? 12 : 1)); k++) { int seed = 1000 + k; work.add(() -> one(name, policy, seed, false)); }
                for (Sim sim : side ? side(work) : List.of(one(name, policy, 1000 + s, false))) { r.add(sim); all[p].add(sim); }
            }
            print(name, with[p], r);
        }
        if (scenes.size() > 1) for (int p = 0; p < with.length; p++) print("ALL", with[p], all[p]);
        System.out.println("paths searched " + Nav.searches + ", cells " + Nav.expanded + ", most in one " + Nav.most);
    }

    private static void print(String name, String p, Row r) {
        List<Double> us = new ArrayList<>();
        for (long l : r.ns) us.add(l / 1000.0);
        double n = r.n;
        System.out.printf(Locale.ROOT, "%-8s %-4s | %5.1f %5.1f %5.1f %5.0f | %5.1f %5.1f %5.1f | %6.2f %6.2f %6.1f | %5.0f %6.0f %5.1f %5.1f | %4.1f %4.1f %5.1f %5.1f | %5.0f %5.0f %5.0f | %6.0f %6.0f %6.0f %7.0f | %5.2f %5.2f %5d | %6.1f | %4.1f %4.1f %4.1f %4.1f | %5.1f %4.1f%n", name, p,
            r.switches / n, r.flips / n, r.doubled / n, r.idle / n, r.bumps / n, r.near / n, r.stuck / n, r.form.stream().mapToDouble(x -> x).average().orElse(Double.NaN), at(r.form, 0.95), at(r.away, 0.95),
            r.spawned == 0 ? 100 : 100.0 * r.killed / r.spawned, r.clear / n, r.ownerLost / n, r.taken / n, r.down / n, r.friendly / n, r.stopped / n, r.dodges / n, at(r.first, 0.5), at(r.answer, 0.5), at(r.answer, 0.95),
            at(us, 0.5), at(us, 0.95), at(us, 0.99), at(us, 1), r.sweeps / r.drones, r.rays / r.drones, r.worst, r.bytes / r.ticks / 1024, r.fell / n, r.caught / n, r.saved / n, r.fed / n, r.lostDark / n, r.darkHits / n);
    }

    /** Many squads in one tick, sharing the server's budget: the cost of all of them together. */
    static void squads(int n) {
        for (int i = 0; i < 4; i++) one("horde", "new", i, false);
        List<Sim> sims = new ArrayList<>();
        Budget pool = new Budget(Fresh.POOL), looks = new Budget(Fresh.LOOKS);
        for (int i = 0; i < n; i++) { Scene s = Scene.ALL.get(new String[] {"brutes", "horde", "boss", "walls", "fast6"}[i % 5]); sims.add(new Sim(s, new Fresh(pool, looks, Tactics.Weights.TUNED), i, false)); }
        List<Double> ms = new ArrayList<>();

        int drones = 0;
        for (Sim s : sims) { s.ownerPos = new com.miophas.singularity_iteration.common.armory.mind.V3(48.5, 0, 48.5); drones += s.squad.size(); }
        for (long t = 0; t < 600; t++) {
            double sum = 0;
            for (Sim s : sims) { int k = s.tickNs.size(); s.step(t); if (s.tickNs.size() > k) sum += s.tickNs.get(k) / 1e6; }
            if (t > 60) ms.add(sum);
        }
        System.out.printf(Locale.ROOT, "%d squads, %d Wingmen: ms a tick p50 %.2f p95 %.2f p99 %.2f max %.2f; questions the budget refused %d%n", n, drones, at(ms, 0.5), at(ms, 0.95), at(ms, 0.99), at(ms, 1), pool.refused() + looks.refused());
    }

    // ---- the observer

    /** What the page shows when nobody says what: the scenes that say most about the squad, two of them with the version before beside them. */
    private static final String[] SHOWN = {"story,new,1000", "two,new,1000", "falls,new,1000", "fallen,new,1001", "shaft,new,1000", "shaft,base,1000", "eclipse,new,1000", "eclipse,base,1000"};

    /** One page with the runs in it: it opens from the disk, without a server and without Java. */
    static void export(Path file, String[] runs) throws IOException {
        StringBuilder in = new StringBuilder("<script>window.RUNS={");
        for (String r : runs) {
            String[] a = r.split(",");
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            try (var zip = new java.util.zip.GZIPOutputStream(bytes)) { zip.write(one(a[0], a[1], Long.parseLong(a[2]), true).trace.json().getBytes(StandardCharsets.UTF_8)); }
            in.append(in.charAt(in.length() - 1) == '{' ? "" : ",").append('"').append(r).append("\":\"").append(java.util.Base64.getEncoder().encodeToString(bytes.toByteArray())).append('"');
        }
        String page = Files.readString(Path.of("tools/wingman_lab/web/index.html")), script = Files.readString(Path.of("tools/wingman_lab/web/observer.js"));
        Files.writeString(file, page.replace("<script src=\"observer.js\"></script>", in.append("}</script>\n<script>\n") + script + "\n</script>"));
        System.out.println(file + ": " + runs.length + " runs, " + Files.size(file) / 1024 + " kB");
    }

    static void serve() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 8976), 0);
        server.createContext("/", x -> {
            String p = x.getRequestURI().getPath(), q = x.getRequestURI().getQuery();
            if (p.equals("/scenes")) {
                StringBuilder b = new StringBuilder("[");
                for (Scene s : Scene.ALL.values()) b.append(b.length() == 1 ? "" : ",").append("[\"").append(s.name).append("\",\"").append(s.what).append("\"]");
                send(x, "application/json", b.append(']').toString().getBytes(StandardCharsets.UTF_8));
            } else if (p.equals("/run")) {
                String[] a = q.split("&");
                send(x, "application/json", one(a[0], a[1], Long.parseLong(a[2]), true).trace.json().getBytes(StandardCharsets.UTF_8));
            } else {
                String f = p.equals("/") ? "index.html" : p.substring(1);
                if (!f.matches("[a-z]+\\.(html|js)")) { x.sendResponseHeaders(404, -1); x.close(); return; }
                send(x, f.endsWith("js") ? "text/javascript" : "text/html; charset=utf-8", Files.readAllBytes(Path.of("tools/wingman_lab/web", f)));
            }
        });
        server.start();
        System.out.println("http://127.0.0.1:8976/");
    }

    private static void send(HttpExchange x, String type, byte[] b) throws IOException {
        x.getResponseHeaders().set("Content-Type", type);
        x.sendResponseHeaders(200, b.length);
        x.getResponseBody().write(b);
        x.close();
    }
}
