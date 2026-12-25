// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.armory.ArmoryLayout;
import com.miophas.singularity_iteration.common.armory.ArmoryLayout.Box;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.client.armory.ArmoryAdvice;
import com.miophas.singularity_iteration.common.client.armory.ArmoryPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** 0.1.11.445: the window of the Armory: where things are, why a key is refused, and that nothing is drawn outside. */
class ArmoryWindowTest {
    private static final Box WINDOW = new Box(0, 0, ArmoryLayout.W, ArmoryLayout.H);

    @Test
    void nothingLiesOnAnythingElse() {
        for (int page = 0; page < ArmoryLayout.PAGES; page++) for (int column = -1; column < 1; column++) {
            List<Box> all = ArmoryLayout.all(page, column);
            for (int i = 0; i < all.size(); i++) {
                assertTrue(new Box(4, 4, ArmoryLayout.W - 8, ArmoryLayout.H - 8).holds(all.get(i)), page + ": outside the frame " + all.get(i));
                for (int j = 0; j < i; j++) assertFalse(all.get(i).touches(all.get(j)), page + ": " + all.get(i) + " lies on " + all.get(j));
            }
        }
        for (int i = 0; i < ArmoryLayout.BAYS; i++) assertTrue(ArmoryLayout.HALL.holds(ArmoryLayout.bay(i)), "bay " + i);
        for (int i = 0; i < ArmoryLayout.ROWS; i++) assertTrue(ArmoryLayout.row(i).holds(ArmoryLayout.eject(i)) && ArmoryLayout.row(i).holds(ArmoryPanel.compare(i))
            && !ArmoryLayout.eject(i).touches(ArmoryPanel.compare(i)), "row " + i);
        assertTrue(ArmoryLayout.PAGE.holds(ArmoryLayout.REINFORCE) && ArmoryLayout.PAGE.holds(ArmoryPanel.LARGE.box()));
        assertTrue(ArmoryLayout.W <= 320 && ArmoryLayout.H <= 240, "the smallest window of the game");
        for (int cores = 1; cores <= 3; cores++) assertTrue(ArmoryPanel.TABLE_FIRST + cores * ArmoryPanel.tableColumn(cores) <= ArmoryLayout.TABLE.w());
    }

    private static ArmoryAdvice.Facts ready() {
        ArmoryAdvice.Facts f = new ArmoryAdvice.Facts();
        f.owner = true;
        f.pieces = 6;
        f.armor = 4;
        f.wearing = 4;
        f.wingmenMax = 6;
        f.energy = 100_000;
        f.cost = 2_400;
        f.home = 1_200;
        f.name = "MARK I";
        return f;
    }

    private static String key(ArmoryAdvice.No no) { return no == null ? null : no.key(); }

    private static ArmoryAdvice.Facts but(Consumer<ArmoryAdvice.Facts> change) {
        ArmoryAdvice.Facts f = ready();
        change.accept(f);
        return f;
    }

    @Test
    void aRefusedKeySaysWhy() {
        ArmoryAdvice.Facts f = ready();
        assertNull(ArmoryAdvice.wear(f));
        assertNull(ArmoryAdvice.sortie(f));
        assertNull(ArmoryAdvice.takeIn(f));
        assertNull(ArmoryAdvice.first(f));
        // a suit that is out can only be called back
        f = but(x -> { x.out = true; x.pieces = x.armor = 0; x.wingmen = 6; });
        assertNull(ArmoryAdvice.sortie(f));
        assertEquals("message.mio_icif.hangar.out", key(ArmoryAdvice.wear(f)));
        assertEquals("message.mio_icif.hangar.out", key(ArmoryAdvice.takeIn(f)));
        // a suit under repair can be worn, but does not fly
        f = but(x -> x.repair = 400);
        assertNull(ArmoryAdvice.wear(f));
        assertEquals("message.mio_icif.wingman.repairing", key(ArmoryAdvice.sortie(f)));
        assertEquals("0:20", ArmoryAdvice.sortie(f).args()[1]);
        // weapons alone make no Wingman
        f = but(x -> { x.pieces = 2; x.armor = 0; });
        assertNull(ArmoryAdvice.wear(f));
        assertEquals("message.mio_icif.wingman.no_armor", key(ArmoryAdvice.sortie(f)));
        assertEquals("message.mio_icif.wingman.limit", key(ArmoryAdvice.sortie(but(x -> x.wingmen = 6))));
        assertEquals("message.mio_icif.wingman.needs_repair", key(ArmoryAdvice.sortie(but(x -> x.worn = "boots"))));
        assertEquals("message.mio_icif.armory.nothing_worn", key(ArmoryAdvice.takeIn(but(x -> x.wearing = 0))));
        // to the last EU
        assertNull(ArmoryAdvice.wear(but(x -> x.energy = x.cost)));
        assertEquals("message.mio_icif.armory.no_energy", key(ArmoryAdvice.wear(but(x -> x.energy = x.cost - 1))));
        assertNull(ArmoryAdvice.takeIn(but(x -> x.energy = x.home)));
        // somebody else's Armory, and one that still sends a suit
        f = but(x -> x.owner = false);
        for (ArmoryAdvice.No no : new ArmoryAdvice.No[]{ArmoryAdvice.wear(f), ArmoryAdvice.sortie(f), ArmoryAdvice.takeIn(f), ArmoryAdvice.first(f)})
            assertEquals("message.mio_icif.armory.not_owner", key(no));
        f = but(x -> x.busy = 1);
        assertEquals("message.mio_icif.armory.busy", key(ArmoryAdvice.wear(f)));
        assertEquals("message.mio_icif.armory.busy", key(ArmoryAdvice.sortie(f)));
    }

