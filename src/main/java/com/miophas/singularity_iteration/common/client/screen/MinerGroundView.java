// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import static com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.*;

import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.MinerState;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerMenu;
import com.miophas.singularity_iteration.common.machine.mining.MinerMenu;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.block.Block;
import java.util.Arrays;
import java.util.Comparator;

/**
 * 0.1.11.253 (miner overhaul K3): the ground under a miner in the window of its screen, whole GUI pixels only. Advanced
 * miner: a cut through the ground with the ores the scan found. Miner: its shaft, and the layer it mines from above.
 */
public final class MinerGroundView {
    static final int W = 140;
    private static final int STONE = 0xFF3B4046, STONE_SPECK = 0xFF454B52, DEEP = 0xFF2A2D33, DEEP_SPECK = 0xFF33373E, UNKNOWN = 0xFF1B1D21;
    private static final int CYAN = 0xFF4FD4FF, STEEL = 0xFFC3CACF, STEEL_DARK = 0xFF7F878D, AMBER = 0xFFFFB14A, TEXT = 0xFFE4E8EA;
    private static final int CELL_W = W / AdvancedMinerBlockEntity.MAP_W, CELL_H = 2;
    static final int SECTION_H = AdvancedMinerBlockEntity.MAP_H * CELL_H, LAYER_H = 52;

    private MinerGroundView() {}

    private static final Reference2IntOpenHashMap<Block> COLOURS = ClientState.perReload(new Reference2IntOpenHashMap<>());

    /** Forgets the colours (another resource pack may have other textures). */
    static void reset() { COLOURS.clear(); }

    /** The colour of the specks of an ore: the fifth of its texture that differs most from the average. */
    public static int colour(Block block) {
        if (COLOURS.containsKey(block)) return COLOURS.getInt(block);
        int colour = 0xFFB0B6BA;
        try {
            var sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(block.defaultBlockState());
            int w = sprite.contents().width(), h = sprite.contents().height();
            int[] pixels = new int[w * h];
            long r = 0, gr = 0, b = 0;
            int n = 0;
            for (int py = 0; py < h; py++) for (int px = 0; px < w; px++) {
                int c = sprite.getPixelRGBA(0, px, py);   // ABGR
                if (c >>> 24 < 128) continue;
                pixels[n++] = c;
                r += c & 255; gr += c >> 8 & 255; b += c >> 16 & 255;
            }
            if (n > 0) {
                int mr = (int) (r / n), mg = (int) (gr / n), mb = (int) (b / n);
                int[] far = Arrays.stream(pixels, 0, n).boxed()
                    .sorted(Comparator.comparingInt(c -> -(sq((c & 255) - mr) + sq((c >> 8 & 255) - mg) + sq((c >> 16 & 255) - mb))))
                    .limit(Math.max(1, n / 5)).mapToInt(Integer::intValue).toArray();
                r = gr = b = 0;
                for (int c : far) { r += c & 255; gr += c >> 8 & 255; b += c >> 16 & 255; }
                r /= far.length; gr /= far.length; b /= far.length;
                // dark ores (coal) must show on the dark ground
                long light = Math.max(r, Math.max(gr, b));
                if (light < 110) { long add = 110 - light; r += add; gr += add; b += add; }
                colour = 0xFF000000 | (int) (r << 16 | gr << 8 | b);
            }
        } catch (RuntimeException e) {
            // a model without a readable texture keeps the grey
        }
        COLOURS.put(block, colour);
        return colour;
    }

    private static int sq(int v) { return v * v; }

    /** Stone, below y = 0 deepslate, with a few specks; {@code top} is the highest layer. */
    private static void ground(GuiGraphics g, int x, int y, int w, int h, int top, int layers) {
        int deep = layers <= 0 ? h : Math.clamp((long) (top + 1) * h / layers, 0, h);
        g.fill(x, y, x + w, y + deep, STONE);
        g.fill(x, y + deep, x + w, y + h, DEEP);
        for (int j = 1; j < h; j += 3) for (int i = (j * 7) % 11; i < w - 1; i += 11 + (i * 5 + j) % 7)
            g.fill(x + i, y + j, x + i + 2, y + j + 1, j < deep ? STONE_SPECK : DEEP_SPECK);
    }

    private static void label(GuiGraphics g, Font font, int x, int y, int h, int right, int layerY) {
        String text = "Y " + layerY;
        int tx = right - font.width(text) - 2, ty = y + h - 9;
        g.fill(tx - 2, ty - 2, right, y + h, 0xC01B1D21);
        g.drawString(font, text, tx, ty, TEXT, false);
    }

