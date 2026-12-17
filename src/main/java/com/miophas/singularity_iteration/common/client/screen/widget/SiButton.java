package com.miophas.singularity_iteration.common.client.screen.widget;

import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;

/**
 * The button of a light panel: a raised grey key (white upper left, dark lower right), lighter under the mouse; a chosen one
 * is pressed in with white text. Buttons on a dark screen are {@code ConsoleUi.button}. 0.1.11.397: screens that draw their
 * buttons themselves use {@link #face} and {@link #draw}, so every key looks the same.
 */
@OnlyIn(Dist.CLIENT)
public class SiButton extends Button {
    public static final int FACE = 0xFFB8B8B8, FACE_HOT = 0xFFD6E2EE;

    private boolean selected;

    public SiButton(int x, int y, int w, int h, Component message, OnPress onPress) {
        super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
    }

    /** A selected button (e.g. the current tab) is drawn lit and does not react. */
    public SiButton selected(boolean selected) { this.selected = selected; return this; }
    public boolean isSelected() { return selected; }

    /** The key without its label (fills only, so it may run in a managed batch); returns the colour for what goes on it. */
    public static int face(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean hot, boolean enabled) {
        g.fill(x, y, x + w, y + h, on ? VanillaFrame.LIGHT : VanillaFrame.SHADOW);
        g.fill(x, y, x + w - 1, y + h - 1, on ? VanillaFrame.SLOT_DARK : enabled ? VanillaFrame.LIGHT : 0xFFD8D8D8);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, on ? hot ? 0xFF666666 : VanillaFrame.SHADOW : !enabled ? 0xFFB4B4B4 : hot ? FACE_HOT : FACE);
        return on ? 0xFFFFFFFF : enabled ? SiGuiTheme.INK : 0xFF7C7C7C;
    }

    /** A red key for a dangerous action (a reactor's emergency stop). */
    public static void danger(GuiGraphics g, int x, int y, int w, int h, Component label, boolean hot) {
        face(g, x, y, w, h, false, hot, true);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SiGuiTheme.BAD);
        if (hot) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x30FFFFFF);
        label(g, x, y, w, h, label, 0xFFFFFFFF);
    }

    /** The key with a picture of 7 rows of 7 ('#' drawn), two pixels from its edge. */
    public static void icon(GuiGraphics g, int x, int y, int size, String[] rows, boolean on, boolean hot, boolean enabled) {
        picture(g, x + 2, y + 2, rows, face(g, x, y, size, size, on, hot, enabled));
    }

    public static void picture(GuiGraphics g, int x, int y, String[] rows, int color) {
        for (int j = 0; j < rows.length; j++)
            for (int i = 0; i < rows[j].length(); i++) if (rows[j].charAt(i) == '#') g.fill(x + i, y + j, x + i + 1, y + j + 1, color);
    }

    /** The small key that goes back, {@code size} pixels, with an arrow head to the left. */
    public static void back(GuiGraphics g, int x, int y, int size, boolean hot) {
        int color = face(g, x, y, size, size, false, hot, true);
        for (int i = 0; i < 4; i++) {
            g.fill(x + 3 + i, y + 5 - i, x + 4 + i, y + 6 - i, color);
            g.fill(x + 3 + i, y + 5 + i, x + 4 + i, y + 6 + i, color);
        }
    }

    /** The key and its label in the middle; a label too long for it shrinks, then ends in an ellipsis. */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, Component label, boolean on, boolean hot, boolean enabled) {
        label(g, x, y, w, h, label, face(g, x, y, w, h, on, hot, enabled));
    }

    private static void label(GuiGraphics g, int x, int y, int w, int h, Component label, int color) {
        var font = Minecraft.getInstance().font;
        int tw = font.width(label), room = w - 4, ty = y + (h - 8) / 2 + (h >= 11 ? 1 : 0);
        if (tw <= room) g.drawString(font, label, x + (w - tw) / 2, ty, color, false);
        else {
            int drawn = Math.min(room, (int) Math.ceil(tw * Math.max(0.7F, (float) room / tw)));
            mio_icif_screen.drawFitted(g, font, label, x + (w - drawn) / 2, ty, room, color, false);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        draw(g, getX(), getY(), width, height, getMessage(), selected, active && isHoveredOrFocused() && !selected, active);
    }

    /** Precision key click (original synthesized UI sound) instead of the vanilla button click. */
    @Override
    public void playDownSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(
            mio_icif_sounds.UI_CLICK.get(), 1.0F, 0.55F));
    }

    @Override
    public void onPress() {
        if (!selected) super.onPress();
    }
}
