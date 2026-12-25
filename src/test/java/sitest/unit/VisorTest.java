package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import com.miophas.singularity_iteration.common.client.hud.Bearings;
import com.miophas.singularity_iteration.common.client.hud.Brow;
import com.miophas.singularity_iteration.common.client.hud.CellOutline;
import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.Horizon;
import com.miophas.singularity_iteration.common.client.hud.HudFallback;
import com.miophas.singularity_iteration.common.client.hud.HudFocus;
import com.miophas.singularity_iteration.common.client.hud.HudGlyphs;
import com.miophas.singularity_iteration.common.client.hud.HudIcon;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.HudMotion;
import com.miophas.singularity_iteration.common.client.hud.HudView;
import com.miophas.singularity_iteration.common.client.hud.Roster;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The visor without a game (0.1.11.444): what it writes for the graphics card, where it stands, and who may speak. */
class VisorTest {
    /** Windows and GUI scales that players have: small, usual, large, very wide, tall. */
    private static final int[][] WINDOWS = {{640, 480, 1}, {854, 480, 2}, {1280, 720, 2}, {1920, 1080, 3}, {1920, 1080, 4}, {2560, 1440, 2}, {3840, 2160, 6}, {5120, 1440, 3}, {1080, 1920, 3}};

    private static float wide(Object text) { return text.toString().chars().map(c -> c < 0x2000 ? 8 : 18).sum(); }

    private static HudInk ink(int[] window, float size, float time) {
        HudInk ink = new HudInk();
        ink.begin(HudView.of(window[0], window[1], window[2], size), VisorTest::wide, time);
        return ink;
    }

    private static int whole(HudInk ink, String what) {
        int all = check(ink.rim, what);
        for (int i = 0; i < ink.layers(); i++) all += check(ink.layer(i).under, what) + check(ink.layer(i).light, what);
        for (HudInk.Word w : ink.words) assertTrue(Float.isFinite(w.x() + w.y() + w.step() + w.alpha()) && w.step() >= 1, what + ": word");
        return all;
    }

    private static int check(FieldMesh m, String what) {
        assertEquals(0, m.vertices() % 3, what + " has a broken triangle");
        for (int i = 0; i < m.vertices() * FieldMesh.STRIDE; i++) assertTrue(Float.isFinite(m.data()[i]), what + " float " + i);
        return m.vertices();
    }

    private static Horizon.Gauge gauge(int order, float full) {
        Horizon.Gauge g = new Horizon.Gauge();
        g.order = order;
        g.full = full;
        g.next = Math.min(1, full + 0.1F);
        g.number = Math.round(full * 100) + "%";
        g.name = "reserve";
        g.marks = new float[]{0, 0.5F, 1};
        return g;
    }

    private static Horizon.Slot slot(int order) {
        Horizon.Slot s = new Horizon.Slot();
        s.order = order;
        s.key = "V";
        s.name = "blink";
        s.charged = 0.4F;
        s.seconds = 3;
        s.charges = 1;
        s.chargesMax = 3;
        return s;
    }

    private static void horizon(HudInk ink) {
        Horizon.draw(ink, new Horizon.Side(List.of(slot(HudInk.WAVE)), List.of(gauge(HudInk.WAVE, 0.8F), gauge(HudInk.CELL, 0))),
            new Horizon.Side(List.of(slot(HudInk.CELL)), List.of(gauge(HudInk.RELAY, 1))), true, true, true, false);
    }

    @Test
    void theVisorKeepsItsSizeWhateverTheGuiScaleIs() {
        HudView small = HudView.of(1920, 1080, 1, 1), large = HudView.of(1920, 1080, 4, 1), screen = HudView.of(3840, 2160, 6, 1);
        assertEquals(small.unit(), large.unit());
        assertEquals(360, large.h(), 0.01F);
        assertEquals(large.h(), screen.h(), 0.01F);
        assertEquals(large.w(), screen.w(), 0.01F);
        for (int[] w : WINDOWS) for (float size = 0.7F; size <= 1.5F; size += 0.1F) {
            HudView v = HudView.of(w[0], w[1], w[2], size);
            assertTrue(v.step(5) >= 1 && v.unit() >= 1.8F, "readable at " + w[0] + "x" + w[1]);
            assertTrue(v.textHeight(6) * v.unit() % 16 < 0.01F || v.textHeight(6) * v.unit() % 16 > 15.99F, "whole rows of the font");
        }
    }

