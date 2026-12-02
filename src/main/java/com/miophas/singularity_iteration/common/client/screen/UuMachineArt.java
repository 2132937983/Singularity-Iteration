// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.264: the drawings of the Replicator, the Pattern Scanner and the Pattern Storage, in the colours of their blocks: the
 * Replicator's cyan lattice and purple UU-matter, the Scanner's copper clamp, the crystals of the storage. 1 cell = 1 GUI pixel.
 */
@OnlyIn(Dist.CLIENT)
public final class UuMachineArt {
    private UuMachineArt() {}

    public static final int GLASS = 0xFF1D2329, CYAN = 0xFF53EAEA, CYAN_DARK = 0xFF49D0D0, TEAL = 0xFF689191, TEAL_DARK = 0xFF557777,
        UU = 0xFFA52AA5, UU_LIGHT = 0xFFD86AD8, UU_DARK = 0xFF5E1466, COPPER = 0xFFE6AC6F, COPPER_LIGHT = 0xFFF4CD9C,
        COPPER_DARK = 0xFF8E5000, CRYSTAL = 0xFFC9B6EE, CRYSTAL_LIGHT = 0xFFEFE6FF, CRYSTAL_DARK = 0xFF7D66AD;

    /** Seconds for the animations, smooth between ticks. */
    public static double time(float partialTick) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : (level.getGameTime() + partialTick) / 20.0;
    }

    static double noise(int a, int b) {
        double v = Math.sin(a * 127.1 + b * 311.7) * 43758.5;
        return v - Math.floor(v);
    }

    /** A lamp of four by four: dark when off, a white glint when on. */
    public static void lamp(GuiGraphics g, int x, int y, int colour, boolean on) {
        g.fill(x, y, x + 4, y + 4, 0xFF22262A);
        g.fill(x + 1, y + 1, x + 3, y + 3, on ? colour : 0xFF4A4F54);
        if (on) g.fill(x + 1, y + 1, x + 2, y + 2, 0xFFFFFFFF);
    }

    /**
     * The Replicator's lattice: two cross-braced arms through (cx, cy), half {@code hw} wide and {@code hh} high. Teal at rest; cyan
     * with light running outwards while it copies.
     */
    public static void lattice(GuiGraphics g, int cx, int cy, int hw, int hh, boolean on, double time) {
        int a = on ? CYAN : TEAL, b = on ? CYAN_DARK : TEAL_DARK, run = (int) Math.floor(time * 6);
        for (int arm = 0; arm < 2; arm++) {
            int half = arm == 0 ? hw : hh;
            for (int i = -half; i <= half; i++) for (int j = -3; j <= 2; j++) {
                if (j != -3 && j != 2 && (i + j + 200) % 5 >= 2) continue;
                int colour = on && (Math.abs(i) + 60 - run % 60) % 12 < 3 ? 0xFFFFFFFF : ((i + j) & 1) != 0 ? a : b;
                int x = arm == 0 ? cx + i : cx + j, y = arm == 0 ? cy + j : cy + i;
                g.fill(x, y, x + 1, y + 1, colour);
            }
        }
    }

    /** An item at (x, y), {@code scale} times its size, at depth {@code z}. */
    public static void item(GuiGraphics g, ItemStack item, int x, int y, int scale, float z) {
        g.pose().pushPose();
        g.pose().translate(x, y, z);
        g.pose().scale(scale, scale, 1);
        g.renderFakeItem(item, 0, 0);
        g.pose().popPose();
    }

    /**
     * An item that grows from below as {@code progress} goes from 0 to 1, in whole GUI pixels: the rest is a dark shadow of it.
     * {@code live}: the printing line with its two heads and sparks.
     */
    public static void build(GuiGraphics g, ItemStack item, int x, int y, int scale, double progress, boolean live, int glass, double time) {
        int size = 16 * scale, rows = (int) Math.round(size * Math.max(0, Math.min(1, progress))), line = y + size - rows;
        item(g, item, x, y, scale, 0);
        g.pose().pushPose();
        g.pose().translate(0, 0, 220);
        g.fill(x, y, x + size, y + size, (glass & 0xFFFFFF) | 0xD0000000);
        g.pose().popPose();
        if (rows > 0) {
            g.enableScissor(x, line, x + size, y + size);
            item(g, item, x, y, scale, 240);
            g.disableScissor();
        }
        if (!live || progress >= 1) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x - 5, line - 1, x + size + 5, line, CYAN);
        g.fill(x - 3, line - 2, x + size + 3, line + 1, 0x66D86AD8);
        g.fill(x - 7, line - 2, x - 4, line + 2, 0xFFAAB2B6);
        g.fill(x + size + 4, line - 2, x + size + 7, line + 2, 0xFFAAB2B6);
        for (int i = 0; i < 9; i++) {
            double q = (time * 1.5 + noise(i, 0)) % 1;
            int sx = x + (int) (noise(i, 7) * size), sy = line - 1 - (int) ((1 - q) * 8);
            g.fill(sx, sy, sx + 1, sy + 1, i % 2 == 1 ? UU_LIGHT : CYAN);
        }
        g.pose().popPose();
    }

    /** A crystal of eight by eight; {@code chosen}: a white edge. */
    public static void crystal(GuiGraphics g, int x, int y, int colour, boolean chosen) {
        int[] widths = {2, 4, 6, 8, 8, 6, 4, 2};
        for (int j = 0; j < widths.length; j++) {
            int n = widths[j], left = x + 4 - n / 2;
            g.fill(left, y + j, left + n, y + j + 1, colour);
            g.fill(left, y + j, left + 1, y + j + 1, 0xAAFFFFFF);
            g.fill(left + n - 1, y + j, left + n, y + j + 1, 0x66000000);
            if (chosen) {
                g.fill(left - 1, y + j, left, y + j + 1, 0xFFFFFFFF);
                g.fill(left + n, y + j, left + n + 1, y + j + 1, 0xFFFFFFFF);
            }
        }
    }

    /** A dark pipe of four pixels from x0 to x1 round {@code y}; {@code colour} dashes run along it while {@code flow}. */
    public static void pipe(GuiGraphics g, int x0, int x1, int y, int inside, int dash, boolean flow, double time) {
        g.fill(x0, y - 2, x1, y + 3, 0xFF464C50);
        g.fill(x0, y - 2, x1, y - 1, 0xFFAAB2B6);
        g.fill(x0, y - 1, x1, y + 2, inside);
        if (!flow) return;
        int span = Math.max(1, x1 - x0 - 2);
        for (int i = 0; i < 3; i++) {
            int d = x0 + (int) ((time * 16 + i * 7) % span);
            g.fill(d, y - 1 + i % 3, d + 2, y + i % 3, dash);
        }
    }
}
