// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.machine.MinerState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * 0.1.11.251: the state of a miner in a strip on top of its screen; the tooltip has what to do about it and what was left
 * out. Until the screens themselves are made anew (miner overhaul K3).
 */
final class MinerStateStrip {
    private static final int HEIGHT = 17, PAD = 7, LAMP = 5, GAP = 5;
    private int x, y, width;

    static int colour(MinerState state) {
        if (state == MinerState.SLOWED) return 0xFFE0A020;
        return switch (state.lamp) {
            case RUNNING -> 0xFF3FBF5F;
            case OFF -> 0xFF4C8FD6;
            case NO_POWER -> 0xFFE0A020;
            case BLOCKED -> 0xFFD8402F;
        };
    }

    /** Centred over the screen, as wide as the text needs. */
    void draw(GuiGraphics g, Font font, int left, int top, int screenWidth, MinerState state, int percent) {
        FormattedCharSequence text = Component.translatable(state.titleKey(), percent).getVisualOrderText();
        int textWidth = font.width(text);
        width = textWidth + LAMP + GAP + 2 * PAD;
        x = left + (screenWidth - width) / 2;
        y = Math.max(0, top - HEIGHT + 1);
        VanillaFrame.panel(g, x, y, width, HEIGHT);
        g.fill(x + PAD - 1, y + 5, x + PAD + LAMP + 1, y + 12, 0xFF2B2B2B);
        g.fill(x + PAD, y + 6, x + PAD + LAMP, y + 11, colour(state));
        g.drawString(font, text, x + PAD + LAMP + GAP, y + 5, VanillaFrame.TITLE, false);
    }

    void tooltip(GuiGraphics g, Font font, int mouseX, int mouseY, MinerState state, int power, int remaining, int skipped, boolean unloaded) {
        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + HEIGHT) return;
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.translatable(state.hintKey(), String.format("%,d", power)), 200));
        if (remaining > 0) lines.addAll(font.split(Component.translatable("gui.mio_icif.miner.remaining", String.format("%,d", remaining)).withStyle(ChatFormatting.GRAY), 200));
        if (skipped > 0) lines.addAll(font.split(Component.translatable("gui.mio_icif.miner.skipped", skipped).withStyle(ChatFormatting.GRAY), 200));
        if (unloaded && state != MinerState.DONE_UNLOADED)
            lines.addAll(font.split(Component.translatable("gui.mio_icif.miner.missed_unloaded").withStyle(ChatFormatting.GRAY), 200));
        g.renderTooltip(font, lines, mouseX, mouseY);
    }
}