    @Test
    void aClockRoundsUp() {
        assertEquals("--:--", ArmoryAdvice.clock(-1));
        assertEquals("0:00", ArmoryAdvice.clock(0));
        assertEquals("0:01", ArmoryAdvice.clock(1));
        assertEquals("1:00", ArmoryAdvice.clock(1200));
        assertEquals("1:00:01", ArmoryAdvice.clock(72_001));
    }

    /** Every letter six wide, as the game's own on average; remembers what was drawn outside the window. */
    private static final class Paper implements ArmoryPanel.Ui {
        final List<String> outside = new ArrayList<>();
        int texts;

        private void at(String what, double x, double y, double w, double h) {
            if (w < 0 || h < 0 || x < 0 || y < 0 || x + w > WINDOW.w() + 0.01 || y + h > WINDOW.h() + 0.01) outside.add(what + " " + x + "," + y + " " + w + "x" + h);
        }

        @Override public void fill(int x, int y, int w, int h, int argb) { at("fill", x, y, w, h); }

        @Override
        public void part(int x, int y, int u, int v, int w, int h, int rgb) {
            at("part", x, y, w, h);
            assertTrue(u >= 0 && v >= 0 && u + w <= 256 && v + h <= 256, "off the sheet");
        }

        @Override public void panel(int x, int y, int w, int h) { at("panel", x, y, w, h); }
        @Override public void slot(int x, int y) { at("slot", x, y, 18, 18); }

        @Override
        public void text(String text, float x, float y, float size, int argb) {
            at("text " + text, x, y, width(text, size), 7 * size);
            assertTrue(argb >>> 24 == 255, "a text nobody can see: " + text);
            texts++;
        }

        @Override public float width(String text, float size) { return 6 * text.length() * size; }
        @Override public String say(String key, Object... args) { return key; }
    }

    @Test
    void nothingIsDrawnOutside() {
        String longName = "A name that is much longer than its place in the window could ever be";
        for (int page = 0; page < ArmoryLayout.PAGES; page++) for (int kind = 0; kind < 3; kind++) {
            ArmoryPanel p = new ArmoryPanel();
            p.page = page;
            p.chosen = kind * 2;
            p.energy = 5_000_000;      // an upgrade was taken out: more in store than fits
            p.capacity = 1_000_000;
            p.mana = kind == 1 ? 600_000 : -1;
            p.manaCapacity = 500_000;
            p.line = p.why = p.owner = p.unbindHint = p.capacityText = p.none = p.lookName = longName;
            p.look = kind + 1;
            p.piece = kind - 1;
            p.pieces = 63;
            p.used = 9;
            p.room = kind == 1 ? 7 : 200;
            p.renaming = kind == 2;
            for (int i = 0; i < 9; i++) {
                p.rows.add(new ArmoryPanel.Row(longName, 0xFFFFFF, i == 0, i != 0));
                p.lacks.add(longName);
                p.places.add(new ArmoryPanel.Row(longName, 0, false, false));
                p.upgrades.add(longName);
                p.accessTip.add("short");
            }
            p.scroll = 4;
            if (kind == 2) {
                for (int r = 0; r < 12; r++) p.table.add(new String[]{longName, longName, longName, longName});
                p.tableColours = new int[]{1, 2, 3};
                p.tableNow = 2;
            }
            for (int i = 0; i < 6; i++) {
                ArmoryPanel.Suit s = p.suits[i];
                s.name = s.state = longName;
                s.there = 63;
                s.worn = 9;
                s.sorties = s.kills = 1_000_000;
                for (int c = 0; c < 6; c++) {
                    s.charge[c] = 1.7F;
                    s.wear[c] = 1.2F;
                }
                s.cue.power = i != 5;
                s.cue.any = i < 4;
                s.cue.out = i == 4;
                s.cue.charging = i == 0;
                s.cue.worn = i == 1 ? 63 : 0;
                s.cue.tech = HangarMotion.Tech.values()[i % 4];
            }
            Paper paper = new Paper();
            for (int t = 0; t < 300; t++) {
                p.time = t;
                p.mx = t * 7 % ArmoryLayout.W;
                p.my = t * 11 % ArmoryLayout.H;
                for (ArmoryPanel.Suit s : p.suits) s.bay.step(s.cue, t);
                p.back(paper);
                p.front(paper);
            }
            assertTrue(paper.outside.isEmpty(), page + "/" + kind + ": " + paper.outside.stream().distinct().limit(5).toList());
            assertTrue(paper.texts > 300);
        }
    }

    @Test
    void aTextIsWrappedWithoutLosingAnything() {
        Paper paper = new Paper();
        for (String text : new String[]{"one two three four five six seven eight nine ten", "空位。把装甲放进左边的格子，或者穿着它点“收回”。", "Donaudampfschifffahrtsgesellschaft", ""}) {
            List<String> lines = ArmoryPanel.wrap(paper, text, 60);
            assertEquals(text.replace(" ", ""), String.join("", lines).replace(" ", ""));
            for (String line : lines) {
                assertTrue(paper.width(line, 0.75F) <= 60, line);
                assertFalse(line.startsWith("，") || line.startsWith("。"), line);
            }
        }
    }
}
