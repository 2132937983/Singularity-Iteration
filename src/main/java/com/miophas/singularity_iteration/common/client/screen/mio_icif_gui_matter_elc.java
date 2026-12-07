package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.menu.producer.MatterElcMenu;
import com.miophas.singularity_iteration.common.processing.UuFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The Matter Generator's screen. 0.1.11.265: the machine chamber, 176 x 240. Scrap goes in on the left and fills the amplifier
 * gauge; in the middle two field coils arc onto the next millibucket of UU-matter as it forms; it drips into the tank on the
 * right, which fills cells and buckets. The window below says what it does and how far it is.
 */
@SuppressWarnings("null")
public class mio_icif_gui_matter_elc extends mio_icif_screen<MatterElcMenu> {
    private static final String K = "gui.siteration.matter_elc.";
    private static final int GAUGE_X = 10, GAUGE_Y = 40, GAUGE_W = 14, GAUGE_H = 50;
    private static final int CHAMBER_X = 38, CHAMBER_Y = 17, CHAMBER_W = 80, CHAMBER_H = 66, LAMP_Y = 87;
    private static final int TANK_X = 128, TANK_Y = 18, TANK_W = 16, TANK_H = 72;
    private static final int WIN_X = 7, WIN_Y = 98, WIN_W = 162, WIN_H = 54, LINE = 12, BOLT_X = 160, BOLT_Y = 4;
    /** Credit drawn as a full gauge: one scrap box. */
    private static final double GAUGE_FULL = mio_icif_matter_elc.SCRAPBOX_BONUS;
    private static final int INK = 0x2A2E33, DIM = 0x50575D, GOOD = 0x1F5A3D, WARN = 0x744A00, BAD = 0xA02418;
    private static final int AMBER = 0xFFF2A33A;

