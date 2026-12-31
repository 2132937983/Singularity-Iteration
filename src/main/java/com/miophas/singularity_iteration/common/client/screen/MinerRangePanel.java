// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import static com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.*;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader;
import com.miophas.singularity_iteration.common.client.render.MinerRangeFx;
import com.miophas.singularity_iteration.common.machine.MinerRange;
import com.miophas.singularity_iteration.common.machine.mining.AbstractMinerMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.function.IntConsumer;

/**
 * 0.1.11.255: the range of a miner. Its size stands in the corner of the window; a click turns the window into the panel
 * with the slider, the chunks and a plan of them. The border in the world follows the slider; the machine gets the value
 * when the mouse is released, or a moment after the wheel.
 */
final class MinerRangePanel {
    private static final String K = "gui.mio_icif.miner.range";
    private static final int CHIP_H = 11, KNOB = 6, SLIDER_H = 12, SEND_DELAY = 350, KEEP = 1500;
    private static final int DARK = 0xFF1B1D21, GRID = 0xFF3A4048, TEXT = 0xFFE4E8EA, DIM = 0xFF9AA4AB, WARN = 0xFFFFC24A;

    private final AbstractMinerMenu<?> menu;
    private final int colour, width, height;
    private final IntConsumer press;
    private int x, y;
    private boolean open, dragging;
    /** The radius that is chosen here but not at the machine yet, or -1. */
    private int draft = -1;
    private long sendAt = -1, draftUntil;

    MinerRangePanel(AbstractMinerMenu<?> menu, int colour, int width, int height, IntConsumer press) {
        this.menu = menu; this.colour = colour; this.width = width; this.height = height; this.press = press;
    }

    boolean open() { return open; }
    private int max() { return menu.reading(MAX_RADIUS); }
    private int radius() { return draft >= 0 ? Math.min(draft, max()) : menu.reading(RADIUS); }
    private static String size(int radius) { return (2 * radius + 1) + "×" + (2 * radius + 1); }
    private int chunks(int r) { return MinerRange.chunks(menu.reading(POS_X), r) * MinerRange.chunks(menu.reading(POS_Z), r); }
    private int plan() { return height - 4; }
    private int sliderX() { return x + 4; }
    private int sliderY() { return y + height - SLIDER_H - 4; }
    private int sliderW() { return width - plan() - 12; }

    /** Called once a frame, before anything is drawn. */
    void tick(int left, int top) {
        x = left; y = top;
        long now = Util.getMillis();
        if (sendAt >= 0 && now >= sendAt) send();
        if (draft >= 0 && !dragging && sendAt < 0 && (menu.reading(RADIUS) == draft || now > draftUntil)) draft = -1;
        if (max() <= 0) { draft = -1; dragging = false; sendAt = -1; }
        if (draft >= 0) MinerRangeFx.preview(new BlockPos(menu.reading(POS_X), menu.reading(TOP) + 1, menu.reading(POS_Z)), radius());
    }

    private void send() {
        sendAt = -1;
        if (draft < 0) return;
        draftUntil = Util.getMillis() + KEEP;
        press.accept(RANGE_BUTTON + draft);
    }

    /** The window is closed with a change on its way. */
    void close() { if (dragging || sendAt >= 0) send(); dragging = false; }

    /** The panel in place of the picture of the ground (when it is open), and the size in the corner. */
    void draw(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int r = radius();
        if (open) {
            g.fill(x, y, x + width, y + height, DARK);
            if (max() <= 0) {
                g.drawString(font, MinerReadout.fit(font, Component.translatable("gui.mio_icif.miner.state.no_scanner"), width - 8), x + 4, y + 18, WARN, false);
            } else {
                int n = chunks(r);
                g.drawString(font, MinerReadout.fit(font, Component.translatable(K + ".chunks", n), sliderW()), sliderX(), y + 16,
                    n > mio_icif_chunk_loader.MAX_CHUNKS ? WARN : DIM, false);
                slider(g, r, mouseX, mouseY);
                plan(g, r);
            }
        }
        boolean hover = overChip(mouseX, mouseY, font);
        int w = chipWidth(font);
        g.fill(x, y, x + w, y + CHIP_H, hover ? 0xFF3A4048 : 0xD01B1D21);
        g.fill(x, y + CHIP_H, x + w, y + CHIP_H + 1, colour);
        g.drawString(font, chip(), x + 2, y + 2, open || hover ? 0xFFFFFFFF : TEXT, false);
    }

    private String chip() { return (open ? "< " : "") + (max() <= 0 ? "—" : size(radius())) + (open ? "" : " >"); }
    private int chipWidth(Font font) { return font.width(chip()) + 4; }
    /** The label that opens the panel. */
    void spots(Pointer.Spots out, Font font) { out.from(x, y).add(0, 0, chipWidth(font), CHIP_H); }

    private boolean overChip(double mx, double my, Font font) { return mx >= x && mx < x + chipWidth(font) && my >= y && my < y + CHIP_H + 1; }
    private boolean overSlider(double mx, double my) {
        return open && max() > 0 && mx >= sliderX() - 2 && mx < sliderX() + sliderW() + 2 && my >= sliderY() - 1 && my < sliderY() + SLIDER_H + 1;
    }

    private int knob(int r) { return max() <= 1 ? sliderW() - KNOB : Math.round((sliderW() - KNOB) * (r - 1) / (float) (max() - 1)); }

