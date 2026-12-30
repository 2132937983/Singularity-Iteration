// SPDX-License-Identifier: Apache-2.0
package lab;

import com.miophas.singularity_iteration.common.suit.rule.Blueprint;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The suit laboratory: {@code check} goes through all loads and prints what is wrong, {@code serve} is the page on 127.0.0.1:8977. */
public final class SuitLab {
    private SuitLab() {}

    private static final List<String> BAD = new ArrayList<>();
    private static final StringBuilder SAID = new StringBuilder();
    private static final List<String> BURSTS = List.of("myofiber", "emp_emitter", "kinetic_mesh", "recon_cloud");
    private static final List<String> ACTIONS = List.of("time_dilation", "phase_shift", "volley", "blink");

    public static void main(String[] a) throws Exception {
        Facts.read(Path.of(a[0]));
        if (a.length > 1 && a[1].equals("serve")) { serve(); return; }
        loads();
        everythingHasAPlace();
        identity();
        economy();
        System.out.print(SAID);
        if (a.length > 2) Files.writeString(Path.of(a[2]), SAID.toString());
        for (String b : BAD.subList(0, Math.min(40, BAD.size()))) System.out.println("WRONG  " + b);
        System.out.println(BAD.isEmpty() ? "all rules hold" : BAD.size() + " rules broken");
        if (!BAD.isEmpty()) System.exit(1);
    }

    private static void say(String format, Object... args) { SAID.append(String.format(Locale.ROOT, format, args)).append('\n'); }
    private static void must(boolean ok, String what) { if (!ok) BAD.add(what); }

    // ------------------------------------------------------------------ checks

    /** Every subset of the units on every piece, bay and scheme. */
    private static void loads() {
        long seen = 0, hands = 0;
        for (int kind = 0; kind < 3; kind++) for (int extra = 0; extra <= 2; extra++) for (Scheme scheme : Scheme.VALUES) {
            Suit suit = Suit.of(kind == 0, kind == 2, extra, scheme);
            for (char slot : Suit.SLOTS.toCharArray()) {
                List<LoadRules.Unit> all = suit.units(slot);
                LoadRules.Bay bay = suit.bay(slot);
                java.util.function.ToIntFunction<String> weight = key -> Blueprint.byId(key).weight(scheme);
                for (int mask = 0; mask < 1 << all.size(); mask++) {
                    List<LoadRules.Unit> units = new ArrayList<>();
                    for (int i = 0; i < all.size(); i++) if ((mask >> i & 1) != 0) units.add(all.get(i));
                    Set<String> run = LoadRules.arrange(units, bay, weight);
                    seen++;
                    String at = scheme + " " + slot + " " + bay + " " + units.stream().map(LoadRules.Unit::key).toList();
                    must(LoadRules.fits(units, run::contains, bay), "overload: " + at + " runs " + run);
                    for (LoadRules.Unit u : units) {
                        if (u.structural()) must(run.contains(u.key()), "stowed structure: " + at);
                        else if (!run.contains(u.key())) {
                            must(!LoadRules.canStart(units, run::contains, bay, u.key()), u.key() + " is stowed next to free room: " + at);
                            Set<String> hand = LoadRules.makeRoom(units, bay, run::contains, u.key(), weight);
                            hands++;
                            must(hand != null && hand.contains(u.key()) && LoadRules.fits(units, hand::contains, bay), u.key() + " cannot be started by hand: " + at);
                        }
                    }
                }
            }
        }
        say("装载：%,d 种单元组合、%,d 次手动开启，检查过载、常驻单元、空着却没用上的舱容", seen, hands);
    }

