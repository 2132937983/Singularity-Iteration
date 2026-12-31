package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.suit.Desk;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.121: the readout window of the generator screens in the vanilla look and font. While it is open
 * ({@link #begin}), the reading lines ({@link WindRoseView#line}, {@code MimicScreen.line}) are collected instead of drawn;
 * {@link #end} draws a sunk grey window and writes them in the vanilla font (one font pixel a GUI pixel), each line
 * broken at its " · " separators onto as many rows as it needs.
 */
@OnlyIn(Dist.CLIENT)
public final class ReadoutPanel {
    private ReadoutPanel() {}

    public static final int ROW_H = 10, TEXT = SiGuiTheme.INK & 0xFFFFFF;
    private record Entry(int order, int seq, Component text, int rgb) {}
    private static List<Entry> open;
    private static int seq;

    public static void begin() { open = new ArrayList<>(); seq = 0; head = null; side = null; }

    private static Component head, side;
    private static int sideRgb;

    /**
     * 0.1.11.145: the main readout (the screen's most important figure, usually its output), written twice the vanilla
     * font size above the lines, with {@code sideText} (a share of the rating, or why it stands) right-aligned on its row
     * in {@code sideColour}. When both do not fit on the row, the side text goes down as the first line.
     */
    public static void headline(Component headline, Component sideText, int sideColour) {
        head = headline; side = sideText; sideRgb = sideColour;
    }

    public static boolean active() { return open != null; }

    /** Adds a line; lines are written by {@code order}, then in the order they came. */
    public static void add(int order, Component text, int rgb) {
        if (open != null) open.add(new Entry(order, seq++, text, rgb));
    }

    /** 0.1.11.144: the third level of text (the calm layout's muted lines). */
    public static final int MUTED = SiGuiTheme.DIM & 0xFFFFFF;

    /**
     * Writes the collected lines in the area at (x, y) (outer edge, w x h; the window's left edge is x + 1) and closes the
     * panel. 0.1.11.144 (calm layout): no window, the text sits on the panel; the first line in the body colour, the
     * later lines muted, a line in a state colour (running, fault) keeps it.
     *
     * <p>0.1.11.181: returns the lines in full when any of them was cut short or left out (the screens show them when the
     * mouse is over the readouts), else an empty list.
     */
    public static List<Component> end(GuiGraphics g, int x, int y, int w, int h) {
        List<Entry> lines = open;
        open = null;
        if (lines == null) return List.of();
        lines.sort((a, b) -> a.order != b.order ? Integer.compare(a.order, b.order) : Integer.compare(a.seq, b.seq));
        List<Component> full = new ArrayList<>();
        for (Entry e : lines) full.add(e.text);
        Font font = Desk.font();
        int maxW = w - 2, rows = (h - 4) / ROW_H, ty = y + 4, used = 0;
        x -= 3;   // the text starts at the window's left edge (x + 1); it was 3 pixels inside the window
        boolean firstLine = true, cutShort = false;
        Component headline = head, sideText = side;
        head = null; side = null;
        if (headline != null) {
            int left = x + 4, right = x + 3 + w - 1;
            boolean below = sideText != null && 2 * font.width(headline) + 8 + font.width(sideText) > right - left;
            g.pose().pushPose();
            g.pose().translate(left, y + 2, 0);
            g.pose().scale(2F, 2F, 1F);
            g.drawString(font, headline, 0, 0, SiGuiTheme.INK, false);
            g.pose().popPose();
            if (sideText != null && !below) g.drawString(font, sideText, right - font.width(sideText), y + 6, sideRgb & 0xFFFFFF, false);
            if (below) lines.add(0, new Entry(Integer.MIN_VALUE, -1, sideText, sideRgb));
            if (sideText != null) full.add(0, sideText);
            ty = y + 23;
            rows = (h - 23) / ROW_H + ((h - 23) % ROW_H >= 8 ? 1 : 0);
            firstLine = true;
        }
        for (Entry e : lines) {
            int colour = vanilla(e.rgb);
            if (colour == TEXT && !firstLine) colour = MUTED;
            if (colour == TEXT || colour == MUTED) firstLine = false;
            // the pieces: the " · " parts, a part too wide for a row broken into its words
            List<String> pieces = new ArrayList<>(), joins = new ArrayList<>();
            for (String part : e.text.getString().split(" · ")) {
                if (font.width(part) <= maxW) { pieces.add(part); joins.add(" · "); continue; }
                boolean first = true;
                for (String word : part.split(" ")) { pieces.add(word); joins.add(first ? " · " : " "); first = false; }
            }
            String row = "";
            for (int k = 0; k < pieces.size(); k++) {
                String next = row.isEmpty() ? pieces.get(k) : row + joins.get(k) + pieces.get(k);
                if (!row.isEmpty() && font.width(next) > maxW) {
                    if (used >= rows) return full;
                    if (font.width(row) > maxW) cutShort = true;
                    g.drawString(font, CutText.fit(font, row, maxW), x + 4, ty, colour, false);
                    ty += ROW_H; used++;
                    row = pieces.get(k);
                } else {
                    row = next;
                }
            }
            if (!row.isEmpty()) {
                if (used >= rows) return full;
                if (font.width(row) > maxW) cutShort = true;
                g.drawString(font, CutText.fit(font, row, maxW), x + 4, ty, colour, false);
                ty += ROW_H; used++;
            }
        }
        return cutShort ? full : List.of();
    }

    /** Where a line may end: before " · ", an arrow or a bracket. */
    private static final Pattern BREAKS = Pattern.compile("(?= · )|(?= → )|(?=（)|(?= \\()");

    /** 0.1.11.455: a line of this order or later is never left out for the ones before it (the time that the fuel lasts). */
    public static final int LAST = 9;

    /**
     * 0.1.11.455: the readouts of a machine window: the headline with the state beside it, {@code gap} pixels for the power meter, then one
     * row for each line. A line that is too long loses its last " · " parts, or takes a row that is left over; every line is in the
     * returned list in full when anything was left out. No row is ever written over the edge of the area.
     */
    public static List<Component> tight(GuiGraphics g, int x, int y, int w, int h, int gap) {
        List<Entry> lines = open;
        open = null;
        if (lines == null) return List.of();
        lines.sort((a, b) -> a.order != b.order ? Integer.compare(a.order, b.order) : Integer.compare(a.seq, b.seq));
        List<Component> full = new ArrayList<>();
        for (Entry e : lines) full.add(e.text);
        Font font = Desk.font();
        Component headline = head, sideText = side;
        head = null;
        side = null;
        boolean cut = false;
        if (headline != null) {
            g.pose().pushPose();
            g.pose().translate(x, y + 2, 0);
            g.pose().scale(2F, 2F, 1F);
            g.drawString(font, headline, 0, 0, SiGuiTheme.INK, false);
            g.pose().popPose();
            if (sideText != null) {
                full.add(0, sideText);
                int room = w - 2 * font.width(headline) - 8;
                String whole = sideText.getString(), first = whole.split(" · ")[0];
                String shown = font.width(whole) <= room ? whole : first;
                if (font.width(shown) <= room) {
                    g.drawString(font, shown, x + w - font.width(shown), y + 6, sideRgb & 0xFFFFFF, false);
                    cut = !shown.equals(whole);
                } else {
                    lines.add(0, new Entry(Integer.MIN_VALUE, -1, sideText, sideRgb));
                }
            }
        }
        int ty = y + 23 + gap, free = Math.max(0, h - 23 - gap), rows = free / ROW_H + (free % ROW_H >= 8 ? 1 : 0);
        while (lines.size() > rows) {
            if (rows == 0) return full;
            lines.remove(lines.size() > 1 && lines.getLast().order >= LAST ? lines.size() - 2 : lines.size() - 1);
            cut = true;
        }
        int spare = rows - lines.size();
        boolean first = true;
        for (Entry e : lines) {
            int colour = vanilla(e.rgb);
            if (colour == TEXT && !first) colour = MUTED;
            if (colour == TEXT || colour == MUTED) first = false;
            String[] parts = BREAKS.split(e.text.getString());
            for (int at = 0; at < parts.length; ) {
                StringBuilder row = new StringBuilder(parts[at++].replaceFirst("^ (· )?", ""));
                while (at < parts.length && font.width(row + parts[at]) <= w) row.append(parts[at++]);
                if (font.width(row.toString()) > w) cut = true;
                g.drawString(font, CutText.fit(font, row.toString(), w), x, ty, colour, false);
                ty += ROW_H;
                if (at < parts.length && spare-- <= 0) {
                    spare = 0;
                    cut = true;
                    break;
                }
            }
        }
        return cut ? full : List.of();
    }

    /** The screens' ink colours become the vanilla text colour; the state colours stay. */
    private static int vanilla(int rgb) {
        rgb |= 0xFF000000;
        return rgb == SiGuiTheme.INK || rgb == SiGuiTheme.DIM ? TEXT : rgb;
    }
}
