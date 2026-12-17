// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 0.1.11.314: the buttons and tabs of the equipment console (the look the player chose to keep), shared with the Armory
 * block screen. A button is a dark field with a one-pixel outline in its colour and a darker bottom line; a tab is a
 * black-edged bevelled grey box, and the open one is dark with a cyan line at its foot. One colour, one meaning:
 * {@link #MAIN} the main action or the chosen option, {@link #NORMAL} any other action, {@link #WARN} a missing
 * condition, {@link #DANGER} a dangerous action; a button that cannot be used is drawn in {@link #OFF}.
 */
public final class ConsoleUi {
    private ConsoleUi() {}

    public static final int MAIN = DspUi.CYAN, NORMAL = 0xFF8FA3AE, OFF = 0xFF4A5A63, WARN = DspUi.ORANGE, DANGER = DspUi.RED;
    /** The field under a button, so it reads the same on the dark console and on a light vanilla panel. */
    private static final int BASE = 0xFF0C1720;

    public static void button(GuiGraphics g, Font font, int x, int y, int w, int h, String label, boolean hot, int color, boolean enabled) {
        int c = enabled ? color : OFF;
        g.fill(x, y, x + w, y + h, BASE);
        g.fill(x, y, x + w, y + h, (c & 0x00FFFFFF) | (hot && enabled ? 0x70000000 : 0x30000000));
        g.renderOutline(x, y, w, h, c);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, (c & 0x00FFFFFF) | 0xA0000000);
        int room = Math.max(4, w - 4);
        if (DspUi.smallWidth(font, label) > room) label = font.plainSubstrByWidth(label, (int) (room / 0.75F));
        int tw = DspUi.smallWidth(font, label);
        DspUi.small(g, font, label, x + (w - tw) / 2, y + (h - 6) / 2, enabled ? DspUi.TEXT : DspUi.TEXT_DIM);
    }

    /** 0.1.11.398: the button of {@link ShellUi}'s dark screens: the label in the game's size when it fits; a chosen one ({@code on}) is filled. */
    static void key(GuiGraphics g, Font font, int x, int y, int w, int h, String label, boolean hot, int color, boolean on, boolean enabled) {
        boolean large = font.width(label) <= w - 4;
        button(g, font, x, y, w, h, large ? "" : label, hot || on, color, enabled);
        if (large) g.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, enabled ? DspUi.TEXT : DspUi.TEXT_DIM, false);
    }

    /** A pictogram drawn into a tab at (x, y) in {@code color}, about 8 x 7 pixels. */
    @FunctionalInterface
    public interface Icon {
        void draw(GuiGraphics g, int x, int y, int color);
    }

    public static void tab(GuiGraphics g, Font font, int x, int y, int w, int h, boolean on, boolean hot, Icon icon, String label) {
        g.fill(x, y, x + w, y + h, SiGuiTheme.OUTLINE);
        if (on) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, DspUi.BG);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, DspUi.CYAN);
        } else {
            g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, hot ? 0xFFF3F8FC : 0xFFE6E9EC, hot ? 0xFFC9DCEE : 0xFFC4C8CD);
        }
        int textX = x + 4;
        if (icon != null) {
            icon.draw(g, x + 2, y + 3, on ? DspUi.CYAN : 0xFF4A5560);
            textX = x + 11;
        }
        String text = font.plainSubstrByWidth(label, (int) ((x + w - 1 - textX) / 0.75F));
        DspUi.small(g, font, text, textX, y + 4, on ? DspUi.TEXT : SiGuiTheme.INK);
    }

    // ---- pictograms of the Armory screen's side panel

    /** A standing figure (the preview). */
    public static void figureIcon(GuiGraphics g, int x, int y, int c) {
        g.fill(x + 3, y, x + 5, y + 2, c);
        g.fill(x + 1, y + 2, x + 7, y + 4, c);
        g.fill(x + 2, y + 4, x + 6, y + 5, c);
        g.fill(x + 2, y + 5, x + 3, y + 7, c);
        g.fill(x + 5, y + 5, x + 6, y + 7, c);
    }

    /** A spanner (the modification bay). */
    public static void spannerIcon(GuiGraphics g, int x, int y, int c) {
        g.fill(x + 5, y, x + 7, y + 1, c);
        g.fill(x + 4, y + 1, x + 5, y + 3, c);
        g.fill(x + 7, y + 1, x + 8, y + 3, c);
        g.fill(x + 5, y + 3, x + 7, y + 4, c);
        g.fill(x + 3, y + 3, x + 5, y + 5, c);
        g.fill(x + 1, y + 5, x + 3, y + 7, c);
    }

    /** A cog (the settings). */
    public static void cogIcon(GuiGraphics g, int x, int y, int c) {
        g.fill(x + 1, y + 1, x + 7, y + 6, c);
        g.fill(x + 3, y, x + 5, y + 7, c);
        g.fill(x, y + 2, x + 8, y + 5, c);
        g.fill(x + 3, y + 2, x + 5, y + 5, on(c));
    }

    private static int on(int c) { return c == DspUi.CYAN ? DspUi.BG : 0xFFD8DCE0; }
}
