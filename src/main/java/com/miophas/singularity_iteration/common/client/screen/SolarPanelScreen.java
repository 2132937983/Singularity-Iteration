package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_solar_generator;
import com.miophas.singularity_iteration.common.client.suit.AsciiHud;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.energy.SolarPhysics;
import com.miophas.singularity_iteration.common.menu.generator.SolarPanelMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * 0.1.11.14: the screen of every solar panel, 248 x 204. A pyranometer record of today: the irradiance on the panel
 * through the day (amber, with the clear-sky envelope dashed and the 700 W/m² clipping level dotted) and the output
 * (blue, rated output at the top); a red line at the time now. 0.1.11.101: the dotted level is the panel's own full-output
 * level; a concentrator (route A) shows its direct-light share and cooling instead of the clouds, and its own tips.
 * 0.1.11.102: a photon resonance panel (route B) shows the night sky factor, "night sky" for its night output, and its own tips. Under it the time, irradiance and clear sky; clouds, cell
 * temperature and shade; output, today's energy and the state. Under the window the stored energy.
 *
 * <p>0.1.11.181: the vanilla 176 wide, merged (docs/gui_processing_machines.md, "合并布局"): the panel drawn on the left (its
 * cells catch the light by the irradiance) on its post, the charge slots under it (one, or four in a square), the record on
 * paper beside it (114 wide for the day; it was 172; its scale inside the paper).
 */
@SuppressWarnings("null")
public class SolarPanelScreen<T extends SolarPanelMenu> extends mio_icif_screen<T> {

    /** 0.1.11.267: the readouts under the sky, the two tabs, and the window under them (the map or the record). */
    private static final int READ_Y = 73, READ_H = 33, TAB_Y = 106, WIN_Y = 118, WIN_H = 42;
    private static final int CX = 13, CY = WIN_Y + 3, CW = 150, CH = 28;   // the record, in the window
    private static final int SKY_X = 9, SKY_Y = 17, SKY_W = 121, SKY_H = 54, MAP_W = 62, INFO_X = 71, INFO_W = 98;
    private static final int NAVY = 0xFF151A44, NAVY_LIGHT = 0xFF3A43A0, CELL = 0xFF1E3FD0, CELL_LIGHT = 0xFF5B7CFF;
    /** The tab shown: the array map, or today's record. Kept while the game runs. */
    private static boolean showRecord;
    private List<Component> cutLines = List.of();
    private static final int AMBER = 0xFFD49A12, AMBER_FILL = 0x40D49A12, ENVELOPE = 0xFFB8A76A, BLUE = 0xFF2A5D8A,
        RED = 0xFFC0392B, GRID = 0xFFD9DED9;
    private static final String K = "gui.siteration.solar.";

