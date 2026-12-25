// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryLayout;
import com.miophas.singularity_iteration.common.armory.ArmoryLayout.Box;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Work;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.445: draws the Armory's window. The six bays at the top are the bays of the hangar, with the same two phase heads in the
 * same places ({@link HangarMotion}), so whoever can read one can read the other: heads low and level is an empty bay, level at
 * the chest is ready, rising is charging, apart is a repair, unequal is a fault, at the top is a suit that is out.
 *
 * <p>Material tells what a thing is, as on the Armory itself: ceramic with a copper edge can be pressed, dark is a place that
 * shows something, light in a gap is energy. A key that would be refused is grey and says why.
 *
 * <p>Pure (java.* only): the screen gives it a {@link Ui} on the game's graphics, {@code tools/hangar/gui} one on a picture file,
 * so the pictures of the window are drawn by this code. {@link #back} comes before the figures and items, {@link #front} after them.
 */
public final class ArmoryPanel {
    /** What the window is drawn on. Positions are those of {@link ArmoryLayout}. */
    public interface Ui {
        void fill(int x, int y, int w, int h, int argb);
        /** A part of textures/gui/armory/window.png, times {@code rgb}. */
        void part(int x, int y, int u, int v, int w, int h, int rgb);
        /** The light panel of the vanilla windows; the frame of a slot (18 x 18). */
        void panel(int x, int y, int w, int h);
        void slot(int x, int y);
        /** {@code size} 1 is the size of the title. */
        void text(String text, float x, float y, float size, int argb);
        float width(String text, float size);
        String say(String key, Object... args);
    }

    /** One suit as the window shows it. */
    public static final class Suit {
        public String name = "";
        /** Bit {@code c}: the piece of column {@code c} is there; it is damaged. */
        public int there, worn;
        public final float[] charge = {-1, -1, -1, -1, -1, -1}, wear = new float[6];
        public final HangarMotion.Cue cue = new HangarMotion.Cue();
        public final HangarMotion.Bay bay = new HangarMotion.Bay();
        /** What goes on, in words, and its colour. */
        public String state = "";
        public int stateColour = QUIET;
        /** Its record as a Wingman. */
        public int kills, sorties;
    }

    /** A key: what it says, whether it would be taken, whether it stays pressed. */
    public static final class Key {
        public String label = "";
        public boolean can = true, down;
    }

    /** One line of what is installed. */
    public record Row(String name, int colour, boolean core, boolean out) {}

    public final Suit[] suits = new Suit[ArmoryLayout.BAYS];
    public final Key[] actions = new Key[ArmoryLayout.ACTIONS];
    public final Key install = new Key(), unbind = new Key(), reinforce = new Key();
    public final String[] access = {"", "", ""};
    public int chosen, page, accessMode, scroll;
    /** The suit serviced first, or -1; the column of the piece the mouse is on, or -1. */
    public int first = -1, look = -1;
    /** The mouse in the window. */
    public double mx = -1, my = -1;
    public long energy, capacity = 1;
    public int mana = -1, manaCapacity = 1;
    /** The line under the keys, and its colour. */
    public String line = "";
    public int lineColour = INK;
    /** Clock of the light, in ticks. */
    public float time;
    // the page for the modules
    public int piece = -1;
    public int pieces;
    public String capacityText = "", price = "", why = "", none = "";
    public int used, room;
    public final List<Row> rows = new ArrayList<>();
    /** Not empty: the table that compares cores, its first row with the names; the column in use. */
    public final List<String[]> table = new ArrayList<>();
    public int[] tableColours = {};
    public int tableNow = -1;
    // the page for the settings
    public final List<String> accessTip = new ArrayList<>(), upgrades = new ArrayList<>();
    public final List<Row> places = new ArrayList<>();
    public String owner = "", unbindHint = "";
    /** Lines over the figure of the first page: what the suit lacks. The name of the piece the mouse is on. */
    public final List<String> lacks = new ArrayList<>();
    public String lookName = "";
    /** Lines in the large bay when no suit stands in it: where the suit is, or how one gets in. */
    public final List<String> notes = new ArrayList<>();
    public boolean renaming;

    public static final int INK = 0xFF1C2524, SOFT = 0xFF4A5258, QUIET = 0xFF7E8C99, PALE = 0xFFDCEFFF, BLUE = 0xFF9FD6F5, AMBER = 0xFFFFB26B, RED = 0xFFFF8A66,
        INK_AMBER = 0xFF8F4A12, INK_GOOD = 0xFF24583F;
    private static final int GRAPHITE = 0xFF23272C, GRAPHITE_HI = 0xFF4F5661, CERAMIC = 0xFFC9CED0, CERAMIC_HI = 0xFFEEF0F0,
        COPPER = 0xFFC28E4C, DARK = 0xFF12171B, HOLLOW = 0xFF30404A;
    private static final float SMALL = 0.75F;
    private static final String[] TABS = {"view", "mod", "set"};
    /** Heights of the pieces of a figure, in its own block pixels, by column. */
    private static final float[] MARK = {28F, 19F, 10F, 3F, 13F, 13F};
    /** 3 x 5 figures for the crowns, a row a digit, the top left texel first. */
    private static final int[] DIGITS = {0b010110010010111, 0b111001111100111, 0b111001011001111, 0b101101111001001, 0b111100111001111, 0b111100111101111};

    public ArmoryPanel() {
        for (int i = 0; i < suits.length; i++) suits[i] = new Suit();
        for (int i = 0; i < actions.length; i++) actions[i] = new Key();
    }

    public Suit suit() { return suits[chosen]; }

    private boolean over(Box b) { return b.has(mx, my); }

    // ------------------------------------------------------------------ behind the figures and the items

    public void back(Ui g) {
        g.panel(0, 0, ArmoryLayout.W, ArmoryLayout.H);
        Box h = ArmoryLayout.HALL;
        g.fill(h.x() - 1, h.y() - 1, h.w() + 2, h.h() + 2, GRAPHITE);
        g.fill(h.x(), h.bottom(), h.w() + 1, 1, CERAMIC_HI);
        for (int i = 0; i < ArmoryLayout.BAYS; i++) {
            Box b = ArmoryLayout.bay(i);
            g.part(b.x(), b.y(), 0, 0, 50, 64, 0xFFFFFF);
            heads(g, suits[i].bay, b.x(), b.y() + 8, 46, 192, 0, 6, 5, 3);
            beam(g, suits[i].bay, b.x() + 9, b.y() + 8, 46, 32, 5);
        }
        for (int c = 0; c < ArmoryLayout.PIECES; c++) slot(g, ArmoryLayout.piece(c));
        slot(g, ArmoryLayout.BATTERY);
        if (renaming) inset(g, ArmoryLayout.NAME, DARK);      // behind the letters of the field, which the screen draws
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) g.slot(7 + c * 18, ArmoryLayout.INVENTORY_Y - 1 + r * 18);
        for (int c = 0; c < 9; c++) g.slot(7 + c * 18, ArmoryLayout.HOTBAR_Y - 1);
        // the groove between the suit and the page
        g.fill(171, 88, 1, 138, 0xFF8B8B8B);
        g.fill(172, 88, 1, 138, 0xFFFFFFFF);
        switch (page) {
            case ArmoryLayout.MODIFY -> {
                for (int c = 0; c < ArmoryLayout.PIECES; c++) {
                    Box b = ArmoryLayout.choice(c);
                    boolean can = (pieces >> c & 1) != 0;
                    key(g, b, "", can, c == piece, can && over(b));
                }
                slot(g, ArmoryLayout.MOD_SLOT);
            }
            case ArmoryLayout.SETTINGS -> { for (int i = 0; i < ArmoryLayout.UPGRADES; i++) slot(g, ArmoryLayout.upgrade(i)); }
            default -> {
                Box p = ArmoryLayout.PAGE;
                g.part(p.x(), p.y(), 56, 0, 134, 124, 0xFFFFFF);
                heads(g, suit().bay, p.x(), p.y() + 12, 104, 192, 16, 13, 9, 7);
                beam(g, suit().bay, p.x() + 21, p.y() + 12, 104, 92, 9);
            }
        }
    }

    private static void slot(Ui g, Box b) { g.slot(b.x(), b.y()); }

    /** Where a figure stands: the space for it, the height of its feet, pixels to a block. The heads pass it as they do in the hall. */
    public record Stand(Box box, float feet, float scale) {}

    public static Stand small(int i) {
        Box b = ArmoryLayout.bay(i);
        return new Stand(new Box(b.x() + 8, b.y() + 8, 34, 46), b.y() + 53, 16.5F);
    }

    public static final Stand LARGE = new Stand(new Box(ArmoryLayout.PAGE.x() + 20, ArmoryLayout.PAGE.y() + 12, 94, 104), ArmoryLayout.PAGE.y() + 113, 37F);

    // ------------------------------------------------------------------ over them

    public void front(Ui g) {
        for (int i = 0; i < ArmoryLayout.BAYS; i++) bay(g, i);
        gauge(g);
        suitLines(g);
        for (int i = 0; i < ArmoryLayout.PAGES; i++) {
            Box b = ArmoryLayout.tab(i);
            key(g, b, g.say("gui.mio_icif.armory.tab." + TABS[i]), true, page == i, over(b));
        }
        switch (page) {
            case ArmoryLayout.MODIFY -> modify(g);
            case ArmoryLayout.SETTINGS -> settings(g);
            default -> view(g);
        }
    }

    private void bay(Ui g, int i) {
        Box b = ArmoryLayout.bay(i);
        Suit s = suits[i];
        int x = b.x(), y = b.y();
        // the number on the crown, and the lamp under it
        digit(g, x + 23, y + 1, i, i == chosen ? PALE : 0xFFA9B4BC);
        if (i == first) g.fill(x + 28, y + 2, 2, 3, COPPER);
        g.fill(x + 19, y + 7, 12, 1, lamp(s.bay));
        // a mark for each piece on the edge of the floor
        for (int c = 0; c < ArmoryLayout.PIECES; c++)
            g.fill(x + 11 + c * 5, y + 55, 3, 2, (s.there >> c & 1) == 0 ? HOLLOW : (s.worn >> c & 1) != 0 ? AMBER : BLUE);
        centred(g, s.name, x + 25, y + 57.4F, 43, SMALL, i == chosen ? PALE : 0xFFA9B4BC);
        if (i == chosen) outline(g, new Box(x, y, 50, 64), COPPER);
        else if (over(b)) outline(g, new Box(x, y, 50, 64), GRAPHITE_HI);
    }

    /** The colour of a crown lamp: dark without energy, amber for a fault, blue with a suit at work, dim when nothing is to be said. */
    private int lamp(HangarMotion.Bay bay) {
        return switch (bay.work()) {
            case DARK -> DARK;
            case EMPTY -> 0xFF3B4A55;
            case FAULT -> (int) (time / 20F) % 2 == 0 ? RED : 0xFF6E3A2A;
            case OUT, RETURN -> 0xFFD8967C;
            case LAUNCH, INSTALL -> 0xFF7FB2FF;
            default -> PALE;
        };
    }

    /** Both heads at their heights on rails {@code tall} high that begin at (x, y) of the bay {@code edge} from its sides. */
    private static void heads(Ui g, HangarMotion.Bay bay, int x, int y, int tall, int u, int v, int w, int h, int edge) {
        int left = y + rail(bay.left(), tall, h), right = y + rail(bay.right(), tall, h), wide = tall > 60 ? 134 : 50;
        g.part(x + edge, left, u, v, w, h, 0xFFFFFF);
        g.part(x + wide - edge - w, right, u, v + h + 1, w, h, 0xFFFFFF);
        if (bay.glow() < 0.05F) return;
        g.part(x + edge, left, u + w + 1, v, w, h, light(bay.shiftLeft(), 0.35F + 0.65F * bay.glow()));
        g.part(x + wide - edge - w, right, u + w + 1, v + h + 1, w, h, light(bay.shiftRight(), 0.35F + 0.65F * bay.glow()));
    }

    private static int rail(float height, int tall, int h) {
        float up = (height - HangarMotion.LOW) / (HangarMotion.HIGH - HangarMotion.LOW);
        return Math.round((tall - h) * (1 - Math.max(0F, Math.min(1F, up))));
    }

    private static int light(float shift, float strength) {
        float[] c = new float[3];
        HangarMotion.colour(shift, c);
        int out = 0;
        for (float f : c) out = out << 8 | Math.round(255F * Math.max(0F, Math.min(1F, f * strength)));
        return out;
    }

    /** The light between the heads while they work: one line when they agree, broken into fringes when they do not. */
    private void beam(Ui g, HangarMotion.Bay bay, int x, int y, int tall, int wide, int h) {
        float strength = bay.beam();
        if (strength < 0.04F) return;
        float left = y + rail(bay.left(), tall, h) + h / 2F, right = y + rail(bay.right(), tall, h) + h / 2F, apart = Math.abs(bay.shiftLeft() - bay.shiftRight());
        for (int i = 0; i < wide; i++) {
            float u = (i + 0.5F) / wide, shift = bay.shiftLeft() + (bay.shiftRight() - bay.shiftLeft()) * u;
            float a = strength * (1F - Math.min(1F, apart) * (0.5F + 0.5F * (float) Math.sin(i * 1.35F + time * 0.25F)));
            int argb = Math.round(255F * Math.max(0F, Math.min(1F, a * 1.5F))) << 24 | light(shift, 1F);
            g.fill(x + i, Math.round(left + (right - left) * u - 0.5F), 1, tall > 60 ? 2 : 1, argb);
        }
    }

    private void gauge(Ui g) {
        Box b = ArmoryLayout.ENERGY;
        inset(g, b, DARK);
        boolean two = mana >= 0;
        int w = b.w() - 2, h = two ? 4 : b.h() - 2;
        int full = (int) Math.round(w * Math.min(1.0, Math.max(0L, energy) / (double) Math.max(1L, capacity)));
        g.fill(b.x() + 1, b.y() + 1, full, h, 0xFF2A6F94);
        if (two) g.fill(b.x() + 1, b.y() + 6, (int) Math.round(w * Math.min(1.0, mana / (double) Math.max(1, manaCapacity))), 2, 0xFF7C8CF0);
        String t = compact(energy) + " / " + compact(capacity) + " EU";
        g.text(t, b.x() + (b.w() - g.width(t, SMALL)) / 2F, b.y() + 2, SMALL, PALE);
    }

    private void suitLines(Ui g) {
        Suit s = suit();
        Box n = ArmoryLayout.NAME, st = ArmoryLayout.STATE;
        if (!renaming) {
            g.text(cut(g, s.name, n.w(), 1F), n.x() + 1, n.y() + 1, 1F, INK);
            if (over(n)) g.fill(n.x() + 1, n.bottom() - 1, (int) Math.min(n.w() - 1, g.width(s.name, 1F)), 1, COPPER);
        }
        // a long state may use what a short name leaves free
        float room = renaming ? st.w() : Math.max(st.w(), st.right() - n.x() - 6 - g.width(s.name, 1F));
        String state = cut(g, s.state, room, SMALL);
        g.text(state, st.right() - g.width(state, SMALL), st.y() + 2, SMALL, ink(s.stateColour));
        for (int c = 0; c < ArmoryLayout.PIECES; c++) {
            if ((s.there >> c & 1) == 0) continue;
            Box b = ArmoryLayout.gauge(c);
            if (s.charge[c] >= 0) {
                g.fill(b.x(), b.y() + 1, b.w(), 2, 0xFF555B60);
                g.fill(b.x(), b.y() + 1, Math.round(b.w() * Math.min(1F, s.charge[c])), 2, 0xFF2F7FA8);
            }
            if (s.wear[c] > 0) g.fill(b.x(), b.y() + 3, Math.max(1, Math.round(b.w() * Math.min(1F, s.wear[c]))), 1, 0xFFC0602A);
        }
        for (int i = 0; i < actions.length; i++) {
            Box b = ArmoryLayout.action(i);
            key(g, b, actions[i].label, actions[i].can, actions[i].down, over(b));
        }
        g.text(cut(g, line, ArmoryLayout.LINE.w(), SMALL), ArmoryLayout.LINE.x() + 1, ArmoryLayout.LINE.y() + 1, SMALL, lineColour);
    }

    private void view(Ui g) {
        Box p = ArmoryLayout.PAGE;
        Suit s = suit();
        digit(g, p.x() + 65, p.y() + 3, chosen, 0xFF2F343B);
        g.fill(p.x() + 50, p.y() + 11, 34, 1, lamp(s.bay));
        if (look >= 0) {      // two marks at the height of the piece the mouse is on, and its name
            int y = Math.round(LARGE.feet - MARK[look] * LARGE.scale / 16F), left = LARGE.box.x() + 1, right = LARGE.box.right() - 1;
            g.fill(left, y, 14, 1, COPPER);
            g.fill(right - 14, y, 14, 1, COPPER);
            g.fill(left + 14, y - 1, 1, 3, COPPER);
            g.fill(right - 15, y - 1, 1, 3, COPPER);
            String t = cut(g, lookName, 44, SMALL);
            g.text(t, right - 1 - g.width(t, SMALL), p.y() + 15, SMALL, 0xFFE0B877);
        }
        for (int i = 0; i < lacks.size() && i < 6; i++) g.text(cut(g, lacks.get(i), 60, SMALL), p.x() + 22, p.y() + 15 + i * 8, SMALL, AMBER);
        if (s.sorties > 0) {      // on the brow, at either side of the number
            centred(g, g.say("gui.mio_icif.armory.record.sorties", s.sorties), p.x() + 28, p.y() + 3, 42, SMALL, 0xFFA9B4BC);
            centred(g, g.say("gui.mio_icif.armory.record.kills", s.kills), p.x() + 106, p.y() + 3, 42, SMALL, 0xFFA9B4BC);
        }
        if (!notes.isEmpty()) {      // a dark band, so that the rings of the mirror do not run through the letters
            g.fill(p.x() + 20, p.y() + 30, 94, notes.size() * 9 + 5, 0xE01B2A36);
            g.fill(p.x() + 20, p.y() + 30, 94, 1, 0xFF4C6476);
            g.fill(p.x() + 20, p.y() + 34 + notes.size() * 9, 94, 1, 0xFF4C6476);
        }
        for (int i = 0; i < notes.size(); i++) centred(g, notes.get(i), p.x() + 67, p.y() + 34 + i * 9, 92, SMALL, i == 0 || !s.cue.out ? PALE : 0xFFA9B4BC);
        key(g, ArmoryLayout.REINFORCE, reinforce.label, reinforce.can, reinforce.down, over(ArmoryLayout.REINFORCE));
    }

    private void modify(Ui g) {
        if (piece < 0) {
            paragraph(g, none, ArmoryLayout.TABLE, SOFT);
        } else if (!table.isEmpty()) {
            table(g);
        } else {
            Box c = ArmoryLayout.CAPACITY;
            g.text(cut(g, capacityText, c.w(), SMALL), c.x(), c.y(), SMALL, INK);
            cells(g, c.x(), c.y() + 8, c.w(), used, room);
            for (int i = 0; i < ArmoryLayout.ROWS; i++) {
                Box b = ArmoryLayout.row(i);
                inset(g, b, 0xFF1D2327);
                if (scroll + i >= rows.size()) continue;
                Row r = rows.get(scroll + i);
                g.fill(b.x() + 1, b.y() + 1, 2, b.h() - 2, 0xFF000000 | r.colour);
                int right = r.out ? 13 : 2;
                if (r.core) {
                    Box k = compare(i);
                    key(g, k, g.say("gui.mio_icif.armory.core.compare"), true, false, over(k));
                    right = 43;
                }
                g.text(cut(g, r.name, b.w() - 6 - right, SMALL), b.x() + 5, b.y() + 3, SMALL, r.out ? PALE : QUIET);
                if (r.out) key(g, ArmoryLayout.eject(i), "×", true, false, over(ArmoryLayout.eject(i)));
            }
            if (rows.size() > ArmoryLayout.ROWS) {
                int tall = ArmoryLayout.ROWS * ArmoryLayout.ROW_H - 1, part = Math.max(6, tall * ArmoryLayout.ROWS / rows.size());
                g.fill(c.right() - 1, 138 + (tall - part) * scroll / (rows.size() - ArmoryLayout.ROWS), 1, part, COPPER);
            }
        }
        key(g, ArmoryLayout.INSTALL, install.label, install.can, false, over(ArmoryLayout.INSTALL));
        g.text(price, ArmoryLayout.PRICE.x(), ArmoryLayout.PRICE.y() + 4, SMALL, SOFT);
        g.text(cut(g, why, ArmoryLayout.WHY.w(), SMALL), ArmoryLayout.WHY.x(), ArmoryLayout.WHY.y(), SMALL, INK_AMBER);
    }

    /** The key in the row of the core, wherever the list has scrolled it to. */
    public static Box compare(int row) { return new Box(ArmoryLayout.COMPARE.x(), ArmoryLayout.row(row).y() + 1, ArmoryLayout.COMPARE.w(), ArmoryLayout.COMPARE.h()); }

    /** The table: where its first core begins, and the width of each. */
    public static final int TABLE_FIRST = 44;

    public static int tableColumn(int cores) { return (ArmoryLayout.TABLE.w() - TABLE_FIRST - 2) / Math.max(1, cores); }

    /** The room of a piece as cells, one for each unit it takes; too many for that: a bar. */
    private static void cells(Ui g, int x, int y, int w, int used, int room) {
        if (room <= 0) return;
        int each = w / room;
        if (each < 3) {
            g.fill(x, y, w, 5, 0xFF1D2327);
            g.fill(x, y, Math.min(w, w * used / room), 5, used >= room ? COPPER : 0xFF2F7FA8);
            return;
        }
        for (int i = 0; i < room; i++) g.fill(x + i * each, y, each - 1, 5, i < used ? used >= room ? COPPER : 0xFF2F7FA8 : 0xFF6A7278);
    }

    private void table(Ui g) {
        Box t = ArmoryLayout.TABLE;
        inset(g, t, 0xFF1D2327);
        int first = TABLE_FIRST, wide = tableColumn(table.get(0).length - 1);
        for (int r = 0; r < table.size(); r++) {
            String[] row = table.get(r);
            int y = t.y() + 3 + r * 9;
            if (y + 7 > t.bottom()) break;
            if (r > 0 && r % 2 == 1) g.fill(t.x() + 1, y - 1, t.w() - 2, 9, 0x18FFFFFF);
            g.text(cut(g, row[0], first - 3, SMALL), t.x() + 3, y, SMALL, QUIET);
            for (int c = 1; c < row.length; c++)
                centred(g, row[c], t.x() + first + (c - 1) * wide + wide / 2, y, wide - 2, SMALL, r == 0 ? 0xFF000000 | tableColours[c - 1] : c - 1 == tableNow ? PALE : 0xFFA9B4BC);
        }
        if (tableNow >= 0) outline(g, new Box(t.x() + first + tableNow * wide, t.y() + 1, wide, t.h() - 2), COPPER);
    }

    private void settings(Ui g) {
        Box p = ArmoryLayout.PAGE;
        g.text(cut(g, g.say("gui.mio_icif.armory.io"), p.w(), SMALL), p.x(), p.y() + 1, SMALL, INK);
        for (int i = 0; i < 3; i++) {
            Box b = ArmoryLayout.access(i);
            key(g, b, access[i], true, accessMode == i, over(b));
        }
        for (int i = 0; i < accessTip.size() && i < 2; i++) g.text(accessTip.get(i), ArmoryLayout.ACCESS_TIP.x(), ArmoryLayout.ACCESS_TIP.y() + i * 7, SMALL, SOFT);
        g.text(cut(g, g.say("gui.mio_icif.armory.upgrades"), 56, SMALL), p.x(), 142, SMALL, INK);
        for (int i = 0; i < upgrades.size() && i < 3; i++) g.text(cut(g, upgrades.get(i), ArmoryLayout.UPGRADE_TEXT.w(), SMALL), ArmoryLayout.UPGRADE_TEXT.x(), ArmoryLayout.UPGRADE_TEXT.y() + i * 8, SMALL, SOFT);
        for (int i = 0; i < places.size() && i < 3; i++) {
            int y = ArmoryLayout.PLACES.y() + i * 9;
            g.fill(p.x(), y + 1, 3, 5, 0xFF000000 | places.get(i).colour);
            g.text(cut(g, places.get(i).name, p.w() - 6, SMALL), p.x() + 6, y, SMALL, INK);
        }
        g.text(cut(g, owner, p.w(), SMALL), p.x(), ArmoryLayout.OWNER.y(), SMALL, INK);
        key(g, ArmoryLayout.UNBIND, unbind.label, unbind.can, false, over(ArmoryLayout.UNBIND));
        g.text(cut(g, unbindHint, ArmoryLayout.UNBIND_TEXT.w(), SMALL), ArmoryLayout.UNBIND_TEXT.x(), ArmoryLayout.UNBIND_TEXT.y() + 4, SMALL, INK_AMBER);
    }

    // ------------------------------------------------------------------ parts

    /** A ceramic key with a copper edge. Down: it sank, and light stands in the gap over it. Refused: grey, without the edge. */
    private static void key(Ui g, Box b, String label, boolean can, boolean down, boolean hot) {
        g.fill(b.x(), b.y(), b.w(), b.h(), GRAPHITE);
        int x = b.x() + 1, y = b.y() + 1, w = b.w() - 2, h = b.h() - 2;
        if (down) {
            g.fill(x, y, w, h, 0xFF39414A);
            g.fill(x, y, w, 1, BLUE);
        } else if (can) {
            g.fill(x, y, w, h, hot ? 0xFFDFE5E8 : CERAMIC);
            g.fill(x, y, w, 1, CERAMIC_HI);
            g.fill(x, y + h - 1, w, 1, hot ? 0xFFE0B877 : COPPER);
        } else {
            g.fill(x, y, w, h, 0xFF8E9498);
            g.fill(x, y + h - 1, w, 1, 0xFF6F757A);
        }
        if (label.isEmpty()) return;
        String t = cut(g, label, w - 2, SMALL);
        g.text(t, b.x() + (b.w() - g.width(t, SMALL)) / 2F, b.y() + (b.h() - 6) / 2F, SMALL, down ? PALE : can ? INK : 0xFF555B60);
    }

    private static void inset(Ui g, Box b, int argb) {
        g.fill(b.x(), b.y(), b.w(), b.h(), 0xFF373C41);
        g.fill(b.x() + 1, b.y() + 1, b.w() - 1, b.h() - 1, 0xFFFFFFFF);
        g.fill(b.x() + 1, b.y() + 1, b.w() - 2, b.h() - 2, argb);
    }

    private static void outline(Ui g, Box b, int argb) {
        g.fill(b.x(), b.y(), b.w(), 1, argb);
        g.fill(b.x(), b.bottom() - 1, b.w(), 1, argb);
        g.fill(b.x(), b.y() + 1, 1, b.h() - 2, argb);
        g.fill(b.right() - 1, b.y() + 1, 1, b.h() - 2, argb);
    }

    private static void digit(Ui g, int x, int y, int i, int argb) {
        for (int k = 0; k < 15; k++) if ((DIGITS[i] >> 14 - k & 1) != 0) g.fill(x + k % 3, y + k / 3, 1, 1, argb);
    }

    private static void centred(Ui g, String text, int x, float y, int room, float size, int argb) {
        String t = cut(g, text, room, size);
        g.text(t, x - g.width(t, size) / 2F, y, size, argb);
    }

    /** {@code text} as far as it fits, with dots for the rest. */
    static String cut(Ui g, String text, float room, float size) {
        if (g.width(text, size) <= room) return text;
        int end = text.length();
        while (end > 0 && g.width(text.substring(0, end) + "…", size) > room) end--;
        return end == 0 ? "" : text.substring(0, end).stripTrailing() + "…";
    }

    /** Marks that never begin a line. */
    private static final String NO_START = "，。、：；？！”）」』ー…";

    /** {@code text} in lines of the small size that fit into {@code room}: at spaces, else between any two letters. */
    public static List<String> wrap(Ui g, String text, float room) {
        List<String> out = new ArrayList<>();
        String rest = text.strip();
        while (!rest.isEmpty()) {
            int end = rest.length();
            if (g.width(rest, SMALL) > room) {
                end = 1;
                while (end < rest.length() && g.width(rest.substring(0, end + 1), SMALL) <= room) end++;
                int space = rest.lastIndexOf(' ', end);
                if (space > 0) end = space;
                else while (end > 1 && NO_START.indexOf(rest.charAt(end)) >= 0) end--;
            }
            out.add(rest.substring(0, end).stripTrailing());
            rest = rest.substring(end).stripLeading();
        }
        return out;
    }

    private static void paragraph(Ui g, String text, Box b, int argb) {
        List<String> lines = wrap(g, text, b.w());
        for (int i = 0; i < lines.size() && i * 8 + 6 < b.h(); i++) g.text(lines.get(i), b.x(), b.y() + 2 + i * 8, SMALL, argb);
    }

    /** The colour of a word on the light panel for its colour on a dark one. */
    private static int ink(int lit) { return lit == AMBER || lit == RED ? INK_AMBER : lit == PALE ? INK_GOOD : lit == QUIET ? SOFT : 0xFF2A5D8A; }

    static String compact(double v) {
        return v >= 1e9 ? String.format(java.util.Locale.ROOT, "%.2fG", v / 1e9) : v >= 1e6 ? String.format(java.util.Locale.ROOT, "%.2fM", v / 1e6)
            : v >= 1e4 ? String.format(java.util.Locale.ROOT, "%.1fk", v / 1e3) : String.format(java.util.Locale.ROOT, "%.0f", v);
    }

    /** The state in the colour in which the heads of the hall say it. */
    public static int colour(Work work) {
        return switch (work) {
            case FAULT -> RED;
            case REPAIR, OUT, RETURN -> AMBER;
            case READY -> PALE;
            case DARK, EMPTY -> QUIET;
            default -> BLUE;
        };
    }
}