    /** Gauges and actions never cover the hotbar, the hearts or each other's half, at any size. */
    @Test
    void theHorizonStaysClearOfTheHotbar() {
        for (int[] w : WINDOWS) for (float size : new float[]{0.7F, 1, 1.5F}) {
            HudInk ink = ink(w, size, 2);
            horizon(ink);
            String at = w[0] + "x" + w[1] + " gui " + w[2] + " size " + size;
            assertTrue(whole(ink, at) > 0);
            float mid = w[0] / 2F, half = 91 * w[2], top = w[1] - 22 * w[2];
            for (int l = 0; l < ink.layers(); l++) {
                FieldMesh m = ink.layer(l).light;
                for (int i = 0; i < m.vertices(); i++) {
                    float x = m.data()[i * FieldMesh.STRIDE], y = m.data()[i * FieldMesh.STRIDE + 1];
                    assertFalse(Math.abs(x - mid) < half && y > top, at + ": over the hotbar at " + x + ", " + y);
                }
            }
        }
    }

    @Test
    void everyPartWritesWholeTrianglesAtEverySize() {
        for (int[] w : WINDOWS) for (float time : new float[]{0, 0.4F, 3599.9F}) {
            draw(w, time, "icons", ink -> { for (HudIcon icon : HudIcon.values()) icon.draw(ink, 50, 50, 1, HudInk.REST, 1); });
            draw(w, time, "brow", ink -> Brow.draw(ink, 100, 10, 40, List.of(new Brow.Line(Brow.DANGER, "shot", "left", 0, 0), new Brow.Line(Brow.NOTE, "note", null, 0.1F, 2)),
                List.of(new Brow.Clock(HudIcon.PHASE, HudInk.WAVE, HudInk.BLUE, 0, 0, 0), new Brow.Clock(HudIcon.MESH, HudInk.CELL, HudInk.REST, 1, -1, 3)), HudInk.WAVE, false));
            for (int core = 0; core < 3; core++) {
                FlightRing.State s = new FlightRing.State();
                s.core = core;
                s.winds = new Object[]{"N", "E", "S", "W"};
                s.phase = 1.4F;
                s.share = s.throttle = 1;
                s.load = 7;
                s.ground = 0;
                draw(w, time, "flight ring " + core, ink -> FlightRing.draw(ink, s, 200, 100, 1, false));
                draw(w, time, "flight ring at rest " + core, ink -> FlightRing.draw(ink, s, 200, 100, 0, true));
                s.inside = true;
                s.pathX = s.horizonX0 = 10;
                s.way_ = new float[]{5, 5, Float.NaN, 0, 9, 9, 20, 3};
                draw(w, time, "flight marks " + core, ink -> FlightRing.world(ink, s, 200, 100));
            }
            draw(w, time, "roster", ink -> {
                Roster.Card a = new Roster.Card(), b = new Roster.Card();
                a.shieldMax = 3;
                a.rank = 3;
                a.order = "a very long order that has to give way to the distance beside it";
                a.distance = "120";
                a.why = "a reason that is longer than the card is wide, so that it has to be cut";
                b.down = b.away = true;
                b.health = 0;
                float low = Roster.draw(ink, 5, 60, 200, List.of(a, b, a, b, a, b, a, b, a, b), new Roster.Finisher("all", "70%", 0.7F, true), new Roster.Boss("boss", 0), false);
                assertTrue(low <= 200 + 20, "the roster ends above its limit: " + low);
            });
            for (int carry = 0; carry < 5; carry++) {
                int now = carry;
                draw(w, time, "squad posture " + carry, ink -> assertTrue(Roster.posture(ink, 5, 60, now, "a posture with a name that is much too long for its place", now % 2 == 0) <= 60 + 12));
            }
            draw(w, time, "rims", ink -> { for (int kind = 0; kind < 4; kind++) ink.rim(kind, HudInk.CELL, 1, 1, 0.3F, 1, time, 1, HudInk.RED, 1); });
        }
    }

