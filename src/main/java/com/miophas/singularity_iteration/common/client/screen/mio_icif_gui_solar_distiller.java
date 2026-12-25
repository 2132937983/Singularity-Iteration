package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_solar_distiller;
import com.miophas.singularity_iteration.common.menu.producer.SolarDistillerMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The Solar Distiller's screen. 0.1.11.266: the machine chamber with the array map, 176 x 240. Above, the still under its sky:
 * day, night or rain, sunlight on the glass roof, vapour rising from the basin and running down the glass into the distilled
 * water tank. Below, the group seen from above (which work, which are covered, this one framed in white), with its size, its
 * output and its two shared tanks.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_solar_distiller extends mio_icif_screen<SolarDistillerMenu> {
    private static final String K = "gui.mio_icif.solar_distiller.";
    private static final int SKY_X = 29, SKY_Y = 17, SKY_W = 117, SKY_H = 62;
    private static final int BASIN_X = 31, BASIN_Y = 58, BASIN_W = 94, BASIN_H = 20, TANK_X = 127, TANK_Y = 55, TANK_W = 18, TANK_H = 24;
    private static final int STRIP_Y = 84, MAP_X = 7, MAP_Y = 100, MAP_BOX_W = 66, MAP_BOX_H = 56, INFO_X = 75, INFO_W = 94;
    private static final int STEEL_DARK = 0xFF464C50, NAVY = 0xFF151A44, NAVY_LIGHT = 0xFF3A43A0, WATER = 0xFF3A6FE0, WATER_LIGHT = 0xFF8FB5FF;
    /** Distilled water a working distiller makes in a minute. */
    private static final int PER_MINUTE = mio_icif_solar_distiller.FLUID_PER_CYCLE * 1200 / mio_icif_solar_distiller.PRODUCTION_INTERVAL;

    public mio_icif_gui_solar_distiller(SolarDistillerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = SolarDistillerMenu.GUI_WIDTH;
        this.imageHeight = SolarDistillerMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    private enum Sky { DAY, NIGHT, RAIN }

    private Sky sky() {
        var level = minecraft == null ? null : minecraft.level;
        if (level == null) return Sky.DAY;
        if (level.isRaining() || level.isThundering()) return Sky.RAIN;
        long t = level.getDayTime() % 24000;
        return t < mio_icif_solar_distiller.GENERATION_START_TIME || t > mio_icif_solar_distiller.GENERATION_END_TIME ? Sky.NIGHT : Sky.DAY;
    }

    /** How far the sun is across the working day, 0 to 1. */
    private double sun() {
        var level = minecraft == null ? null : minecraft.level;
        if (level == null) return 0.5;
        long t = level.getDayTime() % 24000;
        return Math.max(0, Math.min(1, (t - mio_icif_solar_distiller.GENERATION_START_TIME)
            / (double) (mio_icif_solar_distiller.GENERATION_END_TIME - mio_icif_solar_distiller.GENERATION_START_TIME)));
    }

    private static double roofY(int x) { return 27 + (x - 31) * 20 / 97.0; }

    private double waterShare() { return menu.groupWater.get() / (double) Math.max(1, menu.groupWaterRoom.get()); }

    private double distilledShare() { return menu.groupDistilled.get() / (double) Math.max(1, menu.groupDistilledRoom.get()); }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        MachineArt.iron(g, x + SKY_X - 2, y + SKY_Y - 2, SKY_W + 4, SKY_H + 4);
        g.enableScissor(x + SKY_X, y + SKY_Y, x + SKY_X + SKY_W, y + SKY_Y + SKY_H);
        sky(g, x, y, time);
        still(g, x, y, time);
        g.disableScissor();
        lamps(g, x, y, time);
        strip(g, x, y, time);
        map(g, x, y, time);
        info(g, x, y);
    }

    private void sky(GuiGraphics g, int x, int y, double time) {
        Sky sky = sky();
        int[] top = sky == Sky.NIGHT ? new int[]{11, 20, 48} : sky == Sky.RAIN ? new int[]{93, 102, 112} : new int[]{104, 160, 226};
        int[] bottom = sky == Sky.NIGHT ? new int[]{28, 42, 74} : sky == Sky.RAIN ? new int[]{138, 147, 155} : new int[]{190, 222, 246};
        for (int j = 0; j < SKY_H; j++) {
            double q = j / (double) (SKY_H - 1);
            int r = (int) (top[0] + (bottom[0] - top[0]) * q), gg = (int) (top[1] + (bottom[1] - top[1]) * q), b = (int) (top[2] + (bottom[2] - top[2]) * q);
            g.fill(x + SKY_X, y + SKY_Y + j, x + SKY_X + SKY_W, y + SKY_Y + j + 1, 0xFF000000 | r << 16 | gg << 8 | b);
        }
        int sx0 = x + SKY_X, sy0 = y + SKY_Y;
        if (sky == Sky.NIGHT) {
            int flick = (int) Math.floor(time * 2);
            for (int i = 0; i < 22; i++) {
                int px = sx0 + (int) (UuMachineArt.noise(i, 0) * SKY_W), py = sy0 + (int) (UuMachineArt.noise(i, 2) * 30);
                g.fill(px, py, px + 1, py + 1, UuMachineArt.noise(i, flick) > 0.85 ? 0xFFFFFFFF : 0xFF9FB0D8);
            }
            disc(g, sx0 + 92, sy0 + 8, 3, 0xFFE8ECF5);
            disc(g, sx0 + 93, sy0 + 7, 2, 0xFF1C2A4A);
        } else if (sky == Sky.RAIN) {
            for (int i = 0; i < 5; i++) {
                int cx = sx0 + i * 26 + (int) ((time * 2) % 26);
                for (int k = 0; k < 5; k++) g.fill(cx + k * 3 - 6, sy0 + 3 + (k * 5) % 4, cx + k * 3 + 3, sy0 + 7 + (k * 5) % 4, 0xD87D858E);
            }
            for (int i = 0; i < 40; i++) {
                double q = (time * 1.6 + UuMachineArt.noise(i, 0)) % 1;
                int rx = sx0 + (int) (UuMachineArt.noise(i, 5) * SKY_W - q * 6), ry = sy0 + (int) (q * SKY_H);
                g.fill(rx, ry, rx + 1, ry + 3, 0xB0CFE0F0);
            }
        } else {
            double t = sun();
            int cx = sx0 + 12 + (int) (t * (SKY_W - 24)), cy = sy0 + 30 - (int) (Math.sin(Math.PI * t) * 22);
            for (int r = 11; r > 6; r--) disc(g, cx, cy, r, 0x22FFF3B0);
            disc(g, cx, cy, 5, 0xFFFFE27A);
            disc(g, cx - 1, cy - 1, 3, 0xFFFFF6C8);
            if (menu.working.on()) for (int i = 0; i < 6; i++) {
                int tx = x + 40 + i * 16 + (int) ((time * 6) % 16);
                line(g, cx, cy, tx, y + (int) roofY(tx - x), 0x47FFF3B0);
            }
        }
    }

    /** The basin (the water), the glass roof, the vapour and the drops, and the distilled water tank. */
    private void still(GuiGraphics g, int x, int y, double time) {
        boolean work = menu.working.on();
        Sky sky = sky();
        MachineArt.steel(g, x + BASIN_X, y + BASIN_Y, BASIN_W, BASIN_H);
        VanillaFrame.inset(g, x + BASIN_X + 2, y + BASIN_Y + 2, BASIN_W - 4, BASIN_H - 4, 0xFF1B2230);
        int inner = BASIN_H - 6, level = level(waterShare(), inner);
        if (level > 0) {
            VanillaFrame.fluid(g, x + BASIN_X + 3, y + BASIN_Y + 3 + inner - level, BASIN_W - 6, level, new FluidStack(Fluids.WATER, 1000));
            g.fill(x + BASIN_X + 3, y + BASIN_Y + 3 + inner - level, x + BASIN_X + BASIN_W - 3, y + BASIN_Y + 4 + inner - level, WATER_LIGHT);
        }
        if (work) for (int i = 0; i < 14; i++) {
            double q = (time * 0.5 + UuMachineArt.noise(i, 0)) % 1;
            int vx = x + 36 + (int) (UuMachineArt.noise(i, 4) * 84);
            int vy = y + 60 - (int) (q * (60 - roofY(vx - x) - 4)) + 0;
            int alpha = (int) (140 * (1 - q));
            g.fill(vx + (int) (Math.sin(q * 6 + i) * 2), vy, vx + (int) (Math.sin(q * 6 + i) * 2) + 1, vy + 2, alpha << 24 | 0xE6F3FF);
        }
        // the glass roof, the block's navy grid
        for (int px = 31; px <= 128; px++) {
            int ry = y + (int) Math.round(roofY(px));
            g.fill(x + px, ry, x + px + 1, ry + 4, px % 4 == 0 ? NAVY_LIGHT : NAVY);
            g.fill(x + px, ry + 1, x + px + 1, ry + 2, px % 4 != 0 ? 0xFF252C6A : NAVY_LIGHT);
            g.fill(x + px, ry, x + px + 1, ry + 1, sky == Sky.NIGHT ? 0xFF4A5170 : 0xFFA7B4FF);
        }
        MachineArt.steel(g, x + 27, y + 24, 5, 6);
        MachineArt.steel(g, x + 127, y + 44, 6, 6);
        if (work) for (int i = 0; i < 7; i++) {
            double q = (time * 0.25 + UuMachineArt.noise(i, 8)) % 1;
            int dx = x + 36 + (int) (q * 90), dy = y + (int) roofY(dx - x) + 4;
            g.fill(dx, dy, dx + 2, dy + 2, 0xFFCFE9FF);
            g.fill(dx, dy, dx + 1, dy + 1, 0xFFFFFFFF);
        }
        // the gutter and the tank
        g.fill(x + 126, y + 50, x + 134, y + 52, STEEL_DARK);
        g.fill(x + 129, y + 50, x + 131, y + 54, STEEL_DARK);
        if (work) {
            int dy = y + 52 + (int) ((time * 1.3 % 1) * 3);
            g.fill(x + 129, dy, x + 131, dy + 2, 0xFFCFE9FF);
        }
        MachineArt.steel(g, x + TANK_X, y + TANK_Y, TANK_W, TANK_H);
        VanillaFrame.inset(g, x + TANK_X + 2, y + TANK_Y + 2, TANK_W - 4, TANK_H - 4, 0xFF1B2230);
        int tank = TANK_H - 6, dl = level(distilledShare(), tank);
        if (dl > 0) VanillaFrame.fluid(g, x + TANK_X + 3, y + TANK_Y + 3 + tank - dl, TANK_W - 6, dl, new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), 1000));
        for (int k = 1; k < 4; k++) g.fill(x + TANK_X + TANK_W - 6, y + TANK_Y + 2 + k * 5, x + TANK_X + TANK_W - 3, y + TANK_Y + 3 + k * 5, 0xFF282828);
    }

    private static int level(double share, int h) { return share <= 0 ? 0 : Math.max(1, (int) Math.round(Math.min(1, share) * h)); }

    /** Day, open sky, water, and the red one when the distilled water is full. */
    private void lamps(GuiGraphics g, int x, int y, double time) {
        int reason = menu.reason.get();
        Sky sky = sky();
        UuMachineArt.lamp(g, x + 12, y + 58, 0xFFFFCF40, sky == Sky.DAY);
        UuMachineArt.lamp(g, x + 12, y + 65, 0xFF78D8FF, sky != Sky.RAIN && reason != mio_icif_solar_distiller.REASON_COVERED);
        UuMachineArt.lamp(g, x + 12, y + 72, 0xFF4F86FF, menu.groupWater.get() > 0);
        UuMachineArt.lamp(g, x + 160, y + 58, 0xFFF0552F, reason == mio_icif_solar_distiller.REASON_FULL && ((int) (time * 3)) % 2 == 0);
    }

    /** The cycle toward the next millibucket, and what it is doing. */
    private void strip(GuiGraphics g, int x, int y, double time) {
        int w = 108;
        g.fill(x + 8, y + STRIP_Y, x + 8 + w, y + STRIP_Y + 3, 0xFF8B8B8B);
        double p = menu.progress.get() / (double) mio_icif_solar_distiller.PRODUCTION_INTERVAL;
        int f = (int) Math.round(w * Math.max(0, Math.min(1, p)));
        if (f > 0) {
            g.fill(x + 8, y + STRIP_Y, x + 8 + f, y + STRIP_Y + 3, 0xFF4F86FF);
            g.fill(x + 8, y + STRIP_Y, x + 8 + f, y + STRIP_Y + 1, 0xFF9DBBFF);
        }
        for (int i = 6; i < w; i += 6) g.fill(x + 8 + i, y + STRIP_Y, x + 9 + i, y + STRIP_Y + 3, 0xFFC6C6C6);
        Component rate = Component.translatable(K + "cycle", mio_icif_solar_distiller.PRODUCTION_INTERVAL / 20, mio_icif_solar_distiller.FLUID_PER_CYCLE);
        int rw = Math.min(font.width(rate), 52);
        drawFitted(g, font, rate, x + 168 - rw, y + STRIP_Y - 2, rw, SiGuiTheme.DIM, false);
        int reason = menu.reason.get();
        drawFitted(g, font, Component.translatable(K + "status." + reasonKey(reason)), x + 8, y + STRIP_Y + 5, 110, reasonInk(reason), false);
    }

    private static String reasonKey(int reason) {
        return switch (reason) {
            case mio_icif_solar_distiller.REASON_WORKING -> "working";
            case mio_icif_solar_distiller.REASON_DRY -> "dry";
            case mio_icif_solar_distiller.REASON_FULL -> "full";
            case mio_icif_solar_distiller.REASON_DIMENSION -> "dimension";
            case mio_icif_solar_distiller.REASON_WEATHER -> "weather";
            case mio_icif_solar_distiller.REASON_NIGHT -> "night";
            default -> "covered";
        };
    }

    private static int reasonInk(int reason) {
        return reason == mio_icif_solar_distiller.REASON_WORKING ? SiGuiTheme.GOOD
            : reason == mio_icif_solar_distiller.REASON_DRY || reason == mio_icif_solar_distiller.REASON_FULL || reason == mio_icif_solar_distiller.REASON_DIMENSION ? SiGuiTheme.BAD : SiGuiTheme.WARN;
    }

    /** The group from above: lit glass works, dark is covered, dim rests; this one has a white edge. */
    private void map(GuiGraphics g, int x, int y, double time) {
        VanillaFrame.inset(g, x + MAP_X, y + MAP_Y, MAP_BOX_W, MAP_BOX_H, 0xFF0E1330);
        int minX = SolarDistillerMenu.MAP_W, minY = SolarDistillerMenu.MAP_H, maxX = -1, maxY = -1;
        for (int j = 0; j < SolarDistillerMenu.MAP_H; j++) for (int i = 0; i < SolarDistillerMenu.MAP_W; i++) {
            if (menu.getCell(i, j) == 0) continue;
            minX = Math.min(minX, i); maxX = Math.max(maxX, i); minY = Math.min(minY, j); maxY = Math.max(maxY, j);
        }
        if (maxX < 0) return;
        int cw = maxX - minX + 1, ch = maxY - minY + 1;
        int cell = Math.max(3, Math.min(11, Math.min((MAP_BOX_W - 6) / cw, (MAP_BOX_H - 6) / ch)));
        int ox = x + MAP_X + 1 + (MAP_BOX_W - 2 - cw * cell) / 2, oy = y + MAP_Y + 1 + (MAP_BOX_H - 2 - ch * cell) / 2;
        int self = menu.selfCell.get(), selfX = self % SolarDistillerMenu.MAP_W, selfY = self / SolarDistillerMenu.MAP_W;
        int glint = (int) Math.floor(time * 2);
        for (int j = minY; j <= maxY; j++) for (int i = minX; i <= maxX; i++) {
            int kind = menu.getCell(i, j);
            if (kind == 0) continue;
            int cx = ox + (i - minX) * cell, cy = oy + (j - minY) * cell;
            if (menu.getCell(i + 1, j) != 0 && cell > 4) g.fill(cx + cell - 2, cy + cell / 2 - 1, cx + cell + 2, cy + cell / 2 + 1, NAVY_LIGHT);
            if (menu.getCell(i, j + 1) != 0 && cell > 4) g.fill(cx + cell / 2 - 1, cy + cell - 2, cx + cell / 2 + 1, cy + cell + 2, NAVY_LIGHT);
        }
        for (int j = minY; j <= maxY; j++) for (int i = minX; i <= maxX; i++) {
            int kind = menu.getCell(i, j);
            if (kind == 0) continue;
            int cx = ox + (i - minX) * cell + 1, cy = oy + (j - minY) * cell + 1, w = cell - 2;
            boolean work = kind == mio_icif_solar_distiller.CELL_WORKING, covered = kind == mio_icif_solar_distiller.CELL_COVERED;
            g.fill(cx, cy, cx + w, cy + w, work ? 0xFF2B3590 : covered ? 0xFF15171C : 0xFF1A1F4A);
            int grid = work ? 0xFF4A56C8 : covered ? 0xFF22252C : 0xFF2A2F5A;
            for (int q = 2; q < w; q += 3) {
                g.fill(cx + q, cy, cx + q + 1, cy + w, grid);
                g.fill(cx, cy + q, cx + w, cy + q + 1, grid);
            }
            if (work && w >= 4) g.fill(cx + 1, cy + 1, cx + 3, cy + 3, (glint + i * 7 + j * 3) % 6 == 0 ? 0xFFFFFFFF : 0xFFFFE27A);
            if (i == selfX && j == selfY) {
                g.fill(cx - 1, cy - 1, cx + w + 1, cy, 0xFFFFFFFF);
                g.fill(cx - 1, cy + w, cx + w + 1, cy + w + 1, 0xFFFFFFFF);
                g.fill(cx - 1, cy, cx, cy + w, 0xFFFFFFFF);
                g.fill(cx + w, cy, cx + w + 1, cy + w, 0xFFFFFFFF);
            }
        }
    }

    /** The group's size, its output and its two tanks. */
    private void info(GuiGraphics g, int x, int y) {
        VanillaFrame.inset(g, x + INFO_X, y + MAP_Y, INFO_W, MAP_BOX_H, VanillaFrame.WELL);
        int left = x + INFO_X + 4, right = x + INFO_X + INFO_W - 4, w = INFO_W - 8, n = menu.getGroupSize(), working = menu.groupWorking.get();
        int ty = y + MAP_Y + 4;
        drawFitted(g, font, n <= 1 ? Component.translatable(K + "single") : Component.translatable(K + "group", n), left, ty, w, SiGuiTheme.INK, false);
        Component state = n <= 1 ? Component.translatable(K + (working > 0 ? "single.working" : "single.idle")) : Component.translatable(K + "working", working);
        Component out = Component.translatable(K + "per_minute", working * PER_MINUTE);
        int ow = Math.min(font.width(out), w / 2);
        drawFitted(g, font, state, left, ty + 11, w - ow - 4, working > 0 ? SiGuiTheme.GOOD : SiGuiTheme.WARN, false);
        drawFitted(g, font, out, right - ow, ty + 11, ow, SiGuiTheme.INK, false);
        if (n > 1) {
            bar(g, left, ty + 24, w, Component.translatable(K + "water"), waterShare(), WATER, WATER_LIGHT);
            bar(g, left, ty + 36, w, Component.translatable(K + "distilled"), distilledShare(), 0xFFA9E2F5, 0xFFE6FBFF);
        } else {
            drawFitted(g, font, Component.translatable(K + "single.hint"), left, ty + 24, w, SiGuiTheme.DIM, false);
            bar(g, left, ty + 36, w, Component.translatable(K + "water"), waterShare(), WATER, WATER_LIGHT);
        }
    }

    /** A label, a bar and its percentage on one line. */
    private void bar(GuiGraphics g, int left, int ty, int w, Component label, double share, int fill, int light) {
        String pct = Quantity.percent(Math.max(0, Math.min(1, share)));
        int lw = Math.min(font.width(label), 40), pw = font.width("100%");
        drawFitted(g, font, label, left, ty, lw, SiGuiTheme.DIM, false);
        g.drawString(font, pct, left + w - font.width(pct), ty, SiGuiTheme.DIM, false);
        int bx = left + lw + 3, bw = w - lw - 3 - pw - 3;
        VanillaFrame.inset(g, bx, ty + 1, bw, 6, 0xFF1B2230);
        int f = (int) Math.round((bw - 2) * Math.max(0, Math.min(1, share)));
        if (f > 0) {
            g.fill(bx + 1, ty + 2, bx + 1 + f, ty + 6, fill);
            g.fill(bx + 1, ty + 2, bx + 1 + f, ty + 3, light);
        }
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int colour) {
        for (int j = -r; j <= r; j++) {
            int w = (int) Math.round(Math.sqrt(r * r - j * j));
            if (w > 0) g.fill(cx - w, cy + j, cx + w + 1, cy + j + 1, colour);
        }
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + (steps == 0 ? 0 : (x1 - x0) * i / steps), py = y0 + (steps == 0 ? 0 : (y1 - y0) * i / steps);
            g.fill(px, py, px + 1, py + 1, colour);
        }
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int rx = mx - leftPos, ry = my - topPos;
        return rx >= x && rx < x + w && ry >= y && ry < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null) return;
        List<FormattedCharSequence> tip = new ArrayList<>();
        boolean group = menu.getGroupSize() > 1;
        if (in(mouseX, mouseY, BASIN_X, BASIN_Y, BASIN_W, BASIN_H)) {
            tip.add(Fluids.WATER.getFluidType().getDescription().getVisualOrderText());
            tip.add(amount(menu.groupWater.get(), menu.groupWaterRoom.get(), group));
        } else if (in(mouseX, mouseY, TANK_X, TANK_Y, TANK_W, TANK_H)) {
            tip.add(mio_icif_fluids.DISTILLEDWATER.get().getFluidType().getDescription().getVisualOrderText());
            tip.add(amount(menu.groupDistilled.get(), menu.groupDistilledRoom.get(), group));
        } else if (in(mouseX, mouseY, 11, 57, 6, 20) || in(mouseX, mouseY, 159, 57, 6, 6)) {
            for (String lamp : new String[]{"sun", "sky", "water", "full"}) tip.addAll(font.split(Component.translatable(K + "lamp." + lamp), 220));
        } else if (in(mouseX, mouseY, MAP_X, MAP_Y, MAP_BOX_W, MAP_BOX_H)) {
            tip.addAll(font.split(Component.translatable(K + "map.hint"), 220));
            if (group) tip.addAll(font.split(Component.translatable(K + "share.hint").withStyle(ChatFormatting.GRAY), 220));
        } else if (in(mouseX, mouseY, INFO_X, MAP_Y, INFO_W, MAP_BOX_H) && group) {
            tip.addAll(font.split(Component.translatable(K + "share.hint"), 220));
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }

    private FormattedCharSequence amount(int amount, int room, boolean group) {
        String text = String.format(Locale.ROOT, "%,d / %,d mB", amount, room);
        return (group ? Component.translatable(K + "group_amount", text) : Component.literal(text)).withStyle(ChatFormatting.GRAY).getVisualOrderText();
    }
}
