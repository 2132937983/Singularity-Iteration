package com.miophas.singularity_iteration.common.client.screen.widget;

import com.miophas.singularity_iteration.common.client.suit.Desk;
import org.jetbrains.annotations.Nullable;
import net.minecraft.client.gui.screens.Screen;
import java.util.Objects;
import java.util.function.IntConsumer;
import com.miophas.singularity_iteration.common.client.screen.control.Twice;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.client.screen.UiSound;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * The button of a light panel: a raised grey key (white upper left, dark lower right), lighter under the mouse; a chosen one
 * is pressed in with white text. Buttons on a dark screen are {@code ConsoleUi.button}. 0.1.11.397: screens that draw their
 * buttons themselves use {@link #face} and {@link #draw}, so every key looks the same.
 */
@OnlyIn(Dist.CLIENT)
public class SiButton extends Button {
    public static final int FACE = 0xFFB8B8B8, FACE_HOT = 0xFFD6E2EE;

    private boolean selected;
    private @Nullable IntConsumer move;
    private @Nullable Twice twice;
    private @Nullable DeferredHolder<SoundEvent, SoundEvent> sound = mio_icif_sounds.UI_CLICK;

    /**
     * 0.1.11.451: what the key means, as a sound (a tab, a page, a switch); null: it is silent, because what it does is heard
     * (the server's answer). A key that is on already is silent, a grey one with a reason refuses aloud.
     */
    public SiButton sound(@Nullable DeferredHolder<SoundEvent, SoundEvent> sound) { this.sound = sound; return this; }

    /**
     * 0.1.11.446: a key that goes through a list of choices: the left button, the wheel down and Enter go on by one, the
     * right button, the wheel up and Shift-Enter back. {@code move} hears +1 or -1.
     */
    public static SiButton choice(int x, int y, int w, int h, Component message, IntConsumer move) {
        SiButton key = new SiButton(x, y, w, h, message, b -> move.accept(Screen.hasShiftDown() ? -1 : 1));
        key.move = move;
        return key.sound(mio_icif_sounds.UI_SELECT);
    }

    /** 0.1.11.446: a key that asks before it does its work ({@link Twice}). */
    public SiButton asks(Twice twice) { this.twice = twice; return this; }

    private @Nullable Component reason;
    private @Nullable Tooltip hint;

    /** 0.1.11.446: grey, with {@code why} in place of its tooltip; null: the key works. */
    public SiButton because(@Nullable Component why) {
        active = why == null;
        if (Objects.equals(why, reason)) return this;
        if (reason == null) hint = getTooltip();
        reason = why;
        setTooltip(why == null ? hint : Tooltip.create(why));
        return this;
    }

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

    /** 0.1.11.446: a key whose work cannot be undone: red with the question while {@code asked}. */
    public static void question(GuiGraphics g, int x, int y, int w, int h, Component label, boolean asked, boolean hot, boolean enabled) {
        if (asked) danger(g, x, y, w, h, Component.translatable("gui.mio_icif.control.again"), hot);
        else draw(g, x, y, w, h, label, false, hot, enabled);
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
        var font = Desk.font();
        int tw = font.width(label), room = w - 4, ty = y + (h - 8) / 2 + (h >= 11 ? 1 : 0);
        if (tw <= room) g.drawString(font, label, x + (w - tw) / 2, ty, color, false);
        else {
            int drawn = Math.min(room, (int) Math.ceil(tw * Math.max(0.7F, (float) room / tw)));
            mio_icif_screen.drawFitted(g, font, label, x + (w - drawn) / 2, ty, room, color, false);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (twice != null && twice.asks(this)) question(g, getX(), getY(), width, height, getMessage(), true, isHoveredOrFocused(), true);
        else draw(g, getX(), getY(), width, height, getMessage(), selected, active && isHoveredOrFocused() && !selected, active);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (reason != null && visible && button == 0 && mouseX >= getX() && mouseX < getX() + width && mouseY >= getY() && mouseY < getY() + height)
            UiSound.play(mio_icif_sounds.UI_REJECT);
        if (move == null || !active || !visible || !isMouseOver(mouseX, mouseY) || Steps.choice(button) == 0) return super.mouseClicked(mouseX, mouseY, button);
        playDownSound(Minecraft.getInstance().getSoundManager());
        move.accept(Steps.choice(button));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (move == null || !active || !visible || !isMouseOver(mouseX, mouseY) || scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (sound != null) UiSound.step();
        move.accept(-Steps.wheel(scrollY));
        return true;
    }

    /** The key's own sound in place of the vanilla click; a key that asks first is heard in {@link #onPress}. */
    @Override
    public void playDownSound(SoundManager sounds) {
        if (!selected && twice == null) UiSound.play(sound);
    }

    @Override
    public void onPress() {
        if (selected) return;
        if (twice != null) {
            boolean sure = twice.press(this);
            UiSound.play(sure ? sound : mio_icif_sounds.UI_CLICK);
            if (!sure) return;
        }
        super.onPress();
    }
}