    /** What of a complete suit runs: every unit and every coupling must have a scheme that wants it. */
    private static void everythingHasAPlace() {
        for (int kind = 0; kind < 3; kind++) for (int extra : new int[] {0, 2}) {
            Set<Blueprint> ever = EnumSet.noneOf(Blueprint.class);
            Set<String> pairs = new HashSet<>(), possible = new HashSet<>();
            StringBuilder counts = new StringBuilder();
            for (Scheme scheme : Scheme.VALUES) {
                Suit suit = Suit.complete(kind == 0, kind == 2, extra, scheme);
                var levels = suit.levels();
                ever.addAll(levels.keySet());
                Suit.couplings(levels).forEach(c -> pairs.add(c.id()));
                counts.append(String.format(Locale.ROOT, "  %s %d 台/%d 耦合/%d EU/t/满电 %.1f 小时", Facts.name("scheme." + scheme.id), levels.size(),
                    Suit.couplings(levels).size(), Suit.drain(levels), suit.capacity() / Math.max(1.0, Suit.drain(levels)) / 72_000));
            }
            Suit any = Suit.complete(kind == 0, kind == 2, extra, Scheme.COMBAT);
            Set<Blueprint> fits = EnumSet.noneOf(Blueprint.class);
            for (char slot : Suit.SLOTS.toCharArray()) for (LoadRules.Unit u : any.units(slot)) fits.add(Blueprint.byId(u.key()));
            for (Facts.Coupling c : Facts.COUPLINGS) if (fits.contains(Blueprint.byId(c.from())) && fits.contains(Blueprint.byId(c.to()))) possible.add(c.id());
            Set<Blueprint> never = EnumSet.copyOf(fits);
            never.removeAll(ever);
            possible.removeAll(pairs);
            String suit = name(kind) + (extra == 0 ? " 未扩容" : " 满扩容");
            say("%s：装齐 %d 台（每台只装一处），四种方案合计用到 %d 台；从不自动运行：%s；自动方案从不同时运行的耦合：%s", suit, fits.size(), ever.size(), names(never), possible);
            say("   %s", counts);
            if (extra == 2) { must(never.isEmpty(), suit + ": no scheme runs " + names(never)); must(possible.isEmpty(), suit + ": no scheme closes " + possible); }
        }
    }