    public SolarPanelScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = SolarPanelMenu.GUI_WIDTH;
        this.imageHeight = SolarPanelMenu.GUI_HEIGHT;
    }

    private int v(int i) { return menu.value(i); }

    /** 0.1.11.101: the panel's full-output level (W/m²), its profile flags and its cooling share. */
    private int clipLevel() { int c = v(mio_icif_solar_generator.DATA_PROFILE); return c > 0 ? c : (int) SolarPhysics.CLIP; }
    private boolean concentrator() { return (v(mio_icif_solar_generator.DATA_PROFILE + 1) & 1) != 0; }
    private boolean heldCell() { return (v(mio_icif_solar_generator.DATA_PROFILE + 1) & 2) != 0; }
    /** 0.1.11.102: a photon resonance panel (route B). */
    private boolean resonance() { return (v(mio_icif_solar_generator.DATA_PROFILE + 1) & 4) != 0; }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (var slot : menu.slots) {
            if (slot.x < 0 || slot.x > imageWidth) continue;
            VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        }
        MachineArt.iron(g, x + SKY_X - 2, y + SKY_Y - 2, SKY_W + 4, SKY_H + 4);
        g.enableScissor(x + SKY_X, y + SKY_Y, x + SKY_X + SKY_W, y + SKY_Y + SKY_H);
        sky(g, x, y, time);
        panelArt(g, x, y, time);
        g.disableScissor();
        lamps(g, x, y, time);
        ReadoutPanel.begin();
        readings(g, x + 12, y + READ_Y);
        cutLines = ReadoutPanel.end(g, x + 7, y + READ_Y, W_READ, READ_H);
        tab(g, x + 8, y + TAB_Y, 40, Component.translatable(K + "tab.map"), !showRecord);
        tab(g, x + 50, y + TAB_Y, 56, Component.translatable(K + "tab.record"), showRecord);
        if (showRecord) {
            MachineArt.sunk(g, x + 7, y + WIN_Y, 162, WIN_H, WindRoseView.PAPER);
            chart(g, x + CX, y + CY);
        } else {
            map(g, x + 7, y + WIN_Y, time);
            info(g, x + INFO_X, y + WIN_Y);
        }
    }

    private static final int W_READ = 162;

    // ---- 0.1.11.267: the sky and the panel ------------------------------------------------------------------------------

    private enum Look { BASIC, ADVANCED, PHOTON, QUANTUM }

    private Look look() {
        if (resonance()) return Look.PHOTON;
        int tie = v(mio_icif_solar_generator.DATA_TIE);
        if (tie == com.miophas.singularity_iteration.common.block.generator.SolarFootprint.Tie.ALL.ordinal()) return Look.BASIC;
        if (tie == com.miophas.singularity_iteration.common.block.generator.SolarFootprint.Tie.NONE.ordinal()) return Look.QUANTUM;
        return Look.ADVANCED;
    }

    private boolean night() { return v(13) <= 0; }

    private boolean raining() { return minecraft != null && minecraft.level != null && (minecraft.level.isRaining() || minecraft.level.isThundering()); }

    private void sky(GuiGraphicsExtractor g, int x, int y, double time) {
        boolean night = night(), rain = raining();
        int[] top = night ? new int[]{11, 20, 48} : rain ? new int[]{93, 102, 112} : new int[]{104, 160, 226};
        int[] bottom = night ? new int[]{28, 42, 74} : rain ? new int[]{138, 147, 155} : new int[]{190, 222, 246};
        int sx = x + SKY_X, sy = y + SKY_Y;
        for (int j = 0; j < SKY_H; j++) {
            double q = j / (double) (SKY_H - 1);
            int r = (int) (top[0] + (bottom[0] - top[0]) * q), gg = (int) (top[1] + (bottom[1] - top[1]) * q), b = (int) (top[2] + (bottom[2] - top[2]) * q);
            g.fill(sx, sy + j, sx + SKY_W, sy + j + 1, 0xFF000000 | r << 16 | gg << 8 | b);
        }
        if (night) {
            int flick = (int) Math.floor(time * 2);
            for (int i = 0; i < 22; i++) {
                int px = sx + (int) (UuMachineArt.noise(i, 0) * SKY_W), py = sy + (int) (UuMachineArt.noise(i, 2) * 28);
                g.fill(px, py, px + 1, py + 1, UuMachineArt.noise(i, flick) > 0.85 ? 0xFFFFFFFF : 0xFF9FB0D8);
            }
            disc(g, sx + 96, sy + 9, 3, 0xFFE8ECF5);
            disc(g, sx + 97, sy + 8, 2, 0xFF1C2A4A);
        } else {
            double t = Math.max(0, Math.min(1, Math.floorMod(v(9), 24000) / 12000.0));
            int cx = sx + 12 + (int) (t * (SKY_W - 24)), cy = sy + 28 - (int) (Math.sin(Math.PI * t) * 20);
            for (int r = 10; r > 6; r--) disc(g, cx, cy, r, rain ? 0x12FFF3B0 : 0x22FFF3B0);
            disc(g, cx, cy, 5, rain ? 0x88FFE27A : 0xFFFFE27A);
            disc(g, cx - 1, cy - 1, 3, rain ? 0x88FFF6C8 : 0xFFFFF6C8);
            if (v(2) > 0 && !rain) for (int i = 0; i < 5; i++) {
                int tx = sx + 44 + i * 10 + (int) ((time * 5) % 10);
                line(g, cx, cy, tx, sy + SKY_H - 26, 0x4DFFF3B0);
            }
        }
        if (rain) {
            for (int i = 0; i < 5; i++) {
                int cx = sx + i * 26 + (int) ((time * 2) % 26);
                for (int k = 0; k < 5; k++) g.fill(cx + k * 3 - 6, sy + 3 + (k * 5) % 4, cx + k * 3 + 3, sy + 7 + (k * 5) % 4, 0xD87D858E);
            }
            for (int i = 0; i < 36; i++) {
                double q = (time * 1.6 + UuMachineArt.noise(i, 0)) % 1;
                int rx = sx + (int) (UuMachineArt.noise(i, 5) * SKY_W - q * 6), ry = sy + (int) (q * SKY_H);
                g.fill(rx, ry, rx + 1, ry + 3, 0xB0CFE0F0);
            }
        }
        g.fill(sx, sy + SKY_H - 6, sx + SKY_W, sy + SKY_H, night ? 0xFF1D2A22 : 0xFF5F8F4A);
        g.fill(sx, sy + SKY_H - 6, sx + SKY_W, sy + SKY_H - 5, night ? 0xFF2B3D30 : 0xFF7FB35F);
    }

    /** This kind of panel from the side, on the grass: basic flat, the hybrid line tilted, the photon line winged, the quantum panel with four wings. */
    private void panelArt(GuiGraphicsExtractor g, int x, int y, double time) {
        Look look = look();
        int gy = y + SKY_Y + SKY_H - 6, cx = x + SKY_X + 56;
        boolean lit = v(2) > 0;
        if (v(mio_icif_solar_generator.DATA_GRID) > 1) for (int k = 1; k <= (look == Look.BASIC ? 2 : 1); k++) for (int sd = -1; sd <= 1; sd += 2) {
            int nx = cx + sd * 30 * k - 9;
            g.fill(nx, gy - 11, nx + 18, gy, 0x738A9296);
            g.fill(nx - 2, gy - 14, nx + 20, gy - 11, 0x73151A44);
            g.fill(nx - 2, gy - 14, nx + 20, gy - 13, 0x733A43A0);
        }
        g.pose().pushMatrix();
        g.pose().translate(cx, gy);
        g.pose().scale(1.5F, 1.5F);
        g.pose().translate(-cx, -gy);
        switch (look) {
            case BASIC -> {
                MachineArt.steel(g, cx - 11, gy - 14, 22, 14);
                for (int i = 0; i < 3; i++) g.fill(cx - 8 + i * 6, gy - 10, cx - 5 + i * 6, gy - 4, 0xFF2A2F35);
                cells(g, cx - 13, gy - 17, 26, 0, lit, time);
            }
            case ADVANCED -> {
                MachineArt.steel(g, cx - 9, gy - 14, 18, 14);
                g.fill(cx - 9, gy - 11, cx - 7, gy - 3, 0xFF36C6D6);
                g.fill(cx + 7, gy - 11, cx + 9, gy - 3, 0xFF36C6D6);
                g.fill(cx - 1, gy - 24, cx + 1, gy - 14, 0xFFAAB2B6);
                line(g, cx, gy - 24, cx - 14, gy - 30, 0xFFAAB2B6);
                line(g, cx, gy - 24, cx + 14, gy - 30, 0xFFAAB2B6);
                cells(g, cx - 30, gy - 26, 18, -0.33, lit, time);
                cells(g, cx + 12, gy - 32, 18, 0.33, lit, time);
                cells(g, cx - 9, gy - 35, 18, 0, lit, time);
            }
            case PHOTON -> {
                MachineArt.steel(g, cx - 9, gy - 14, 18, 14);
                g.fill(cx - 9, gy - 11, cx - 7, gy - 3, 0xFFA23EE0);
                g.fill(cx + 7, gy - 11, cx + 9, gy - 3, 0xFFA23EE0);
                for (int sd = -1; sd <= 1; sd += 2) for (int i = 0; i < 14; i++) {
                    int px = cx + sd * (9 + i) + (sd < 0 ? -1 : 0), py = gy - 16 - (int) Math.round(Math.sqrt(i) * 4);
                    g.fill(px, py, px + 1, py + 3, i % 4 == 0 ? 0xFF7D3FB0 : lit ? 0xFF5A37C8 : NAVY);
                    g.fill(px, py, px + 1, py + 1, 0xFFEFE6FF);
                }
                cells(g, cx - 10, gy - 18, 20, 0, lit, time);
                if (night() && lit) disc(g, cx, gy - 22, 6, ((int) (0x55 + 0x30 * Math.sin(time * 3)) << 24) | 0xB89AFF);
            }
            case QUANTUM -> {
                MachineArt.steel(g, cx - 10, gy - 14, 20, 14);
                g.fill(cx - 10, gy - 11, cx - 8, gy - 3, 0xFFE0E0E0);
                cells(g, cx - 34, gy - 22, 24, 0, lit, time);
                cells(g, cx + 10, gy - 22, 24, 0, lit, time);
                g.fill(cx - 12, gy - 20, cx - 10, gy - 14, 0xFFAAB2B6);
                g.fill(cx + 10, gy - 20, cx + 12, gy - 14, 0xFFAAB2B6);
                cells(g, cx - 12, gy - 30, 24, 0, lit, time);
            }
        }
        g.pose().popMatrix();
        // the cable to the charge slots
        int ex = x + SKY_X + SKY_W;
        g.fill(cx + 15, gy - 6, ex, gy - 4, 0xFF222222);
        if (lit) for (int i = 0; i < 3; i++) {
            double q = (time * 0.8 + i / 3.0) % 1;
            int dx = cx + 15 + (int) (q * (ex - cx - 17));
            g.fill(dx, gy - 6, dx + 2, gy - 4, 0xFFF2C14E);
        }
    }

    /** A row of cells {@code w} long, tilted by {@code tilt} pixels a pixel; bright with a glint running while it makes power. */
    private static void cells(GuiGraphicsExtractor g, int x, int y, int w, double tilt, boolean lit, double time) {
        for (int i = 0; i < w; i++) {
            int yy = y + (int) Math.round(i * tilt);
            g.fill(x + i, yy, x + i + 1, yy + 3, i % 4 == 0 ? NAVY_LIGHT : lit ? CELL : NAVY);
            g.fill(x + i, yy, x + i + 1, yy + 1, lit ? CELL_LIGHT : 0xFF3A4380);
        }
        if (lit) {
            int i = (int) ((time * 0.6 % 1) * w), yy = y + (int) Math.round(i * tilt);
            g.fill(x + i, yy, x + i + 2, yy + 3, 0xE6FFFFFF);
        }
    }

    /** Day, making power, full (blinking). */
    private void lamps(GuiGraphicsExtractor g, int x, int y, double time) {
        int lx = x + 139, ly = y + 58;
        UuMachineArt.lamp(g, lx, ly, 0xFFFFCF40, !night());
        UuMachineArt.lamp(g, lx + 7, ly, 0xFF50D080, v(2) > 0);
        UuMachineArt.lamp(g, lx + 14, ly, 0xFFF2C14E, full() && ((int) (time * 3)) % 2 == 0);
    }

    private boolean full() {
        return v(mio_icif_solar_generator.DATA_GRID) > 1
            ? wide(mio_icif_solar_generator.DATA_GRID + 1) >= wide(mio_icif_solar_generator.DATA_GRID + 3) && wide(mio_icif_solar_generator.DATA_GRID + 3) > 0
            : v(10) >= v(11) && v(11) > 0;
    }

    private void tab(GuiGraphicsExtractor g, int tx, int ty, int w, Component text, boolean on) {
        if (on) MachineArt.raised(g, tx, ty, w, 11, 0xFF9AA3AD, 0xFF6E767E, 0xFFD8DDE2);
        else MachineArt.raised(g, tx, ty, w, 11, 0xFFB8B8B8, 0xFFFFFFFF, 0xFF555555);
        int tw = Math.min(font.width(text), w - 4);
        drawFitted(g, font, text, tx + (w - tw) / 2, ty + 2, w - 4, on ? 0xFFFFFF : 0x404040, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        int rx = (int) Math.floor(mouseX) - leftPos, ry = (int) Math.floor(mouseY) - topPos;
        if (button == 0 && ry >= TAB_Y && ry < TAB_Y + 11 && (rx >= 8 && rx < 48 || rx >= 50 && rx < 106)) {
            boolean record = rx >= 50;
            if (record != showRecord && minecraft != null) {
                showRecord = record;
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            return true;
        }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    /** The grid from above, north up: brighter for more output, black for none; this panel framed in white. */
    private void map(GuiGraphicsExtractor g, int x, int y, double time) {
        VanillaFrame.inset(g, x, y, MAP_W, WIN_H, 0xFF0E1330);
        int mw = mio_icif_solar_generator.MAP_W, mh = mio_icif_solar_generator.MAP_H;
        int minX = mw, minZ = mh, maxX = -1, maxZ = -1;
        for (int j = 0; j < mh; j++) for (int i = 0; i < mw; i++) {
            if (menu.cell(i, j) == 0) continue;
            minX = Math.min(minX, i); maxX = Math.max(maxX, i); minZ = Math.min(minZ, j); maxZ = Math.max(maxZ, j);
        }
        if (maxX < 0) return;
        int cw = maxX - minX + 1, ch = maxZ - minZ + 1, cell = Math.max(3, Math.min(11, Math.min((MAP_W - 6) / cw, (WIN_H - 6) / ch)));
        int ox = x + 1 + (MAP_W - 2 - cw * cell) / 2, oy = y + 1 + (WIN_H - 2 - ch * cell) / 2;
        int self = menu.selfCell(), selfX = self % mw, selfZ = self / mw, glint = (int) Math.floor(time * 2);
        for (int j = minZ; j <= maxZ; j++) for (int i = minX; i <= maxX; i++) {
            if (menu.cell(i, j) == 0 || cell <= 4) continue;
            int cx = ox + (i - minX) * cell, cy = oy + (j - minZ) * cell;
            if (menu.cell(i + 1, j) != 0) g.fill(cx + cell - 2, cy + cell / 2 - 1, cx + cell + 2, cy + cell / 2 + 1, NAVY_LIGHT);
            if (menu.cell(i, j + 1) != 0) g.fill(cx + cell / 2 - 1, cy + cell - 2, cx + cell / 2 + 1, cy + cell + 2, NAVY_LIGHT);
        }
        int[][] colours = {{0, 0}, {0xFF15171C, 0xFF22252C}, {0xFF1A1F4A, 0xFF2A2F5A}, {0xFF24308A, 0xFF3D4AB8}, {0xFF2F3FB8, 0xFF5B6EE0}};
        for (int j = minZ; j <= maxZ; j++) for (int i = minX; i <= maxX; i++) {
            int kind = Math.min(4, menu.cell(i, j));
            if (kind == 0) continue;
            int cx = ox + (i - minX) * cell + 1, cy = oy + (j - minZ) * cell + 1, w = cell - 2;
            g.fill(cx, cy, cx + w, cy + w, colours[kind][0]);
            for (int q = 2; q < w; q += 3) {
                g.fill(cx + q, cy, cx + q + 1, cy + w, colours[kind][1]);
                g.fill(cx, cy + q, cx + w, cy + q + 1, colours[kind][1]);
            }
            if (w >= 4 && kind == mio_icif_solar_generator.CELL_FULL) g.fill(cx + 1, cy + 1, cx + 3, cy + 3, (glint + i * 7 + j * 3) % 6 == 0 ? 0xFFFFFFFF : 0xFFFFE27A);
            else if (w >= 4 && kind == mio_icif_solar_generator.CELL_HIGH) g.fill(cx + 1, cy + 1, cx + 3, cy + 3, 0xFFC9A64A);
            if (i == selfX && j == selfZ) {
                g.fill(cx - 1, cy - 1, cx + w + 1, cy, 0xFFFFFFFF);
                g.fill(cx - 1, cy + w, cx + w + 1, cy + w + 1, 0xFFFFFFFF);
                g.fill(cx - 1, cy, cx, cy + w, 0xFFFFFFFF);
                g.fill(cx + w, cy, cx + w + 1, cy + w, 0xFFFFFFFF);
            }
        }
    }

    /** How many panels, how they tie, what they make together, and what they store. */
    private void info(GuiGraphicsExtractor g, int x, int y) {
        VanillaFrame.inset(g, x, y, INFO_W, WIN_H, 0xFFB9B9B9);
        int left = x + 4, right = x + INFO_W - 4, w = INFO_W - 8, n = v(mio_icif_solar_generator.DATA_GRID);
        int tie = v(mio_icif_solar_generator.DATA_TIE);
        boolean none = tie == com.miophas.singularity_iteration.common.block.generator.SolarFootprint.Tie.NONE.ordinal();
        if (n > 1) {
            Component t = Component.translatable(K + "tie." + tie);
            int tw = Math.min(font.width(t), w / 2);
            drawFitted(g, font, Component.translatable(K + "grid", n), left, y + 4, w - tw - 4, 0x2A2E33, false);
            drawFitted(g, font, t, right - tw, y + 4, tw, 0x50575D, false);
            drawFitted(g, font, Component.translatable(K + "grid_out", f1(v(mio_icif_solar_generator.DATA_GRID_OUT) / 100.0)), left, y + 14, w, 0x1F5A3D, false);
        } else {
            drawFitted(g, font, Component.translatable(K + (none ? "alone.none" : "alone")), left, y + 4, w, 0x2A2E33, false);
            drawFitted(g, font, Component.translatable(K + (none ? "alone.none.hint" : "alone.hint")), left, y + 14, w, 0x50575D, false);
        }
        long e = n > 1 ? wide(mio_icif_solar_generator.DATA_GRID + 1) : Integer.toUnsignedLong(v(10));
        long cap = Math.max(1, n > 1 ? wide(mio_icif_solar_generator.DATA_GRID + 3) : Integer.toUnsignedLong(v(11)));
        Component label = Component.translatable(K + "store");
        int lw = Math.min(font.width(label), 30);
        drawFitted(g, font, label, left, y + 24, lw, 0x50575D, false);
        int bx = left + lw + 3, bw = w - lw - 3;
        VanillaFrame.inset(g, bx, y + 25, bw, 6, 0xFF1B2230);
        int f = (int) Math.round((bw - 2) * Math.min(1.0, e / (double) cap));
        if (f > 0) {
            g.fill(bx + 1, y + 26, bx + 1 + f, y + 30, 0xFFF2C14E);
            g.fill(bx + 1, y + 26, bx + 1 + f, y + 27, 0xFFFFE8A8);
        }
        Component amount = Component.literal(compact(e) + " / " + compact(cap) + " EU");
        int aw = Math.min(font.width(amount), w);
        drawFitted(g, font, amount, right - aw, y + 33, aw, 0x50575D, false);
    }

    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int colour) {
        for (int j = -r; j <= r; j++) {
            int w = (int) Math.round(Math.sqrt(r * r - j * j));
            if (w > 0) g.fill(cx - w, cy + j, cx + w + 1, cy + j + 1, colour);
        }
    }

    private static void line(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int colour) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + (steps == 0 ? 0 : (x1 - x0) * i / steps), py = y0 + (steps == 0 ? 0 : (y1 - y0) * i / steps);
            g.fill(px, py, px + 1, py + 1, colour);
        }
    }

    // ---- the record ---------------------------------------------------------------------------------------------------

    private static float X(float px, double dayTime) { return px + (float) (dayTime / 24000.0 * CW); }
    private static float Yg(float py, double wm2) { return py + CH - (float) (Math.min(1000, Math.max(0, wm2)) / 1000.0 * CH); }
    private static float Yo(float py, double share) { return py + CH - (float) (Math.min(1, Math.max(0, share)) * CH); }

    private void chart(GuiGraphicsExtractor g, float px, float py) {
        float u = WindRoseView.u();
        for (int k = 0; k <= 4; k++) FcsDraw.line(g, px, py + CH * k / 4F, px + CW, py + CH * k / 4F, 0.3F, GRID);
        for (int k = 0; k <= 8; k++) FcsDraw.line(g, px + CW * k / 8F, py, px + CW * k / 8F, py + CH, 0.3F, GRID);
        FcsDraw.line(g, px, py + CH, px + CW, py + CH, 0.5F, 0xFF5B6867);
        // clipping level and clear-sky envelope
        float clip = Yg(py, clipLevel());
        for (float cx = px; cx < px + CW; cx += 3) FcsDraw.line(g, cx, clip, cx + 1, clip, 0.4F, 0xFF9AA3A1);
        float[] prev = null;
        for (int t = 0; t <= 12000; t += 250) {
            float[] q = {X(px, t), Yg(py, SolarPhysics.clearSky(SolarPhysics.elevation(t)))};
            if (prev != null && (t / 250) % 2 == 0) FcsDraw.line(g, prev[0], prev[1], q[0], q[1], 0.5F, ENVELOPE);
            prev = q;
        }
        // today's record
        int n = mio_icif_solar_generator.SAMPLES;
        int[] gb = new int[n], ob = new int[n];
        for (int i = 0; i < n / 2; i++) {
            int w = v(16 + i);
            gb[2 * i] = w & 0xFF; ob[2 * i] = (w >>> 8) & 0xFF; gb[2 * i + 1] = (w >>> 16) & 0xFF; ob[2 * i + 1] = (w >>> 24) & 0xFF;
        }
        int now = v(9);
        float[] pg = null, po = null;
        for (int i = 0; i <= n; i++) {
            boolean live = i == n || i == now / mio_icif_solar_generator.SAMPLE;
            double wm2, share;
            double t;
            if (i < n && !live) {
                if (gb[i] == 0) { pg = po = null; continue; }
                wm2 = (gb[i] - 1) / 254.0 * 1016; share = (ob[i] - 1) / 254.0; t = (i + 0.5) * mio_icif_solar_generator.SAMPLE;
            } else {
                if (i == n) break;
                wm2 = v(0); share = v(3) > 0 ? v(2) / (double) v(3) : 0; t = now;
            }
            float qx = X(px, t), qg = Yg(py, wm2), qo = Yo(py, share);
            if (pg != null) {
                FcsDraw.quad(g, pg[0], pg[1], pg[0], py + CH, qx, py + CH, qx, qg, AMBER_FILL);
                FcsDraw.line(g, pg[0], pg[1], qx, qg, 0.8F, AMBER);
                FcsDraw.line(g, po[0], po[1], qx, qo, 0.7F, BLUE);
            }
            pg = new float[]{qx, qg};
            po = new float[]{qx, qo};
            if (live) break;
        }
        float nx = X(px, now);
        FcsDraw.line(g, nx, py, nx, py + CH, 0.6F, RED);
        // axes
        String[] hours = {"06", "12", "18", "24", "06"};
        for (int k = 0; k < 5; k++) {
            Component c = Component.literal(hours[k]);
            PumpCrossSection.text(g, c, px + CW * k / 4F - PumpCrossSection.width(c, u) / 2, py + CH + 1, WindRoseView.DIM, u);
        }
        for (int k : new int[]{500, 1000}) {   // 0.1.11.145: no "0" (it ran into the "06" under it)
            Component c = Component.literal(String.valueOf(k));
            PumpCrossSection.text(g, c, px + 2, Yg(py, k) + 1, WindRoseView.DIM, u);   // 0.1.11.183: inside the paper
        }
        Component full = Component.translatable(K + "rated");
        PumpCrossSection.text(g, full, px + CW - PumpCrossSection.width(full, u) - 1, py + 1, BLUE & 0xFFFFFF, u);
    }

    private static String clock(int dayTime) {
        int h = (int) ((dayTime / 1000 + 6) % 24), m = (int) ((dayTime % 1000) * 60 / 1000);
        return String.format(Locale.ROOT, "%02d:%02d", h, m);
    }

    private void readings(GuiGraphicsExtractor g, float tx, float ty) {
        float u = WindRoseView.u(), lh = 9 * u + 1, w = 154;
        WindRoseView.line(g, Component.translatable(K + "sun_line", clock(v(9)), v(0), v(1)), tx, ty, WindRoseView.INK, w);
        String shade = switch (v(8)) {
            case mio_icif_solar_generator.OPEN -> "shade.open";
            case mio_icif_solar_generator.DIFFUSE -> concentrator() ? "shade.diffuse_none" : "shade.diffuse";
            case mio_icif_solar_generator.NO_SKY -> "shade.no_sky";
            default -> "shade.dark";
        };
        net.minecraft.network.chat.MutableComponent env = concentrator()
            ? Component.translatable(K + "env_line_direct", f2(v(7) / 1000.0), f1(v(5) / 10.0), f3(v(6) / 1000.0))
                .append(" · ").append(heldCell() ? Component.translatable(K + "cooling_held")
                    : Component.translatable(K + "cooling", Math.round(v(mio_icif_solar_generator.DATA_PROFILE + 2) / 10.0)))
            : Component.translatable(K + "env_line", f2(v(7) / 1000.0), f1(v(5) / 10.0), f3(v(6) / 1000.0));
        if (resonance()) env.append(" · ").append(Component.translatable(K + "night_sky", f2(v(mio_icif_solar_generator.DATA_PROFILE + 3) / 1000.0)));
        WindRoseView.line(g, env.append(" · ").append(Component.translatable(K + shade)), tx, ty + lh, WindRoseView.DIM, w);
        double out = v(2) / 100.0, rated = v(3) / 100.0;
        // 0.1.11.155: a panel in a grid is full when the grid is
        boolean full = v(mio_icif_solar_generator.DATA_GRID) > 1
            ? wide(mio_icif_solar_generator.DATA_GRID + 1) >= wide(mio_icif_solar_generator.DATA_GRID + 3) && wide(mio_icif_solar_generator.DATA_GRID + 3) > 0
            : v(10) >= v(11) && v(11) > 0;
        String state; int colour;
        if (v(15) != 0) { state = resonance() ? "state.sky" : "state.core"; colour = 0x2A5D8A; }
        else if (out <= 0 && v(13) <= 0) { state = "state.night"; colour = WindRoseView.DIM; }
        else if (out <= 0) { state = "state.none"; colour = WindRoseView.DIM; }
        else if (full) { state = "state.full"; colour = WindRoseView.DIM; }
        else if (out >= rated - 0.01) { state = "state.clipped"; colour = 0x2F6E4F; }
        else { state = "state.run"; colour = 0x2F6E4F; }
        // 0.1.11.145: the output leads, the state beside it
        ReadoutPanel.headline(Component.literal(f1(out) + " EU/t"), Component.translatable(K + state), colour);
        WindRoseView.line(g, Component.translatable(K + "out_line", f1(out), f1(rated), String.format(Locale.ROOT, "%,d", Integer.toUnsignedLong(v(12)))),
            tx, ty + 2 * lh, WindRoseView.DIM, w);
    }

    private static String f1(double v) { return String.format(Locale.ROOT, "%.1f", v); }
    private static String f2(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static String f3(double v) { return String.format(Locale.ROOT, "%.3f", v); }

    /** A long sent as its high and low int. */
    private long wide(int i) { return ((long) v(i) << 32) | Integer.toUnsignedLong(v(i + 1)); }

    /** EU in full below ten million, else in k, M or G with three figures. */
    private static String compact(long v) {
        if (v < 10_000_000L) return String.format(Locale.ROOT, "%,d", v);
        String[] units = {"k", "M", "G", "T", "P"};
        double d = v;
        int u = -1;
        while (d >= 1000 && u < units.length - 1) { d /= 1000; u++; }
        return String.format(Locale.ROOT, d >= 100 ? "%.0f%s" : d >= 10 ? "%.1f%s" : "%.2f%s", d, units[u]);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot != null) return;   // 0.1.11.181: a slot shows its own tooltip only
        if (!cutLines.isEmpty() && rx >= 8 && rx < 168 && ry >= READ_Y && ry < READ_Y + READ_H) {
            g.setComponentTooltipForNextFrame(this.font, cutLines, mouseX, mouseY);
        } else if (rx >= 138 && rx < 158 && ry >= 57 && ry < 63) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable(K + "lamp.day"), Component.translatable(K + "lamp.run"),
                Component.translatable(K + "lamp.full")), mouseX, mouseY);
        } else if (!showRecord && rx >= 7 && rx < 7 + MAP_W && ry >= WIN_Y && ry < WIN_Y + WIN_H) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable(K + "map.hint"), 220), mouseX, mouseY);
        }
    }

    /** 0.1.11.144: the calm chrome (title on the left, no lamp or upgrade hint). */
    @Override
    protected boolean calmChrome() { return true; }
}