    /** Draws a part, checks what it wrote, and that the plain way without shaders shows it too. */
    private static void draw(int[] window, float time, String what, Consumer<HudInk> part) {
        HudInk ink = ink(window, 1, time);
        part.accept(ink);
        assertTrue(whole(ink, what) > 0, what + " is empty");
        if (what.equals("rims")) return;
        int[] quads = {0};
        HudFallback.draw(ink, (x0, y0, x1, y1, x2, y2, x3, y3, argb) -> {
            assertTrue(Float.isFinite(x0 + y0 + x1 + y1 + x2 + y2 + x3 + y3), what + " without shaders");
            quads[0]++;
        });
        assertTrue(quads[0] > 0, what + " is empty without shaders");
    }

    /** A second picture begins clean: nothing of the first is left. */
    @Test
    void aPictureLeavesNothingBehind() {
        HudInk ink = ink(WINDOWS[3], 1, 1);
        horizon(ink);
        ink.push();
        ink.fade(0);
        ink.zoom(3);
        ink.begin(HudView.of(1920, 1080, 3, 1), VisorTest::wide, 2);
        assertTrue(ink.isEmpty());
        assertEquals(1, ink.gain());
        horizon(ink);
        int first = whole(ink, "first");
        ink.begin(HudView.of(1920, 1080, 3, 1), VisorTest::wide, 2);
        horizon(ink);
        assertEquals(first, whole(ink, "again"));
    }

    @Test
    void everySignHasItsStrokes() {
        assertEquals(HudGlyphs.MAX_STROKES * 4, HudGlyphs.uniform().length);
        for (float f : HudGlyphs.uniform()) assertTrue(Float.isFinite(f));
        HudInk ink = ink(WINDOWS[3], 1, 1);
        for (char c : HudGlyphs.SIGNS.toCharArray()) {
            ink.begin(ink.view, VisorTest::wide, 1);
            ink.digits(String.valueOf(c), 0, 0, 10, 0, HudInk.REST, 1);
            assertTrue(whole(ink, "sign " + c) > 0, "sign " + c);
            assertTrue(ink.digits(String.valueOf(c), 10) > 0, "width of " + c);
        }
    }

    @Test
    void theVisorSwingsTheSameAtEveryFrameRate() {
        float[] end = new float[3];
        int[] rates = {30, 60, 240};
        for (int r = 0; r < 3; r++) {
            HudMotion m = new HudMotion();
            for (int i = 0; i < rates[r] / 5; i++) m.step(1F / rates[r], 3, -1, 20, 0, 1);
            end[r] = m.x;
        }
        assertTrue(end[0] < -1, "it trails the turn");
        assertEquals(end[0], end[1], 0.25F);
        assertEquals(end[1], end[2], 0.25F);
    }

    @Test
    void theVisorComesToRestAndNeverFliesOff() {
        HudMotion m = new HudMotion();
        for (int i = 0; i < 200; i++) {
            m.step(1 / 60F, 1.0E6F * (i % 2 == 0 ? 1 : -1), 1.0E6F, 1.0E6F, -1.0E6F, 1);
            assertTrue(Math.hypot(m.x, m.y) < 24, "it stays before the eye: " + m.x + ", " + m.y);
        }
        for (int i = 0; i < 90; i++) m.step(1 / 60F, 0, 0, 0, 0, 1);
        assertEquals(0, m.x, 0.02F);
        assertEquals(0, m.y, 0.02F);
        m.step(1 / 60F, 5, 5, 0, 0, 0);
        assertTrue(m.x == 0 && m.y == 0, "0 stands still");
        m.x = Float.NaN;
        m.step(1 / 60F, 1, 0, 0, 0, 1);
        m.step(1 / 60F, 1, 0, 0, 0, 1);
        assertTrue(Float.isFinite(m.x), "it recovers");
    }

    private static HudFocus after(float seconds, HudFocus.Density density, boolean danger, boolean flying, boolean still, boolean busy, boolean detail) {
        HudFocus f = new HudFocus();
        for (float t = 0; t < seconds; t += 0.05F) f.step(0.05F, density, danger, flying, still, busy, detail);
        return f;
    }

    @Test
    void theVisorIsQuietAtRestAndDangerComesFirst() {
        assertEquals(0, after(8, HudFocus.Density.ADAPTIVE, false, false, false, false, false).suit, "a full suit at rest says nothing");
        assertEquals(1, after(8, HudFocus.Density.ADAPTIVE, false, false, false, true, false).suit);
        assertEquals(1, after(8, HudFocus.Density.FULL, false, false, false, false, false).suit);
        assertEquals(1, after(8, HudFocus.Density.QUIET, false, false, false, false, true).suit, "the detail view shows everything");
        assertEquals(1, after(3, HudFocus.Density.ADAPTIVE, false, true, false, false, false).flight);
        assertEquals(0, after(5, HudFocus.Density.ADAPTIVE, false, true, true, false, false).flight, "hovering needs no instrument");
        HudFocus calm = after(3, HudFocus.Density.ADAPTIVE, false, false, false, false, false), danger = after(3, HudFocus.Density.ADAPTIVE, true, false, false, false, false);
        assertTrue(danger.squad < calm.squad && danger.cards < calm.cards && danger.marks > 0.7F);
    }