    /** How far two setups of the same complete suit are apart. */
    private static void identity() {
        for (int kind = 0; kind < 3; kind++) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < Scheme.COUNT; i++) for (int j = i + 1; j < Scheme.COUNT; j++) {
                var x = Suit.complete(kind == 0, kind == 2, 2, Scheme.VALUES[i]).levels();
                var y = Suit.complete(kind == 0, kind == 2, 2, Scheme.VALUES[j]).levels();
                Set<Blueprint> union = EnumSet.copyOf(x.keySet());
                union.addAll(y.keySet());
                long differ = union.stream().filter(u -> !x.getOrDefault(u, 0).equals(y.getOrDefault(u, 0))).count();
                b.append(String.format(Locale.ROOT, "  %s/%s %d%%", Facts.name("scheme." + Scheme.VALUES[i].id), Facts.name("scheme." + Scheme.VALUES[j].id), 100 * differ / union.size()));
                // a full nano suit runs everything it has: there the focus and the keys are the difference
                must(differ >= 3 && differ * 100 >= union.size() * 25, name(kind) + ": " + Scheme.VALUES[i] + " and " + Scheme.VALUES[j] + " are nearly the same");
            }
            Set<Object> setups = new HashSet<>();
            for (Scheme scheme : Scheme.VALUES) for (Discipline focus : Discipline.VALUES) for (Discipline second : Discipline.VALUES) {
                Suit s = Suit.complete(kind == 0, kind == 2, 2, scheme);
                s.focus = focus;
                s.second = second;
                setups.add(s.levels());
            }
            say("%s：两种方案之间等级不同的单元：%s；主频组合得到 %d 种不同的战甲", name(kind), b, setups.size());
        }
    }

    /** Waiting must never lose against credit, and no key fires faster than its cooldown. */
    private static void economy() {
        int ticks = 6000;
        say("%n五分钟里不停按键（次数）；耐心 = 只在付得起时按，透支 = 每次都按两下");
        for (int extra : new int[] {0, 2}) for (Scheme scheme : new Scheme[] {Scheme.COMBAT, Scheme.STEALTH}) {
            Suit nano = Suit.complete(true, false, extra, scheme), quantum = Suit.complete(false, true, extra, scheme);
            compare("墨脉", nano, Minute.nano(nano, Minute.Style.PATIENT, ticks, BURSTS), Minute.nano(nano, Minute.Style.GREEDY, ticks, BURSTS), ticks);
            compare("白弧", quantum, Minute.quantum(quantum, Minute.Style.PATIENT, ticks, ACTIONS, false), Minute.quantum(quantum, Minute.Style.GREEDY, ticks, ACTIONS, false), ticks);
            Minute eclipse = Minute.quantum(quantum, Minute.Style.GREEDY, ticks, ACTIONS, true);
            say("  日蚀 %s 透支 %d 次行动，食甚 %d 次、共 %.0f 秒，锁定 %.0f 秒", Facts.name("scheme." + scheme.id), eclipse.total(), eclipse.overdrafts, eclipse.totalityTicks / 20.0, eclipse.locked / 20.0);
            must(eclipse.totalityTicks <= (ticks / Totality.RECHARGE + 1) * Totality.LENGTH, "totality runs too long: " + eclipse.totalityTicks);
        }
        // one key alone: credit cannot beat its cooldown
        for (String key : BURSTS) {
            Suit nano = Suit.complete(true, false, 2, Scheme.COMBAT);
            for (Minute.Style style : Minute.Style.values()) {
                int n = Minute.nano(nano, style, ticks, List.of(key)).total();
                must(n <= ticks / Facts.BURSTS.get(key).cooldown() + 1, key + " fires " + n + " times");
            }
        }
    }

    private static void compare(String name, Suit suit, Minute patient, Minute greedy, int ticks) {
        say("  %s %s 扩容 %d：耐心 %d 次 %s，锁定 %.0f 秒，临界 %.0f%%；透支 %d 次 %s，锁定 %.0f 秒", name, Facts.name("scheme." + suit.scheme.id), suit.extra,
            patient.total(), patient.fired, patient.locked / 20.0, 100.0 * patient.excited / ticks, greedy.total(), greedy.fired, greedy.locked / 20.0);
        must(greedy.total() <= patient.total() * 1.05 + 1, name + " " + suit.scheme + ": credit gives " + greedy.total() + " actions, waiting " + patient.total());
        must(patient.paid <= patient.cap + ticks / 20.0 * 100, name + ": more paid than there can be");
    }

    private static String name(int kind) { return kind == 0 ? "墨脉" : kind == 1 ? "白弧" : "白弧（内衬）"; }
    private static List<String> names(Set<Blueprint> units) { return units.stream().map(b -> Facts.name(b.id)).toList(); }

    // ------------------------------------------------------------------ the page

    private static void serve() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 8977), 0);
        server.createContext("/", x -> {
            try {
                String p = x.getRequestURI().getPath();
                if (p.equals("/suit")) send(x, "application/json", suit(query(x)));
                else if (p.equals("/names")) {
                    Json j = new Json().open();
                    for (Discipline d : Discipline.VALUES) j.key(d.id).text(Facts.name("discipline." + d.id));
                    send(x, "application/json", j.close().toString());
                } else if (p.equals("/") || p.matches("/[a-z]+\\.js"))
                    send(x, p.equals("/") ? "text/html; charset=utf-8" : "text/javascript", Files.readString(Path.of("tools/suit_lab/web", p.equals("/") ? "index.html" : p.substring(1))));
                else { x.sendResponseHeaders(404, -1); x.close(); }
            } catch (Exception e) {
                e.printStackTrace();
                x.sendResponseHeaders(500, -1);
                x.close();
            }
        });
        server.start();
        System.out.println("http://127.0.0.1:8977/");
    }

    private static void send(HttpExchange x, String type, String text) throws java.io.IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", type);
        x.getResponseHeaders().set("Cache-Control", "no-store");
        x.sendResponseHeaders(200, b.length);
        x.getResponseBody().write(b);
        x.close();
    }

    private static Map<String, String> query(HttpExchange x) {
        Map<String, String> q = new HashMap<>();
        String raw = x.getRequestURI().getQuery();
        if (raw != null) for (String part : raw.split("&")) { int e = part.indexOf('='); if (e > 0) q.put(part.substring(0, e), part.substring(e + 1)); }
        return q;
    }

    private static String suit(Map<String, String> q) {
        String kind = q.getOrDefault("suit", "nano");
        Suit s = Suit.of(kind.equals("nano"), "1".equals(q.get("lined")), Integer.parseInt(q.getOrDefault("extra", "2")), Scheme.valueOf(q.getOrDefault("scheme", "combat").toUpperCase(Locale.ROOT)));
        s.tier = Integer.parseInt(q.getOrDefault("tier", "2"));
        if (Discipline.byId(q.getOrDefault("focus", "")) != null) s.focus = Discipline.byId(q.get("focus"));
        if (Discipline.byId(q.getOrDefault("second", "")) != null) s.second = Discipline.byId(q.get("second"));
        boolean eclipse = kind.equals("eclipse");
        if (eclipse) s.core = "graviton".equals(q.get("core")) ? Discipline.BASTION : Discipline.VECTOR;
        s.totality = eclipse && "1".equals(q.get("totality"));
        if (!q.getOrDefault("out", "").isEmpty()) s.out.addAll(Arrays.asList(q.get("out").split(",")));
        var levels = s.levels();
        Json j = new Json().open();
        j.key("focus").text(s.focus.id).key("second").text(levels.containsKey(Blueprint.COMPUTE_CORE) ? s.second.id : "");
        j.key("pieces").list();
        Suit whole = Suit.of(s.nano, s.lined, s.extra, s.scheme);
        for (char slot : Suit.SLOTS.toCharArray()) {
            Suit.Piece p = s.piece(slot);
            LoadRules.Load load = LoadRules.load(p.units(), p.runs()::contains);
            j.open().key("slot").text("" + slot).key("bay").num(p.bay().outer() + p.bay().inner()).key("inner").num(p.bay().inner()).key("used").num(load.outer() + load.inner() + load.either()).key("units").list();
            for (LoadRules.Unit u : whole.units(slot)) {
                Blueprint b = Blueprint.byId(u.key());
                boolean in = !s.out.contains(slot + ":" + b.id), runs = p.runs().contains(b.id);
                j.open().key("id").text(b.id).key("name").text(Facts.name(b.id)).key("size").num(u.size()).key("in").num(in ? 1 : 0).key("runs").num(runs ? 1 : 0)
                    .key("level").num(runs ? levels.get(b) : 0).key("weight").num(b.weight(s.scheme)).key("discipline").text(b.discipline.id).key("fixed").num(u.structural() ? 1 : 0).close();
            }
            j.end().close();
        }
        j.end().key("couplings").list();
        var active = Suit.couplings(levels);
        for (Facts.Coupling c : Facts.COUPLINGS) j.open().key("name").text(Facts.name("coupling." + c.id())).key("from").text(Facts.name(c.from())).key("to").text(Facts.name(c.to()))
            .key("does").text(Facts.name("does." + c.id())).key("on").num(active.contains(c) ? 1 : 0).close();
        j.end().key("figures").list();
        for (Figure f : Figure.VALUES) if (levels.containsKey(f.of)) {
            int level = f.byTier() ? s.tier : levels.get(f.of);
            j.open().key("unit").text(Facts.name(f.of.id)).key("name").text(Facts.name("figure." + f.name().toLowerCase(Locale.ROOT))).key("level").num(level)
                .key("value").text(written(f, level)).key("base").text(written(f, 1)).close();
        }
        j.end().key("drain").num(Suit.drain(levels)).key("capacity").num(s.capacity());
        j.key("best").list();
        for (String spare : Suit.complete(s.nano, s.lined, s.extra, s.scheme).out) j.text(spare);
        j.end();
        List<String> keys = q.getOrDefault("keys", "").isEmpty() ? null : Arrays.asList(q.get("keys").split(","));
        j.key("runs").list();
        for (Minute.Style style : Minute.Style.values()) {
            Minute m = s.nano ? Minute.nano(s, style, 1200, keys == null ? BURSTS : keys) : Minute.quantum(s, style, 1200, keys == null ? ACTIONS : keys, eclipse);
            j.open().key("style").text(style.name().toLowerCase(Locale.ROOT)).key("cap").num(m.cap).key("total").num(m.total()).key("locked").num(m.locked / 20.0)
                .key("excited").num(m.excited / 20.0).key("totality").num(m.totalityTicks / 20.0).key("overdrafts").num(m.overdrafts).key("level").list();
            for (float f : m.level) j.num(Math.round(f * 10) / 10.0);
            j.end().key("fired").list();
            m.fired.forEach((k, n) -> j.open().key("name").text(Facts.name((s.nano ? "burst." : "action.") + k)).key("n").num(n).close());
            j.end().close();
        }
        return j.end().close().toString();
    }

    private static String written(Figure f, int level) {
        String unit = Facts.name("unit." + f.unit.name().toLowerCase(Locale.ROOT));
        return level == 0 || f.base(level) == 0 ? "-" : unit.replace("%%", "\0").replace("%s", Figure.plain(f.base(level), f.unit)).replace("\0", "%");
    }

    /** The little JSON that the page needs. */
    private static final class Json {
        private final StringBuilder b = new StringBuilder();
        private void comma() { if (!b.isEmpty() && "{[:".indexOf(b.charAt(b.length() - 1)) < 0) b.append(','); }
        Json open() { comma(); b.append('{'); return this; }
        Json close() { b.append('}'); return this; }
        Json list() { comma(); b.append('['); return this; }
        Json end() { b.append(']'); return this; }
        Json key(String k) { comma(); b.append('"').append(k).append("\":"); return this; }
        Json text(String t) { comma(); b.append('"').append(t.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")).append('"'); return this; }
        Json num(double n) { comma(); b.append(n == Math.rint(n) ? Long.toString((long) n) : Double.toString(n)); return this; }
        @Override public String toString() { return b.toString(); }
    }
}
