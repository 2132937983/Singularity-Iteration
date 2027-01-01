package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.menu.producer.MatterElcMenu;
import com.miophas.singularity_iteration.common.processing.UuFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.item.ItemStack;

/**
 * The Matter Generator's screen. 0.1.11.265: the machine chamber, 176 x 240. Scrap goes in on the left and fills the amplifier
 * gauge; in the middle two beams of light meet and the next millibucket of UU-matter forms; it drips into the tank on the
 * right, which fills cells and buckets. The window below says what it does and how far it is.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_matter_elc extends mio_icif_screen<MatterElcMenu> {
    private static final String K = "gui.mio_icif.matter_elc.";
    private static final int GAUGE_X = 10, GAUGE_Y = 40, GAUGE_W = 14, GAUGE_H = 50;
    private static final int CHAMBER_X = 38, CHAMBER_Y = 17, CHAMBER_W = 80, CHAMBER_H = 66, LAMP_Y = 87;
    private static final int TANK_X = 128, TANK_Y = 18, TANK_W = 16, TANK_H = 72;
    private static final int WIN_X = 7, WIN_Y = 98, WIN_W = 162, WIN_H = 54, LINE = 12, BOLT_X = 160, BOLT_Y = 4;
    /** Credit drawn as a full gauge: one scrap box. */
    private static final double GAUGE_FULL = mio_icif_matter_elc.SCRAPBOX_BONUS;
    private static final int AMBER = 0xFFF2A33A;

    public mio_icif_gui_matter_elc(MatterElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MatterElcMenu.GUI_WIDTH;
        this.imageHeight = MatterElcMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.x == MatterElcMenu.AMPLIFIER_X && slot.y == MatterElcMenu.AMPLIFIER_Y)
            return new ItemStack(mio_icif_normal.SCRAP.get());
        return super.slotGhost(slot);
    }

    private long unit() { return mio_icif_matter_elc.EU_PER_MB; }

    /** How far the next millibucket is, 0 to 1. */
    private double share() { return Math.min(1, menu.work.get() / (double) unit()); }

    /** The EU of work it gains in a tick at the last input: amplified EU counts six times. */
    private long gain() {
        long in = menu.input.get();
        return in + (mio_icif_matter_elc.AMPLIFIER_MULTIPLIER - 1) * Math.min(in, menu.credit.get());
    }

    private boolean running() { return menu.input.get() > 0 && !menu.stopped.on(); }

    private String statusKey() {
        if (menu.stopped.on()) return "stopped";
        if (menu.full.on()) return "full";
        if (menu.input.get() > 0) return menu.amplifying.on() ? "amplifying" : "running";
        return "waiting";
    }

    private int statusInk(String key) {
        return switch (key) {
            case "running", "amplifying" -> SiGuiTheme.GOOD;
            case "stopped", "full" -> SiGuiTheme.BAD;
            default -> SiGuiTheme.WARN;
        };
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0 && slot.x < imageWidth) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, Math.min(1, (menu.stored.get() + menu.input.get()) / (double) unit()));
        feeder(g, x, y, time);
        chamber(g, x, y, time);
        tank(g, x, y, time);
        VanillaFrame.inset(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, VanillaFrame.WELL);
        info(g, x + WIN_X + 4, y + WIN_Y + 4, WIN_W - 8);
    }

    /** The scrap slot, the chute and the amplifier gauge, with a copper pipe into the chamber. */
    private void feeder(GuiGraphics g, int x, int y, double time) {
        int sx = x + MatterElcMenu.AMPLIFIER_X, sy = y + MatterElcMenu.AMPLIFIER_Y;
        g.fill(sx + 5, sy + 17, sx + 11, sy + 22, UuMachineArt.COPPER_DARK);
        g.fill(sx + 6, sy + 17, sx + 10, sy + 22, UuMachineArt.COPPER);
        MachineArt.steel(g, x + GAUGE_X - 2, y + GAUGE_Y - 2, GAUGE_W + 4, GAUGE_H + 4);
        VanillaFrame.inset(g, x + GAUGE_X, y + GAUGE_Y, GAUGE_W, GAUGE_H, 0xFF30363B);
        long credit = menu.credit.get();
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
        boolean amp = menu.amplifying.on() && running();
        UuMachineArt.pipe(g, x + GAUGE_X + GAUGE_W + 2, x + CHAMBER_X - 2, y + 66, credit > 0 ? UuMachineArt.COPPER_DARK : 0xFF788084, UuMachineArt.COPPER_LIGHT, amp, time);
    }

    /**
     * The chamber. 0.1.11.459: the same machine as in the block's window (it was two coils that struck arcs onto a ball): two
     * accelerators send light against each other, where the beams meet light turns into matter, and the drop of the next
     * millibucket grows under it. Scrap in the amplifier slot goes into the meeting point as a target.
     */
    private void chamber(GuiGraphics g, int x, int y, double time) {
        int cx0 = x + CHAMBER_X, cy0 = y + CHAMBER_Y;
        MachineArt.iron(g, cx0 - 2, cy0 - 2, CHAMBER_W + 4, CHAMBER_H + 13);
        VanillaFrame.inset(g, cx0, cy0, CHAMBER_W, CHAMBER_H, UuMachineArt.GLASS);
        boolean run = running(), amp = run && menu.amplifying.on();
        int mx = cx0 + CHAMBER_W / 2, my = cy0 + 26;
        for (int side = 0; side < 2; side++) accelerator(g, side == 0 ? cx0 + 1 : cx0 + CHAMBER_W - 1, side == 0 ? 1 : -1, mx, my, run, amp, time);
        // scrap flying into the meeting point
        if (amp) for (int i = 0; i < 6; i++) {
            double q = (time * 0.9 + UuMachineArt.noise(i, 5)) % 1;
            int px = cx0 + 1 + (int) (q * (mx - cx0 - 3)), py = y + 66 + (int) ((UuMachineArt.noise(i, 9) - 0.5) * 10 * (1 - q)) - (int) (q * (y + 64 - my));
            g.fill(px, py, px + 2, py + 2, scrap(i));
        }
        if (run) {
            int beat = (int) Math.round(Math.sin(time * 6));
            disc(g, mx, my, 9 + beat, 0x30E9A8FF);
            disc(g, mx, my, 6, 0x70A845D0);
            disc(g, mx, my, 4, 0xFFE9A8FF);
            if (amp) g.fill(mx - 2, my - 2, mx + 2, my + 2, scrap((int) (time * 4) % 3));
            else disc(g, mx, my, 2, 0xFFFFFFFF);
            pairs(g, mx, my, time);
        }
        // the drop of the next millibucket, over the dish that leads to the tank
        int base = cy0 + CHAMBER_H, r = 1 + (int) Math.round(share() * 5);
        g.fill(mx - 11, base - 9, mx - 9, base - 5, 0xFF8C959B);
        g.fill(mx + 10, base - 9, mx + 12, base - 5, 0xFF8C959B);
        g.fill(mx - 9, base - 7, mx + 10, base - 5, 0xFF8C959B);
        boolean wet = run || menu.fluid.amount() > 0;
        if (wet) g.fill(mx - 9, base - 8, mx + 10, base - 7, UuMachineArt.UU);
        g.fill(mx + 12, base - 7, cx0 + CHAMBER_W - 1, base - 4, 0xFF464C50);
        g.fill(mx + 12, base - 6, cx0 + CHAMBER_W - 1, base - 5, wet ? UuMachineArt.UU_DARK : 0xFF788084);
        disc(g, mx, base - 17, r, UuMachineArt.UU_DARK);
        if (r > 1) disc(g, mx, base - 17, r - 1, UuMachineArt.UU);
        if (r > 2) g.fill(mx - 2, base - 19, mx, base - 17, UuMachineArt.UU_LIGHT);
        if (menu.stopped.on()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(cx0 + 1, cy0 + 1, cx0 + CHAMBER_W - 1, cy0 + CHAMBER_H - 1, 0x80000000);
            g.pose().popPose();
        }
        // the lamps under the glass
        UuMachineArt.lamp(g, cx0 + 4, y + LAMP_Y, 0xFFFFCF40, menu.stored.get() > 0 || menu.input.get() > 0);
        UuMachineArt.lamp(g, cx0 + 11, y + LAMP_Y, 0xFF50D080, run);
        UuMachineArt.lamp(g, cx0 + 18, y + LAMP_Y, AMBER, amp);
        boolean alert = menu.stopped.on() || menu.full.on();
        UuMachineArt.lamp(g, cx0 + 25, y + LAMP_Y, 0xFFF0552F, alert && ((int) (time * 3)) % 2 == 0);
        // the outlet pipe to the tank
        UuMachineArt.pipe(g, cx0 + CHAMBER_W + 2, x + TANK_X - 2, cy0 + CHAMBER_H - 6, menu.fluid.amount() > 0 ? UuMachineArt.UU_DARK : 0xFF788084, UuMachineArt.UU_LIGHT, run, time);
    }

    private static int scrap(int i) { return i % 3 == 0 ? 0xFF6B5A44 : i % 3 == 1 ? 0xFF8C8C8C : UuMachineArt.COPPER_DARK; }

    /** One accelerator from the wall at {@code x0} towards the middle ({@code dir}): copper cavities that light up one after the other, and its beam. */
    private static void accelerator(GuiGraphics g, int x0, int dir, int mx, int my, boolean run, boolean amp, double time) {
        for (int k = 0; k < 4; k++) {
            int a = x0 + dir * (1 + k * 6), b = a + dir * 4, c = b + dir * 2, h = 9 - k;
            int l = Math.min(a, b), r = Math.max(a, b);
            g.fill(l, my - h, r, my + h, UuMachineArt.COPPER);
            g.fill(l, my - h, r, my - h + 2, UuMachineArt.COPPER_LIGHT);
            g.fill(l, my + h - 2, r, my + h, UuMachineArt.COPPER_DARK);
            g.fill(Math.min(b, c), my - h + 2, Math.max(b, c), my + h - 2, run && ((int) (time * 10) + 8 - k) % 4 == 0 ? 0xFFC8FBFF : 0xFF5B646A);
        }
        if (!run) return;
        int from = x0 + dir * 25, to = mx - dir * 3;
        g.fill(Math.min(from, to), my - 2, Math.max(from, to), my + 2, amp ? 0x60D86AD8 : 0x6018B4C4);
        g.fill(Math.min(from, to), my - 1, Math.max(from, to), my + 1, amp ? 0xFFF2C8F2 : 0xFFC8FBFF);
        for (int k = 0; k < 3; k++) {
            int p = from + (int) ((to - from) * ((time * 2 + k / 3.0) % 1));
            g.fill(p - 1, my - 1, p + 2, my + 1, 0xFFFFFFFF);
        }
    }

    /** Matter and antimatter leave the flash in pairs and curl apart, each the other way. */
    private static void pairs(GuiGraphics g, int mx, int my, double time) {
        for (int p = 0; p < 2; p++) {
            double age = (time * 0.8 + p * 0.5) % 1, start = UuMachineArt.noise((int) Math.floor(time * 0.8 + p * 0.5), p) * Math.PI * 2;
            for (int s = -1; s <= 1; s += 2) for (int k = Math.max(0, (int) (age * 26) - 12); k < Math.min(16, age * 26); k++) {
                double a = start + 0.3 * k * s, q = 5 + k * 0.9;
                int ax = (int) Math.round(mx + Math.cos(a) * q * 0.9), ay = (int) Math.round(my + Math.sin(a) * q * 0.75);
                g.fill(ax, ay, ax + 1, ay + 1, s < 0 ? UuMachineArt.CYAN : UuMachineArt.UU_LIGHT);
            }
        }
    }

    /** The tank, and the cell line beside it from the empty slot down to the output. */
    private void tank(GuiGraphics g, int x, int y, double time) {
        MachineArt.steel(g, x + TANK_X - 2, y + TANK_Y - 2, TANK_W + 4, TANK_H + 4);
        VanillaFrame.inset(g, x + TANK_X, y + TANK_Y, TANK_W, TANK_H, 0xFF6E6E6E);
        int amount = menu.fluid.amount(), capacity = Math.max(1, menu.fluid.capacity());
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

    private static void disc(GuiGraphics g, int cx, int cy, int r, int colour) {
        for (int j = -r; j <= r; j++) {
            int w = (int) Math.round(Math.sqrt(r * r - j * j));
            if (w > 0) g.fill(cx - w, cy + j, cx + w + 1, cy + j + 1, colour);
        }
    }

    /** What it does, how far the next millibucket is, the amplifier left, and the input. */
    private void info(GuiGraphics g, int left, int ty, int w) {
        String key = statusKey();
        Component percent = Component.literal(Quantity.finePercent(share(), 1));
        int pw = font.width(percent);
        drawFitted(g, font, Component.translatable(K + "status." + key), left, ty, w - pw - 6, statusInk(key), false);
        g.drawString(font, percent, left + w - pw, ty, SiGuiTheme.INK, false);
        row(g, left, ty + LINE, w, Component.translatable(K + "next"),
            Component.literal(UuFormat.eu(Math.min(menu.work.get(), unit())) + " / " + UuFormat.eu(unit()) + " EU"), SiGuiTheme.INK);
        long credit = menu.credit.get();
        if (credit > 0)
            row(g, left, ty + 2 * LINE, w, Component.translatable(K + "credit"),
                Component.literal(UuFormat.eu(credit) + " EU ×" + mio_icif_matter_elc.AMPLIFIER_MULTIPLIER), SiGuiTheme.WARN);
        else drawFitted(g, font, Component.translatable(K + "credit.none"), left, ty + 2 * LINE, w, SiGuiTheme.DIM, false);
        long in = menu.input.get(), gain = gain();
        Component rate = in <= 0 ? Component.literal("—")
            : Component.translatable(K + "rate", UuFormat.eu(in), MinerReadout.time((int) Math.min(Integer.MAX_VALUE,
                (Math.max(0, unit() - Math.min(menu.work.get(), unit())) + gain - 1) / Math.max(1, gain) / 20 + 1)));
        row(g, left, ty + 3 * LINE, w, Component.translatable(K + "input"), rate, in > 0 ? SiGuiTheme.INK : SiGuiTheme.DIM);
    }

    private void row(GuiGraphics g, int x, int y, int w, Component label, Component value, int ink) {
        int rw = Math.min(font.width(value), w * 2 / 3);
        drawFitted(g, font, label, x, y, w - rw - 4, SiGuiTheme.DIM, false);
        drawFitted(g, font, value, x + w - rw, y, rw, ink, false);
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
        if (in(mouseX, mouseY, TANK_X, TANK_Y, TANK_W, TANK_H)) {
            tip.add(mio_icif_fluids.UUMATTER.get().getFluidType().getDescription().getVisualOrderText());
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d mB", menu.fluid.amount(), menu.fluid.capacity())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        } else if (in(mouseX, mouseY, GAUGE_X - 2, GAUGE_Y - 2, GAUGE_W + 4, GAUGE_H + 4)) {
            tip.add(Component.translatable(K + "credit").append(": " + String.format(Locale.ROOT, "%,d EU", menu.credit.get())).getVisualOrderText());
            tip.addAll(font.split(Component.translatable(K + "credit.hint", mio_icif_matter_elc.AMPLIFIER_MULTIPLIER).withStyle(ChatFormatting.GRAY), 200));
        } else if (in(mouseX, mouseY, CHAMBER_X, LAMP_Y - 1, 32, 6)) {
            for (String lamp : new String[]{"power", "running", "amplifying", "alert"})
                tip.addAll(font.split(Component.translatable(K + "lamp." + lamp), 220));
        } else if (in(mouseX, mouseY, CHAMBER_X, CHAMBER_Y, CHAMBER_W, CHAMBER_H)) {
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d EU", Math.min(menu.work.get(), unit()), unit())).getVisualOrderText());
            tip.addAll(font.split(Component.translatable(K + "chamber.hint", Quantity.exact(unit())).withStyle(ChatFormatting.GRAY), 220));
        } else if (in(mouseX, mouseY, BOLT_X - 1, BOLT_Y - 1, 11, 15)) {
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d EU", menu.stored.get())).getVisualOrderText());
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }
}