    @Test
    void whatComesFromOneSideIsOneMark() {
        Bearings b = new Bearings();
        b.add(Bearings.Kind.HUNTER, 3.10F, 0.2F, -1);
        b.add(Bearings.Kind.HUNTER, -3.12F, 0.9F, 2);   // right beside it, across the seam behind the wearer
        assertEquals(1, b.size());
        assertEquals(2, b.many(0));
        b.add(Bearings.Kind.BLAST, 3.10F, 0.5F, 1);
        b.add(Bearings.Kind.HUNTER, 1, 0.5F, -1);
        assertEquals(3, b.size());
        b.add(Bearings.Kind.ALLY, 1, 0.5F, -1, 0, "1");
        b.add(Bearings.Kind.ALLY, 1, 0.5F, -1, 0, "2");
        assertEquals(5, b.size(), "each Wingman keeps its name");
        for (int i = 0; i < 100; i++) b.add(Bearings.Kind.SHOT, i, 1, -1, 0, "x");
        b.evade = 1;
        b.evadeWord = "left";
        HudInk ink = ink(WINDOWS[3], 1, 1);
        b.draw(ink, 100, 100, 98, false);
        assertTrue(whole(ink, "bearings") > 0);
        b.clear();
        assertTrue(b.size() == 0 && Float.isNaN(b.evade));
    }

    /** The ring is the ground plan round the wearer, whatever the height: a step lower and right ahead is ahead. */
    @Test
    void bearingsAreOnTheLevelOfTheWorld() {
        assertEquals(0, Bearings.azimuth(0, 5, 0), 1.0E-5);                    // yaw 0 looks along +z
        assertEquals(Math.PI / 2, Bearings.azimuth(-5, 0, 0), 1.0E-5);         // and has -x on the right
        assertEquals(-Math.PI / 2, Bearings.azimuth(5, 0, 0), 1.0E-5);
        assertEquals(Math.PI, Math.abs(Bearings.azimuth(0, -5, 0)), 1.0E-5);
        for (int yaw = -720; yaw <= 720; yaw += 15) {
            double a = Math.toRadians(yaw);
            assertEquals(0, Bearings.azimuth(-Math.sin(a) * 9, Math.cos(a) * 9, yaw), 1.0E-4, "ahead at yaw " + yaw);
            assertEquals(Math.PI / 2, Bearings.azimuth(-Math.cos(a) * 9, -Math.sin(a) * 9, yaw), 1.0E-4, "right at yaw " + yaw);
        }
    }

    /** Messages give way to the flight ring under them: one line stays, the clocks go beside it. */
    @Test
    void messagesEndAboveTheRing() {
        var lines = List.of(new Brow.Line(Brow.DANGER, "one", "more", 1, 1), new Brow.Line(Brow.NOTE, "two", null, 1, 1));
        var clocks = List.of(new Brow.Clock(HudIcon.PHASE, HudInk.WAVE, HudInk.BLUE, 0.5F, 3, 0));
        for (int[] w : WINDOWS) {
            HudInk free = ink(w, 1, 1), tight = ink(w, 1, 1);
            float all = Brow.draw(free, 100, 10, Float.MAX_VALUE, lines, clocks, HudInk.WAVE, false), less = Brow.draw(tight, 100, 10, 24, lines, clocks, HudInk.WAVE, false);
            assertTrue(less < all && tight.words.stream().noneMatch(x -> "two".equals(x.text())), "nothing but the first line");
            assertTrue(tight.words.stream().anyMatch(x -> "one".equals(x.text())), "the first line always");
        }
    }

    @Test
    void aPanelOverTheLeftSideTakesItsPlaceForAWhile() {
        HudFocus f = new HudFocus();
        for (int i = 0; i < 40; i++) f.cover(0.05F, true);
        assertEquals(0, f.aside);
        for (int i = 0; i < 80; i++) f.cover(0.05F, false);
        assertEquals(1, f.aside);
    }