    private void slider(GuiGraphics g, int r, int mouseX, int mouseY) {
        int sx = sliderX(), sy = sliderY(), w = sliderW(), at = sx + knob(r), mid = sy + SLIDER_H / 2;
        VanillaFrame.inset(g, sx, mid - 3, w, 6, VanillaFrame.SLOT);
        g.fill(sx + 1, mid - 2, at + 1, mid + 2, colour);
        boolean hot = dragging || overSlider(mouseX, mouseY);
        g.fill(at, sy, at + KNOB, sy + SLIDER_H, 0xFF000000);
        g.fill(at + 1, sy + 1, at + KNOB - 1, sy + SLIDER_H - 1, VanillaFrame.SHADOW);
        g.fill(at + 1, sy + 1, at + KNOB - 2, sy + SLIDER_H - 2, VanillaFrame.LIGHT);
        g.fill(at + 2, sy + 2, at + KNOB - 2, sy + SLIDER_H - 2, hot ? 0xFFD8D8E8 : 0xFFC6C6C6);
    }

    /** The range from above with the chunks as they lie here, north at the top. */
    private void plan(GuiGraphics g, int r) {
        int p = plan(), px = x + width - p - 2, py = y + 2, span = 2 * max() + 9, cx = menu.reading(POS_X), cz = menu.reading(POS_Z);
        float scale = p / (float) span;
        int west = cx - span / 2, north = cz - span / 2;
        g.enableScissor(px, py, px + p, py + p);
        g.fill(px, py, px + p, py + p, 0xFF24282E);
        for (int chunkX = (cx - r) >> 4; chunkX <= (cx + r) >> 4; chunkX++) for (int chunkZ = (cz - r) >> 4; chunkZ <= (cz + r) >> 4; chunkZ++)
            g.fill(px + Math.round(((chunkX << 4) - west) * scale), py + Math.round(((chunkZ << 4) - north) * scale),
                px + Math.round(((chunkX << 4) + 16 - west) * scale), py + Math.round(((chunkZ << 4) + 16 - north) * scale), 0xFF34404A);
        for (int at = (west >> 4) << 4; at <= west + span; at += 16) { int lx = px + Math.round((at - west) * scale); g.fill(lx, py, lx + 1, py + p, GRID); }
        for (int at = (north >> 4) << 4; at <= north + span; at += 16) { int ly = py + Math.round((at - north) * scale); g.fill(px, ly, px + p, ly + 1, GRID); }
        int x0 = px + Math.round((cx - r - west) * scale), x1 = px + Math.round((cx + r + 1 - west) * scale);
        int y0 = py + Math.round((cz - r - north) * scale), y1 = py + Math.round((cz + r + 1 - north) * scale);
        g.fill(x0, y0, x1, y1, 0x30000000 | colour & 0xFFFFFF);
        g.renderOutline(x0, y0, Math.max(2, x1 - x0), Math.max(2, y1 - y0), colour);
        int mx = px + Math.round((cx + 0.5F - west) * scale), my = py + Math.round((cz + 0.5F - north) * scale);
        g.fill(mx - 1, my - 1, mx + 1, my + 1, 0xFFFFFFFF);
        g.disableScissor();
    }

    private void dragTo(double mouseX) {
        int room = Math.max(1, sliderW() - KNOB);
        int old = radius();
        draft = Math.clamp(1 + Math.round((max() - 1) * (mouseX - sliderX() - KNOB / 2.0) / room), 1, max());
        if (radius() != old) UiSound.step();
    }

    boolean clicked(double mx, double my, Font font) {
        if (overChip(mx, my, font)) { if (open) close(); open = !open; UiSound.play(open ? mio_icif_sounds.UI_EXPAND : mio_icif_sounds.UI_COLLAPSE); return true; }
        if (!overSlider(mx, my)) return false;
        dragging = true;
        sendAt = -1;
        dragTo(mx);
        return true;
    }

    boolean dragged(double mx) {
        if (dragging && max() > 0) dragTo(mx);
        return dragging;
    }

    boolean released() {
        if (!dragging) return false;
        dragging = false;
        send();
        return true;
    }

    /** One block a notch, more with the keys of {@link Steps}. */
    boolean scrolled(double mx, double my, double amount) {
        if (!open || max() <= 0 || amount == 0 || mx < x || mx >= x + width || my < y || my >= y + height) return false;
        int step = Steps.factor(), old = radius();
        draft = Math.clamp(old + (amount > 0 ? step : -step), 1, max());
        if (draft != old) UiSound.step();
        sendAt = Util.getMillis() + SEND_DELAY;
        return true;
    }

    /** Draws a tooltip when the mouse is on the size or on the open panel; true when it did. */
    boolean tooltip(GuiGraphics g, Font font, int mouseX, int mouseY) {
        boolean chip = overChip(mouseX, mouseY, font);
        if (!chip && (!open || mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height)) return false;
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (chip) lines.addAll(font.split(Component.translatable(K + (open ? ".back" : ".open")), 200));
        else if (max() <= 0) lines.addAll(font.split(Component.translatable("gui.mio_icif.miner.state.no_scanner.hint"), 200));
        else {
            int r = radius(), n = chunks(r), loaders = (n + mio_icif_chunk_loader.MAX_CHUNKS - 1) / mio_icif_chunk_loader.MAX_CHUNKS;
            lines.add(Component.translatable(K, size(r), size(1), size(max())).getVisualOrderText());
            lines.addAll(font.split(Component.translatable(K + ".hint").withStyle(ChatFormatting.GRAY), 200));
            lines.addAll(font.split(Component.translatable(K + (loaders > 1 ? ".loaders" : ".loader"), n, loaders)
                .withStyle(loaders > 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY), 200));
        }
        g.renderTooltip(font, lines, mouseX, mouseY);
        return true;
    }
}