    public mio_icif_gui_matter_elc(MatterElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MatterElcMenu.GUI_WIDTH;
        this.imageHeight = MatterElcMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected net.minecraft.world.item.ItemStack slotGhost(Slot slot) {
        if (slot.x == MatterElcMenu.AMPLIFIER_X && slot.y == MatterElcMenu.AMPLIFIER_Y)
            return new net.minecraft.world.item.ItemStack(com.miophas.singularity_iteration.common.item.normal.mio_icif_normal.SCRAP.get());
        return super.slotGhost(slot);
    }

    private long unit() { return mio_icif_matter_elc.EU_PER_MB; }

    /** How far the next millibucket is, 0 to 1. */
    private double share() { return Math.min(1, menu.getWork() / (double) unit()); }

    /** The EU of work it gains in a tick at the last input: amplified EU counts six times. */
    private long gain() {
        long in = menu.getInput();
        return in + (mio_icif_matter_elc.AMPLIFIER_MULTIPLIER - 1) * Math.min(in, menu.getCredit());
    }

    private boolean running() { return menu.getInput() > 0 && !menu.is(MatterElcMenu.STOPPED); }

    private String statusKey() {
        if (menu.is(MatterElcMenu.STOPPED)) return "stopped";
        if (menu.is(MatterElcMenu.FULL)) return "full";
        if (menu.getInput() > 0) return menu.is(MatterElcMenu.AMPLIFYING) ? "amplifying" : "running";
        return "waiting";
    }

    private int statusInk(String key) {
        return switch (key) {
            case "running", "amplifying" -> GOOD;
            case "stopped", "full" -> BAD;
            default -> WARN;
        };
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0 && slot.x < imageWidth) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, Math.min(1, (menu.getStored() + menu.getInput()) / (double) unit()));
        feeder(g, x, y, time);
        chamber(g, x, y, time);
        tank(g, x, y, time);
        VanillaFrame.inset(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, 0xFFB9B9B9);
        info(g, x + WIN_X + 4, y + WIN_Y + 4, WIN_W - 8);
    }

    /** The scrap slot, the chute and the amplifier gauge, with a copper pipe into the chamber. */
    private void feeder(GuiGraphicsExtractor g, int x, int y, double time) {
        int sx = x + MatterElcMenu.AMPLIFIER_X, sy = y + MatterElcMenu.AMPLIFIER_Y;
        g.fill(sx + 5, sy + 17, sx + 11, sy + 22, UuMachineArt.COPPER_DARK);
        g.fill(sx + 6, sy + 17, sx + 10, sy + 22, UuMachineArt.COPPER);
        MachineArt.steel(g, x + GAUGE_X - 2, y + GAUGE_Y - 2, GAUGE_W + 4, GAUGE_H + 4);
        VanillaFrame.inset(g, x + GAUGE_X, y + GAUGE_Y, GAUGE_W, GAUGE_H, 0xFF30363B);
        long credit = menu.getCredit();
        int level = credit <= 0 ? 0 : Math.max(1, (int) Math.round(Math.min(1, credit / GAUGE_FULL) * (GAUGE_H - 2)));
        int top = y + GAUGE_Y + GAUGE_H - 1 - level;
        if (level > 0) {
            g.fill(x + GAUGE_X + 1, top, x + GAUGE_X + GAUGE_W - 1, y + GAUGE_Y + GAUGE_H - 1, UuMachineArt.COPPER);
            g.fill(x + GAUGE_X + 1, top, x + GAUGE_X + 3, y + GAUGE_Y + GAUGE_H - 1, UuMachineArt.COPPER_LIGHT);
            g.fill(x + GAUGE_X + GAUGE_W - 3, top, x + GAUGE_X + GAUGE_W - 1, y + GAUGE_Y + GAUGE_H - 1, UuMachineArt.COPPER_DARK);
            g.fill(x + GAUGE_X + 1, top, x + GAUGE_X + GAUGE_W - 1, top + 1, 0xFFFFE2B0);
        }
        for (int k = 1; k < 5; k++) {
            int ty = y + GAUGE_Y + k * GAUGE_H / 5;
            g.fill(x + GAUGE_X + GAUGE_W - 5, ty, x + GAUGE_X + GAUGE_W - 1, ty + 1, 0xFF22262A);
        }
        boolean amp = menu.is(MatterElcMenu.AMPLIFYING) && running();
        UuMachineArt.pipe(g, x + GAUGE_X + GAUGE_W + 2, x + CHAMBER_X - 2, y + 66, credit > 0 ? UuMachineArt.COPPER_DARK : 0xFF788084, UuMachineArt.COPPER_LIGHT, amp, time);
    }

    /** The chamber: two field coils, arcs onto the forming droplet, scrap flying in while it amplifies. */
    private void chamber(GuiGraphicsExtractor g, int x, int y, double time) {
        int cx0 = x + CHAMBER_X, cy0 = y + CHAMBER_Y;
        MachineArt.iron(g, cx0 - 2, cy0 - 2, CHAMBER_W + 4, CHAMBER_H + 13);
        VanillaFrame.inset(g, cx0, cy0, CHAMBER_W, CHAMBER_H, UuMachineArt.GLASS);
        boolean run = running(), amp = run && menu.is(MatterElcMenu.AMPLIFYING);
        int arc = amp ? UuMachineArt.UU_LIGHT : UuMachineArt.CYAN, mx = cx0 + CHAMBER_W / 2, my = cy0 + CHAMBER_H / 2 - 2;
        // the coils
        for (int side = 0; side < 2; side++) {
            int px = side == 0 ? cx0 + 4 : cx0 + CHAMBER_W - 11;
            g.fill(px, cy0 + 5, px + 7, cy0 + CHAMBER_H - 5, 0xFF464C50);
            for (int k = 0; k < 9; k++) {
                int ry = cy0 + 8 + k * 6;
                boolean glow = run && ((int) (time * 8) + k + side * 3) % 9 < 3;
                g.fill(px - 1, ry, px + 8, ry + 3, glow ? arc : UuMachineArt.COPPER);
                g.fill(px - 1, ry, px + 8, ry + 1, glow ? 0xFFFFFFFF : UuMachineArt.COPPER_LIGHT);
            }
        }
        // the droplet: grows with the work toward the next millibucket
        double share = share(), pulse = run ? 0.5 + 0.5 * Math.sin(time * 6) : 0;
        int r = 3 + (int) Math.round(share * 11);
        if (run) {
            int halo = r + 3 + (int) Math.round(pulse * 2);
            disc(g, mx, my, halo, (amp ? 0x30E36BE3 : 0x3066E0F0));
        }
        disc(g, mx, my, r, UuMachineArt.UU_DARK);
        disc(g, mx - 1, my - 1, Math.max(1, r - 2), UuMachineArt.UU);
        g.fill(mx - r / 2 - 1, my - r / 2 - 1, mx - r / 2 + 1, my - r / 2 + 1, 0xFFFFFFFF);
        // arcs from the coils to the droplet
        if (run) {
            int step = (int) Math.floor(time * 12);
            for (int a = 0; a < 4; a++) {
                int side = a % 2, from = side == 0 ? cx0 + 12 : cx0 + CHAMBER_W - 12;
                int fy = cy0 + 10 + (int) (UuMachineArt.noise(step, a) * (CHAMBER_H - 20));
                bolt(g, from, fy, side == 0 ? mx - r : mx + r, my + (int) ((UuMachineArt.noise(a, step) - 0.5) * r), arc, step * 7 + a);
            }
        }
        // scrap flying in
        if (amp) for (int i = 0; i < 6; i++) {
            double q = (time * 0.9 + UuMachineArt.noise(i, 5)) % 1;
            int px = cx0 + 1 + (int) (q * (mx - r - cx0 - 2)), py = y + 66 + (int) ((UuMachineArt.noise(i, 9) - 0.5) * 10 * (1 - q)) - (int) (q * (y + 66 - my) * 0.6);
            g.fill(px, py, px + 2, py + 2, i % 3 == 0 ? 0xFF6B5A44 : i % 3 == 1 ? 0xFF8C8C8C : UuMachineArt.COPPER_DARK);
        }
        // a drip into the outlet when a millibucket is done
        g.fill(mx - 3, cy0 + CHAMBER_H - 4, mx + 4, cy0 + CHAMBER_H - 1, 0xFF464C50);
        if (run) {
            double q = (time * 2) % 1;
            int dy = my + r + 1 + (int) (q * (cy0 + CHAMBER_H - 5 - my - r - 1));
            g.fill(mx, dy, mx + 2, dy + 2, UuMachineArt.UU_LIGHT);
        }
        if (menu.is(MatterElcMenu.STOPPED)) {
            g.pose().pushMatrix();
            g.nextStratum();
            g.fill(cx0 + 1, cy0 + 1, cx0 + CHAMBER_W - 1, cy0 + CHAMBER_H - 1, 0x80000000);
            g.pose().popMatrix();
        }
        // the lamps under the glass
        UuMachineArt.lamp(g, cx0 + 4, y + LAMP_Y, 0xFFFFCF40, menu.getStored() > 0 || menu.getInput() > 0);
        UuMachineArt.lamp(g, cx0 + 11, y + LAMP_Y, 0xFF50D080, run);
        UuMachineArt.lamp(g, cx0 + 18, y + LAMP_Y, AMBER, amp);
        boolean alert = menu.is(MatterElcMenu.STOPPED) || menu.is(MatterElcMenu.FULL);
        UuMachineArt.lamp(g, cx0 + 25, y + LAMP_Y, 0xFFF0552F, alert && ((int) (time * 3)) % 2 == 0);
        // the outlet pipe to the tank
        UuMachineArt.pipe(g, cx0 + CHAMBER_W + 2, x + TANK_X - 2, cy0 + CHAMBER_H - 6, menu.getFluidAmount() > 0 ? UuMachineArt.UU_DARK : 0xFF788084, UuMachineArt.UU_LIGHT, run, time);
    }

    /** The tank, and the cell line beside it from the empty slot down to the output. */
    private void tank(GuiGraphicsExtractor g, int x, int y, double time) {
        MachineArt.steel(g, x + TANK_X - 2, y + TANK_Y - 2, TANK_W + 4, TANK_H + 4);
        VanillaFrame.inset(g, x + TANK_X, y + TANK_Y, TANK_W, TANK_H, 0xFF6E6E6E);
        int amount = menu.getFluidAmount(), capacity = Math.max(1, menu.getFluidCapacity());
        int level = amount <= 0 ? 0 : Math.max(1, (int) Math.min(TANK_H - 2, (long) amount * (TANK_H - 2) / capacity));
        if (level > 0) {
            VanillaFrame.fluid(g, x + TANK_X + 1, y + TANK_Y + TANK_H - 1 - level, TANK_W - 2, level, new FluidStack(mio_icif_fluids.UUMATTER.get(), 1000));
            if (running()) for (int i = 0; i < 4; i++) {
                double q = (time * 0.35 + UuMachineArt.noise(i, 0)) % 1;
                int bx = x + TANK_X + 2 + (int) (UuMachineArt.noise(i, 3) * (TANK_W - 5)), by = y + TANK_Y + TANK_H - 1 - (int) (q * level);
                g.fill(bx, by, bx + 1 + i % 2, by + 1 + i % 2, UuMachineArt.UU_LIGHT);
            }
        }
        for (int k = 1; k <= 7; k++) {
            int ty = y + TANK_Y + k * TANK_H / 8;
            g.fill(x + TANK_X + TANK_W - 5, ty, x + TANK_X + TANK_W - 1, ty + 1, 0xFF282828);
        }
        // from the tank to the cell, and the filled cell down to the output
        int lx = x + MatterElcMenu.CONTAINER_X + 7;
        g.fill(x + TANK_X + TANK_W + 2, y + 44, lx, y + 47, 0xFF464C50);
        g.fill(lx, y + MatterElcMenu.CONTAINER_Y + 17, lx + 3, y + MatterElcMenu.OUTPUT_Y - 1, 0xFF464C50);
        g.fill(lx + 1, y + MatterElcMenu.CONTAINER_Y + 17, lx + 2, y + MatterElcMenu.OUTPUT_Y - 1, amount > 0 ? UuMachineArt.UU_DARK : 0xFF788084);
        for (int k = 0; k < 3; k++) {
            int ay = y + MatterElcMenu.OUTPUT_Y - 8 + k;
            g.fill(lx - 2 + k, ay, lx + 5 - k, ay + 1, 0xFF464C50);
        }
    }

    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int colour) {
        for (int j = -r; j <= r; j++) {
            int w = (int) Math.round(Math.sqrt(r * r - j * j));
            if (w > 0) g.fill(cx - w, cy + j, cx + w + 1, cy + j + 1, colour);
        }
    }

    /** A jagged arc from (x0, y0) to (x1, y1). */
    private static void bolt(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int colour, int seed) {
        int n = 6, px = x0, py = y0;
        for (int i = 1; i <= n; i++) {
            int qx = x0 + (x1 - x0) * i / n, qy = y0 + (y1 - y0) * i / n + (i < n ? (int) ((UuMachineArt.noise(seed, i) - 0.5) * 8) : 0);
            line(g, px, py, qx, qy, colour);
            px = qx;
            py = qy;
        }
    }

    private static void line(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int colour) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + (steps == 0 ? 0 : (x1 - x0) * i / steps), py = y0 + (steps == 0 ? 0 : (y1 - y0) * i / steps);
            g.fill(px, py, px + 1, py + 1, colour);
        }
    }

    /** What it does, how far the next millibucket is, the amplifier left, and the input. */
    private void info(GuiGraphicsExtractor g, int left, int ty, int w) {
        String key = statusKey();
        Component percent = Component.literal(String.format(Locale.ROOT, "%.1f%%", 100 * share()));
        int pw = font.width(percent);
        drawFitted(g, font, Component.translatable(K + "status." + key), left, ty, w - pw - 6, statusInk(key), false);
        g.text(font, percent, left + w - pw, ty, GuiInk.text(INK), false);
        row(g, left, ty + LINE, w, Component.translatable(K + "next"),
            Component.literal(UuFormat.eu(Math.min(menu.getWork(), unit())) + " / " + UuFormat.eu(unit()) + " EU"), INK);
        long credit = menu.getCredit();
        if (credit > 0)
            row(g, left, ty + 2 * LINE, w, Component.translatable(K + "credit"),
                Component.literal(UuFormat.eu(credit) + " EU ×" + mio_icif_matter_elc.AMPLIFIER_MULTIPLIER), WARN);
        else drawFitted(g, font, Component.translatable(K + "credit.none"), left, ty + 2 * LINE, w, DIM, false);
        long in = menu.getInput(), gain = gain();
        Component rate = in <= 0 ? Component.literal("—")
            : Component.translatable(K + "rate", UuFormat.eu(in), MinerReadout.time((int) Math.min(Integer.MAX_VALUE,
                (Math.max(0, unit() - Math.min(menu.getWork(), unit())) + gain - 1) / Math.max(1, gain) / 20 + 1)));
        row(g, left, ty + 3 * LINE, w, Component.translatable(K + "input"), rate, in > 0 ? INK : DIM);
    }

    private void row(GuiGraphicsExtractor g, int x, int y, int w, Component label, Component value, int ink) {
        int rw = Math.min(font.width(value), w * 2 / 3);
        drawFitted(g, font, label, x, y, w - rw - 4, DIM, false);
        drawFitted(g, font, value, x + w - rw, y, rw, ink, false);
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int rx = mx - leftPos, ry = my - topPos;
        return rx >= x && rx < x + w && ry >= y && ry < y + h;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null) return;
        List<FormattedCharSequence> tip = new ArrayList<>();
        if (in(mouseX, mouseY, TANK_X, TANK_Y, TANK_W, TANK_H)) {
            tip.add(mio_icif_fluids.UUMATTER.get().getFluidType().getDescription().getVisualOrderText());
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d mB", menu.getFluidAmount(), menu.getFluidCapacity())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        } else if (in(mouseX, mouseY, GAUGE_X - 2, GAUGE_Y - 2, GAUGE_W + 4, GAUGE_H + 4)) {
            tip.add(Component.translatable(K + "credit").append(": " + String.format(Locale.ROOT, "%,d EU", menu.getCredit())).getVisualOrderText());
            tip.addAll(font.split(Component.translatable(K + "credit.hint", mio_icif_matter_elc.AMPLIFIER_MULTIPLIER).withStyle(ChatFormatting.GRAY), 200));
        } else if (in(mouseX, mouseY, CHAMBER_X, LAMP_Y - 1, 32, 6)) {
            for (String lamp : new String[]{"power", "running", "amplifying", "alert"})
                tip.addAll(font.split(Component.translatable(K + "lamp." + lamp), 220));
        } else if (in(mouseX, mouseY, CHAMBER_X, CHAMBER_Y, CHAMBER_W, CHAMBER_H)) {
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d EU", Math.min(menu.getWork(), unit()), unit())).getVisualOrderText());
            tip.addAll(font.split(Component.translatable(K + "chamber.hint", String.format(Locale.ROOT, "%,d", unit())).withStyle(ChatFormatting.GRAY), 220));
        } else if (in(mouseX, mouseY, BOLT_X - 1, BOLT_Y - 1, 11, 15)) {
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d EU", menu.getStored())).getVisualOrderText());
        }
        if (!tip.isEmpty()) g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
    }
}
