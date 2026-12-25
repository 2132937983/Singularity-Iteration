package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * SI "clean modern IC2" GUI theme for code-drawn widgets (matte light grey, thin flat
 * outlines, light inset displays with dark text, one steel-blue accent).
 *
 * <p>0.1.11.183: the panel, outline, bevels and slots are the vanilla container's (as {@link VanillaFrame}, which the
 * processing machines and generators use); the textures were recoloured to match (tools/gui_vanilla_111183.py). The wells
 * are the light paper of the readout windows.
 */
@OnlyIn(Dist.CLIENT)
public final class SiGuiTheme {
    private SiGuiTheme() {}

    public static final int OUTLINE = VanillaFrame.OUTLINE;
    public static final int BEVEL_HI = VanillaFrame.LIGHT;
    public static final int BEVEL_LO = VanillaFrame.SHADOW;
    public static final int PANEL_TOP = VanillaFrame.PANEL;
    public static final int PANEL_BOTTOM = VanillaFrame.PANEL;
    public static final int SLOT_FILL = VanillaFrame.SLOT;
    public static final int SLOT_SHADOW = VanillaFrame.SLOT_DARK;
    public static final int SLOT_HI = VanillaFrame.LIGHT;
    /** The light window sunk into a panel, and its grid. */
    public static final int PAPER = 0xFFF4F6F4, PAPER_GRID = 0xFFE2E6E2;
    /** Text on the panel and on paper: the reading, and what goes with it. */
    public static final int INK = 0xFF1C2524, DIM = 0xFF4A5558;
    /**
     * 0.1.11.397: one colour, one meaning, on a light surface: it works; it waits or wants a look; it has stopped or is
     * dangerous; chosen, the main action or energy. Dark screens and lit lamps use the same four from {@link DspUi}.
     * 0.1.11.446: darker, thus each has a contrast of 4.5 to 1 (WCAG AA) on the panel (it was 2.9 to 4.1).
     */
    public static final int GOOD = 0xFF1F5E3F, WARN = 0xFF7E4410, BAD = 0xFF9E2418, ACCENT = 0xFF265680;
    /** The light end of an energy bar, and the accent of something at rest. */
    public static final int ACCENT_LIGHT = 0xFF6E9ACB;
    public static final int LED_OFF = 0xFF9AA0A6;

    /** The colour of the same meaning on a dark screen or in a lit lamp; any other colour as it is. */
    public static int lit(int color) {
        return switch (color) {
            case GOOD -> DspUi.GREEN;
            case WARN -> DspUi.ORANGE;
            case BAD -> DspUi.RED;
            case ACCENT -> DspUi.CYAN;
            default -> color;
        };
    }

    /** The window panel (0.1.11.183: the vanilla container's, {@link VanillaFrame#panel}). */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        VanillaFrame.panel(g, x, y, w, h);
    }

    /** 18x18 inventory slot frame (item drawn at x + 1, y + 1; 0.1.11.183: the vanilla slot). */
    public static void slot(GuiGraphics g, int x, int y) {
        VanillaFrame.slot(g, x, y);
    }

    /** Light inset display (dark text) with a faint grid. */
    public static void well(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, SLOT_HI);
        g.fill(x, y, x + w - 1, y + h - 1, SLOT_SHADOW);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PAPER);
        for (int gx = x + 8; gx < x + w - 1; gx += 8) g.fill(gx, y + 1, gx + 1, y + h - 1, PAPER_GRID);
        for (int gy = y + 8; gy < y + h - 1; gy += 8) g.fill(x + 1, gy, x + w - 1, gy + 1, PAPER_GRID);
    }

    /** Horizontal gauge inside a well-style frame. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, int from, int to) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, SLOT_SHADOW);
        g.fill(x, y, x + w, y + h, PAPER);
        int filled = (int) Math.round(w * Math.max(0, Math.min(1, fraction)));
        if (filled > 0) g.fillGradient(x, y, x + filled, y + h, from, to);
    }

    /** Small round status lamp (5x5) with a bezel; lit in the meaning of {@code color} (GOOD/WARN/BAD) or LED_OFF. */
    public static void led(GuiGraphics g, int x, int y, int color) {
        color = lit(color);
        g.fill(x + 1, y, x + 4, y + 5, SLOT_SHADOW);
        g.fill(x, y + 1, x + 5, y + 4, SLOT_SHADOW);
        g.fill(x + 1, y + 1, x + 4, y + 4, color);
        g.fill(x + 1, y + 1, x + 2, y + 2, 0x80FFFFFF);
    }

    /** Engraved horizontal groove (shadow line + highlight line). */
    public static void groove(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, VanillaFrame.SLOT);
        g.fill(x, y + 1, x + w, y + 2, VanillaFrame.LIGHT);
    }

    /** 0.1.11.398: the ink on a light shell for a text colour of the dark screens ({@link DspUi}); any other colour stays. */
    public static int ink(int colour) {
        return switch (colour) {
            case DspUi.TEXT -> INK;
            case DspUi.TEXT_DIM -> DIM;
            case DspUi.CYAN -> ACCENT;
            case DspUi.ORANGE -> WARN;
            case DspUi.GREEN -> GOOD;
            case DspUi.RED -> BAD;
            case DspUi.FRAME -> VanillaFrame.SLOT;
            default -> colour;
        };
    }
}
