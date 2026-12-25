package com.miophas.singularity_iteration.uipreview;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.world.inventory.Slot;

/**
 * What can be read from a drawn frame: text that is cut, leaves the window, or lies on other text or on a slot; weak contrast;
 * raw keys; controls that the arrow keys do not reach.
 */
final class Audit {
    /** Tooltips are drawn from here on. */
    static final float TOOLTIP = 350;
    private static final float ITEM_COUNT = 150;
    /** The label of a control that cannot be used now ({@code SiButton}): weak on purpose. */
    private static final int DISABLED = 0x7C7C7C;
    private static final Pattern RAW_KEY = Pattern.compile("\\b[a-z_]+\\.mio_icif\\.[a-z0-9_.]+|%[sd]|%\\d\\$s");
    private static final Pattern LONG_NUMBER = Pattern.compile("(?<![\\d,.])\\d{5,}(?![\\d,])");

    private Audit() {}

    record Finding(String kind, String text, String detail) {}

    static List<Finding> of(Screen screen, List<RecordingFont.Line> lines, NativeImage picture, double scale) {
        List<Finding> found = new ArrayList<>();
        List<RecordingFont.Line> flat = lines.stream().filter(l -> l.depth() < ITEM_COUNT).toList();
        var whole = new java.util.HashSet<>(Language.getInstance().getLanguageData().values());   // a text may end with "…" by itself
        int left = 0, top = 0, right = screen.width, bottom = screen.height;
        AbstractContainerScreen<?> window = screen instanceof AbstractContainerScreen<?> w ? w : null;
        for (RecordingFont.Line line : lines) {
            if (line.x() < -0.5 || line.y() < -0.5 || line.right() > screen.width + 0.5 || line.bottom() > screen.height + 0.5) found.add(new Finding("offscreen", line.text(), at(line)));
            if (line.text().endsWith("…") && !whole.contains(line.text())) found.add(new Finding("cut", line.text(), at(line)));
            if (RAW_KEY.matcher(line.text()).find()) found.add(new Finding("raw key", line.text(), at(line)));
            if (LONG_NUMBER.matcher(line.text()).find()) found.add(new Finding("number", line.text(), at(line)));
        }
        if (window != null) {
            left = window.getGuiLeft();
            top = window.getGuiTop();
            right = left + window.getXSize();
            bottom = top + window.getYSize();
        }
        for (int i = 0; i < flat.size(); i++) {
            RecordingFont.Line a = flat.get(i);
            boolean starts = a.x() >= left - 0.5 && a.x() < right && a.y() >= top - 0.5 && a.y() < bottom;
            if (window != null && starts && (a.right() > right + 0.5 || a.bottom() > bottom + 0.5)) found.add(new Finding("leaves window", a.text(), at(a) + " window ends " + right + "," + bottom));
            for (int j = i + 1; j < flat.size(); j++) {
                RecordingFont.Line b = flat.get(j);
                if (a.text().equals(b.text()) && Math.abs(a.x() - b.x()) < 2 && Math.abs(a.y() - b.y()) < 2) continue;   // a shadow or an outline drawn by hand
                float w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x()), h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
                if (w > 1.5 && h > 1.5) found.add(new Finding("overlap", a.text() + " | " + b.text(), at(a) + " / " + at(b)));
            }
            if (window != null) for (Slot slot : window.getMenu().slots) {
                if (!slot.isActive()) continue;
                float x = left + slot.x, y = top + slot.y;
                if (Math.min(a.right(), x + 16) - Math.max(a.x(), x) > 1 && Math.min(a.bottom(), y + 16) - Math.max(a.y(), y) > 1) {
                    found.add(new Finding("on slot", a.text(), at(a) + " slot " + slot.index));
                    break;
                }
            }
            if (picture != null && (a.color() & 0xFFFFFF) != DISABLED) {
                double contrast = contrast(a, picture, scale);
                if (contrast < 4.4) found.add(new Finding("contrast", a.text(), String.format(java.util.Locale.ROOT, "%.1f #%06X %s", contrast, a.color() & 0xFFFFFF, at(a))));
            }
        }
        if (screen instanceof Pointer.Host host) keyboard(host, screen, found);
        return found;
    }

    /** Every control must be reachable from every other one with the arrow keys alone. */
    private static void keyboard(Pointer.Host host, Screen screen, List<Finding> found) {
        Pointer.Spots spots = new Pointer.Spots();
        host.spots(spots);
        List<int[]> all = spots.all();
        boolean[][] step = new boolean[all.size()][all.size()];
        for (int i = 0; i < all.size(); i++) {
            int[] p = all.get(i);
            double x = p[0] + p[2] / 2.0, y = p[1] + p[3] / 2.0;
            if (x < 0 || y < 0 || x > screen.width || y > screen.height) found.add(new Finding("keyboard", "outside the screen", box(p)));
            for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int[] to = Pointer.next(all, x, y, way[0], way[1]);
                if (to != null) step[i][all.indexOf(to)] = true;
            }
        }
        for (boolean back : new boolean[] {false, true}) {
            boolean[] seen = new boolean[all.size()];
            java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<>();
            if (!all.isEmpty()) { seen[0] = true; open.add(0); }
            while (!open.isEmpty()) {
                int i = open.remove();
                for (int j = 0; j < all.size(); j++) if (!seen[j] && (back ? step[j][i] : step[i][j])) { seen[j] = true; open.add(j); }
            }
            for (int i = 0; i < seen.length; i++) if (!seen[i]) found.add(new Finding("keyboard", back ? "no way out" : "no way in", box(all.get(i))));
        }
    }

    /** How many places of {@code screen} the arrow keys reach; -1 for a screen that leaves them to Minecraft. */
    static int controls(Screen screen) {
        if (!(screen instanceof Pointer.Host host)) return -1;
        Pointer.Spots spots = new Pointer.Spots();
        host.spots(spots);
        return spots.all().size();
    }

    private static String box(int[] p) { return "@" + p[0] + "," + p[1] + " " + p[2] + "x" + p[3]; }

    private static String at(RecordingFont.Line line) { return String.format(java.util.Locale.ROOT, "@%.0f,%.0f %.0fx%.0f", line.x(), line.y(), line.width(), line.height()); }

    /** The contrast (WCAG) between the darkest or lightest text pixel in the box and the colour that is there most. */
    private static double contrast(RecordingFont.Line line, NativeImage picture, double scale) {
        int x0 = (int) Math.max(0, (line.x() - 1) * scale), y0 = (int) Math.max(0, (line.y() - 1) * scale),
            x1 = (int) Math.min(picture.getWidth(), (line.right() + 1) * scale), y1 = (int) Math.min(picture.getHeight(), (line.bottom() + 1) * scale);
        Map<Integer, Integer> count = new HashMap<>();
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) count.merge(picture.getPixelRGBA(x, y) & 0xFFFFFF, 1, Integer::sum);
        if (count.isEmpty()) return 21;
        int ground = count.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
        double best = 1;
        for (var entry : count.entrySet()) if (entry.getValue() >= 3) best = Math.max(best, ratio(entry.getKey(), ground));
        return best;
    }

    private static double ratio(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Of a colour as {@link NativeImage} keeps it (blue high). */
    private static double luminance(int abgr) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = (abgr >> 8 * i & 255) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }
}
