// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import static com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.*;

import com.miophas.singularity_iteration.common.machine.MinerState;
import com.miophas.singularity_iteration.common.menu.producer.MinerMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * 0.1.11.253 (miner overhaul K3): the readings of both miners under their window, in the calm layout: the main number at
 * twice the font size, the state, then speed, time left and power. The tooltip says what to do and what was left out.
 */
final class MinerReadout {
    static final String K = "gui.siteration.miner.";
    static final int HEIGHT = 36;
    private int x, y, width;

    /** RGB on the light panel. */
    static int ink(MinerState state) {
        if (state == MinerState.SLOWED) return 0x8A5A00;
        return switch (state.lamp) {
            case RUNNING -> 0x2F6E4F;
            case OFF -> 0x5B6867;
            case NO_POWER -> 0x8A5A00;
            case BLOCKED -> 0xC0392B;
        };
    }

    static String grouped(int n) { return String.format(Locale.ROOT, "%,d", n); }

    static Component time(int seconds) {
        String k = "gui.siteration.pump.time.";
        if (seconds >= 3600) return Component.translatable(k + "hm", seconds / 3600, seconds % 3600 / 60);
        if (seconds >= 60) return Component.translatable(k + "ms", seconds / 60, seconds % 60);
        return Component.translatable(k + "s", seconds);
    }

    /** {@code small} follows the main number in the normal size; {@code headWidth}: what both may take (a button may stand beside them). */
    void draw(GuiGraphicsExtractor g, Font font, MinerMenu menu, Component head, Component small, String speedKey, int left, int top, int w, int headWidth) {
        x = left; y = top; width = w;
        Component big = fit(font, head, headWidth / 2);
        VanillaFrame.bigText(g, big, x, y, 0x1C2524);
        int used = 2 * font.width(big) + 4;
        if (used < headWidth) g.text(font, fit(font, small, headWidth - used), x + used, y + 7, GuiInk.text(ReadoutPanel.MUTED), false);
        MinerState state = menu.state();
        mio_icif_screen.drawFitted(g, font, Component.translatable(state.titleKey(), menu.reading(PERCENT)), x, y + 17, w, ink(state), false);
        MutableComponent line = Component.empty();
        int speed = menu.reading(SPEED), seconds = menu.reading(TIME);
        if (speed > 0) line.append(Component.translatable(speedKey, String.format(Locale.ROOT, speed >= 1000 ? "%.0f" : "%.1f", speed / 10.0))).append(" · ");
        if (seconds >= 0 && speed > 0) line.append(time(seconds)).append(" · ");
        line.append(grouped(menu.reading(POWER)) + " EU/t");
        mio_icif_screen.drawFitted(g, font, line, x, y + 27, w, ReadoutPanel.MUTED, false);
    }

    static Component fit(Font font, Component c, int maxWidth) {
        if (font.width(c) <= maxWidth) return c;
        return Component.literal(font.plainSubstrByWidth(c.getString(), Math.max(0, maxWidth - font.width("…"))) + "…");
    }

    /** Draws the tooltip when the mouse is on the readings; true when it did. */
    boolean tooltip(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY, MinerMenu menu, int w) {
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + HEIGHT) return false;
        MinerState state = menu.state();
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.translatable(state.hintKey(), grouped(menu.reading(FULL_POWER))), 200));
        if (state != MinerState.SLOWED) lines.addAll(font.split(Component.translatable(K + "full_power", grouped(menu.reading(FULL_POWER))).withStyle(ChatFormatting.GRAY), 200));
        if (menu.reading(SKIPPED) > 0)
            lines.addAll(font.split(Component.translatable(K + "skipped", grouped(menu.reading(SKIPPED))).withStyle(ChatFormatting.GRAY), 200));
        if (menu.reading(UNLOADED) == 1 && state != MinerState.DONE_UNLOADED)
            lines.addAll(font.split(Component.translatable(K + "missed_unloaded").withStyle(ChatFormatting.GRAY), 200));
        g.setTooltipForNextFrame(font, lines, mouseX, mouseY);
        return true;
    }
}