    /** A narrow screen has no room for names; how much is left has to be there all the same. */
    @Test
    void theFirstNumberIsAlwaysThere() {
        for (int[] w : WINDOWS) for (float size : new float[]{0.7F, 1, 1.5F}) {
            HudInk ink = ink(w, size, 1);
            Horizon.Gauge g = gauge(HudInk.CELL, 0.5F);
            g.number = "57%";
            Horizon.draw(ink, new Horizon.Side(List.of(), List.of(g)), new Horizon.Side(List.of(), List.of()), false, false, false, false);
            HudInk bare = ink(w, size, 1);
            g.number = "";
            Horizon.draw(bare, new Horizon.Side(List.of(), List.of(g)), new Horizon.Side(List.of(), List.of()), false, false, false, false);
            if (ink.view.wing(false) > 24) assertTrue(marks(ink) > marks(bare), "no number at " + w[0] + "x" + w[1] + " gui " + w[2] + " size " + size);
        }
    }

    private static int marks(HudInk ink) {
        int n = 0;
        for (int l = 0; l < ink.layers(); l++) n += ink.layer(l).light.vertices();
        return n;
    }

    /** Words the visor asks for by a whole key, and those it puts together, are there in every language. */
    @Test
    void everyWordOfTheVisorHasATranslation() throws IOException {
        Path root = Path.of("src/main/java/com/miophas/singularity_iteration/common/client"), lang = Path.of("src/main/resources/assets/mio_icif/lang");
        Set<String> asked = new HashSet<>();
        for (String part : "decoherent coherence blocked no_target no_wingman no_unit overheat cooldown reserve offline conflict mounted charging".split(" ")) asked.add("hud.mio_icif.deny." + part);
        for (String part : "standby ready arc".split(" ")) asked.add("hud.mio_icif.skill." + part);
        String core = Files.readString(root.resolve("suit/nano/CoreHud.java"));
        var icon = Pattern.compile("case [A-Z_]+ -> HudIcon\\.([A-Z]+);").matcher(core);
        while (icon.find()) asked.add("hud.mio_icif.skill." + icon.group(1).toLowerCase(java.util.Locale.ROOT));
        var whole = Pattern.compile("translatable\\(\"((?:hud|gui|screen)\\.mio_icif\\.[a-z0-9_.]*[a-z0-9_])\"\\s*[,)]");
        try (var files = Files.walk(root)) {
            for (Path p : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                var m = whole.matcher(Files.readString(p));
                while (m.find()) asked.add(m.group(1));
            }
        }
        assertTrue(asked.size() > 100, "the search finds nothing: " + asked.size());
        for (String l : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            String text = Files.readString(lang.resolve(l + ".json"));
            assertEquals(List.of(), asked.stream().filter(k -> !text.contains("\"" + k + "\":")).sorted().toList(), l);
        }
    }

    private static int length(List<CellOutline.Edge> edges) { return edges.stream().mapToInt(CellOutline.Edge::length).sum(); }

    @Test
    void aVeinIsOneBody() {
        assertTrue(CellOutline.of(new int[0]).isEmpty());
        var one = CellOutline.of(new int[]{-30_000_000, -64, 29_999_999, 2});
        assertEquals(12, one.size());
        assertEquals(12, length(one));
        assertTrue(one.stream().allMatch(e -> e.kind() == 2 && e.x() <= -29_999_999 && e.y() <= -63));
        // three in a row: still twelve edges, the long ones in one piece
        var row = CellOutline.of(new int[]{0, 0, 0, 0, 1, 0, 0, 0, 2, 0, 0, 0});
        assertEquals(12, row.size());
        assertEquals(4 * 3 + 8, length(row));
        // two kinds side by side keep their own outline
        assertEquals(24, length(CellOutline.of(new int[]{0, 0, 0, 0, 1, 0, 0, 1})));
        // the order of the blocks does not matter
        var there = CellOutline.of(new int[]{0, 0, 0, 0, 1, 0, 0, 0, 1, 1, 0, 0});
        var back = CellOutline.of(new int[]{1, 1, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0});
        assertEquals(new java.util.HashSet<>(there), new java.util.HashSet<>(back));
        assertEquals(there.size(), new java.util.HashSet<>(there).size(), "no edge twice");
    }
}