    /** The cut through the ground of an advanced miner (W x SECTION_H). */
    static void section(GuiGraphics g, Font font, int x, int y, AdvancedMinerMenu menu) {
        int cols = AdvancedMinerBlockEntity.MAP_W, rows = AdvancedMinerBlockEntity.MAP_H, h = SECTION_H;
        int top = menu.reading(TOP), layers = Math.max(1, menu.reading(LAYERS)), depth = menu.reading(DEPTH);
        MinerState state = menu.state();
        boolean scanning = state == MinerState.SCANNING, known = menu.reading(REMAINING) >= 0;
        boolean done = state == MinerState.DONE || state == MinerState.DONE_UNLOADED;
        ground(g, x, y, W, h, top, layers);
        int line = scanning ? Math.min(h - 1, h * menu.reading(PERCENT) / 100) : Math.min(h - 1, (int) ((long) depth * h / layers));
        for (int row = 0; row < rows; row++) for (int col = 0; col < cols; col++) {
            int kind = menu.mapCell(col, row);
            if (kind <= 0 || kind > AdvancedMinerBlockEntity.MAX_ORES) continue;
            Block ore = menu.ore(kind - 1);
            if (ore == null) continue;
            boolean mined = !scanning && !menu.oreLeft(kind - 1) && (done || (row + 1) * CELL_H <= line);
            int rgb = colour(ore) & 0xFFFFFF;
            if (mined) g.fill(x + col * CELL_W, y + row * CELL_H, x + col * CELL_W + CELL_W - 1, y + (row + 1) * CELL_H, 0xFF16181B);
            else g.fill(x + col * CELL_W, y + row * CELL_H, x + col * CELL_W + CELL_W - 1, y + (row + 1) * CELL_H, (menu.oreLeft(kind - 1) ? 0x50000000 : 0xFF000000) | rgb);
        }
        if (!known) g.fill(x, y, x + W, y + h, 0xC0000000 | UNKNOWN & 0xFFFFFF);
        else if (scanning) {
            g.fill(x, y + line, x + W, y + h, UNKNOWN);
            for (int k = 1; k <= 4; k++) if (line - k >= 0) g.fill(x, y + line - k, x + W, y + line - k + 1, (0x60 - 0x14 * k) << 24 | CYAN & 0xFFFFFF);
            g.fill(x, y + line, x + W, y + line + 1, CYAN);
        } else if (!done) {
            g.fill(x + W / 2, y, x + W / 2 + 1, y + line, 0x904FD4FF);
            // a bracket at the layer, open in the middle
            g.fill(x, y + line, x + 12, y + line + 1, CYAN);
            g.fill(x + W - 12, y + line, x + W, y + line + 1, CYAN);
            g.fill(x + W / 2 - 4, y + line, x + W / 2 + 5, y + line + 1, CYAN);
        }
        g.fill(x + W / 2 - 4, y, x + W / 2 + 5, y + 2, STEEL);
        g.fill(x + W / 2 - 4, y + 2, x + W / 2 + 5, y + 3, STEEL_DARK);
        if (known) label(g, font, x, y, h, x + W, scanning ? top - Math.min(layers - 1, layers * menu.reading(PERCENT) / 100) : top - Math.min(layers - 1, depth));
    }

    /** The shaft of a miner on the left, the layer it mines from above on the right (W x LAYER_H). */
    static void shaft(GuiGraphics g, Font font, int x, int y, MinerMenu menu) {
        int h = LAYER_H, side = 2 * menu.reading(RADIUS) + 1, cell = menu.reading(RADIUS) <= 0 ? 4 : h / side, size = cell * side;
        int left = W - h - 2;
        int top = menu.reading(TOP), layers = Math.max(1, menu.reading(LAYERS)), depth = menu.reading(DEPTH);
        MinerState state = menu.state();
        boolean working = state == MinerState.WORKING || state == MinerState.SLOWED, dug = menu.reading(REMAINING) >= 0;
        // the shaft
        ground(g, x, y, left, h, top, layers);
        int mid = x + left / 2, tip = Math.clamp((long) (depth + 1) * (h - 8) / layers, 3, h - 8);
        if (dug) {
            g.fill(mid - 2, y, mid + 3, y + tip + 4, 0xFF16181B);
            g.fill(mid - 1, y, mid + 2, y + tip, STEEL);
            g.fill(mid + 1, y, mid + 2, y + tip, STEEL_DARK);
            // the couplings move with the turning pipe
            int turn = working ? (int) (System.currentTimeMillis() / 120 % 4) : 0;
            for (int j = 4 + turn; j < tip - 1; j += 8) g.fill(mid - 1, y + j, mid + 2, y + j + 1, STEEL_DARK);
            boolean hot = working && System.currentTimeMillis() / 150 % 2 == 0;
            g.fill(mid - 2, y + tip, mid + 3, y + tip + 2, hot ? AMBER : 0xFFE08A2E);
            g.fill(mid - 1, y + tip + 2, mid + 2, y + tip + 3, hot ? 0xFFFFD58A : AMBER);
        }
        g.fill(mid - 4, y, mid + 5, y + 2, STEEL);
        g.fill(mid - 4, y + 2, mid + 5, y + 3, STEEL_DARK);
        if (dug) label(g, font, x, y, h, x + left, top - Math.min(layers - 1, depth));
        // the layer
        int lx = x + left + 2;
        g.fill(x + left, y, lx, y + h, VanillaFrame.SLOT_DARK);
        g.fill(lx, y, lx + h, y + h, UNKNOWN);
        if (!dug || menu.reading(RADIUS) <= 0) return;
        int ox = lx + (h - size) / 2, oy = y + (h - size) / 2, r = menu.reading(RADIUS);
        boolean deep = top - depth < 0;
        g.fill(ox, oy, ox + size, oy + size, deep ? DEEP : STONE);
        for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
            int cx = ox + (dx + r) * cell, cy = oy + (dz + r) * cell;
            Block ore = menu.layerOre(dx, dz);
            if (ore != null) g.fill(cx, cy, cx + (cell < 4 ? cell : cell - 1), cy + (cell < 4 ? cell : cell - 1), colour(ore));
            else if (((dx * 31 + dz * 17 + depth * 7) & 7) == 0) g.fill(cx, cy, cx + 2, cy + 1, deep ? DEEP_SPECK : STONE_SPECK);
        }
        int px = ox + r * cell, py = oy + r * cell;
        g.fill(px, py, px + (cell < 4 ? cell : cell - 1), py + (cell < 4 ? cell : cell - 1), cell > 4 ? STEEL : AMBER);
        if (cell > 4) g.fill(px + 2, py + 2, px + cell - 3, py + cell - 3, AMBER);
    }
}
