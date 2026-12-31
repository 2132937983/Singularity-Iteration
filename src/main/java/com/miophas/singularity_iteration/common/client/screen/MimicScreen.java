// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.generator.GeneratorMenu;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.Locale;

/**
 * Base of the windows of the machines that make power, heat, steam and motion. 0.1.11.455: the machine stands in its room
 * ({@link Bay}) and is drawn at work ({@code PowerRigs}); the menu's slots stay where they have always been.
 *
 * <p>The three levels of reading: the output in large figures with the state beside it; the power meter (what it sends of what it can
 * make) and the machine's own lines, the time that the fuel lasts last; the tooltip of the meter with every figure. The bar of the
 * store closes the window, the player inventory is at (8, 162).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
abstract class MimicScreen<T extends AbstractContainerMenu> extends mio_icif_screen<T> {

    protected static final int W = 176, H = 244, ROOM_X = 4, ROOM_Y = 15, ROOM_W = 168, STRIP_Y = 145, TEXT_X = 8, TEXT_W = 160;
    private final Motion motion = new Motion();
    private long lastNanos;
    private double meter = -1;
    private List<Component> cutLines = List.of();

    MimicScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    // ---- what a machine says ------------------------------------------------------------------------------------------------

    /** The room it stands in, and its height (64: to the readouts). */
    protected Bay.Era era() { return Bay.Era.PLANT; }
    protected int roomHeight() { return 64; }

    /** Draws the machine in panel coordinates, one cell a GUI pixel; the slot frames are drawn over it. */
    protected abstract void machine(Rig r, Motion m);

    /** Charts, controls and labels on the machine, in panel coordinates (the canvas of the machine is open). */
    protected void instruments(GuiGraphics g) { }

    /** The headline and the lines ({@link #headline}, {@link #line}). */
    protected abstract void readings();

    /** The bar under the readouts, at the window's corner {@code x} and row {@code y}. */
    protected abstract void drawStrip(GuiGraphics g, int x, int y);

    /** Whether it works now. */
    protected abstract boolean working();

    /** How hard, 0..1 of its full power: the speed of its wheels. The server's figure unless the machine makes no EU. */
    protected double load() {
        RunReport run = runReport();
        return run == null ? 1 : RunPanel.share(run);
    }

    /** The figures of the meter ("420 / 1,000 KU/t") of a machine that makes no EU, or null for no meter. */
    protected @Nullable Component meterText() { return null; }

    // ---- drawing --------------------------------------------------------------------------------------------------------------

    private int readY() { return ROOM_Y + roomHeight() + 1; }
    private int meterY() { return readY() + 22; }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        RunReport run = runReport();
        boolean on = working();
        double load = on ? Math.clamp(load(), 0, 1) : 0;
        motion.step(dt, on, load, 0, run == null ? 0 : run.momentum(), false);
        motion.limited = on && run != null && run.limited();
        // the wheels go by the speed of the machine, the meter by the figures beside it
        double shown = !on ? 0 : run == null ? load : RunPanel.share(run);
        meter = meter < 0 ? shown : meter + (shown - meter) * Math.min(1, dt * 6);
        // 0.1.11.24: one batch (each fill and text otherwise flushed on its own). Only fills, quads and text are drawn here.
        g.drawManaged(() -> {
            int x = leftPos, y = topPos;
            VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            var canvas = Bay.canvas(era(), ROOM_X, ROOM_Y, ROOM_W, roomHeight(), motion.drive);
            machine(new Rig(canvas), motion);
            FcsDraw.beginPixels(canvas);
            try {
                instruments(g);
            } finally {
                FcsDraw.endPixels(g);
            }
            g.pose().popPose();
            for (Slot slot : menu.slots) {   // the slots on the machine
                if (slot.x < 0 || slot.x > imageWidth) continue;   // docked upgrade slots draw their own frames
                VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
            }
            Component figures = run != null ? RunPanel.figures(run) : meterText();
            ReadoutPanel.begin();
            readings();
            if (run != null) {
                Component left = RunPanel.line(run, font, TEXT_W);
                if (left != null) ReadoutPanel.add(ReadoutPanel.LAST, left, SiGuiTheme.DIM);
            }
            cutLines = ReadoutPanel.tight(g, x + TEXT_X, y + readY(), TEXT_W, STRIP_Y - 3 - readY(), figures == null ? 0 : 11);
            if (figures != null) RunPanel.meter(g, font, x + TEXT_X, y + meterY(), TEXT_W, meter, motion.warm, figures, motion.limited);
            drawStrip(g, x, y + STRIP_Y);
        });
    }

    /** Reading line {@code n} under the meter, by its number. */
    protected static void line(int n, Component c, int rgb) { ReadoutPanel.add(n, c, rgb); }

    /** A labelled bar under the readouts: {@code share} with a right-hand text (0.1.11.121: vanilla font, furnace bar). */
    protected int[] bar(GuiGraphics g, int x, int sy, Component label, double share, Component right) {
        return VanillaFrame.labelledBar(g, x + TEXT_X, sy, TEXT_W, label, Math.min(1, share), right);
    }

    /** 0.1.11.181: a label in the drawing (vanilla font, over the pixels). */
    protected static void label(GuiGraphics g, Component c, float x, float y, int rgb) {
        PumpCrossSection.text(g, c, x, y, rgb, 1F);
    }

    /** 0.1.11.455: a figure on a small dark name plate centred on {@code cx}, for what the machine itself shows. */
    protected static void plate(GuiGraphics g, Component c, int cx, int y, int rgb) {
        int half = Math.round(PumpCrossSection.width(c, 1F) / 2) + 3;
        FcsDraw.fill(g, cx - half, y - 1, cx + half, y + 9, 0xFF15191D);
        FcsDraw.fill(g, cx - half, y + 8, cx + half, y + 9, 0xFF4A5157);
        centred(g, c, cx, y, rgb);
    }

    /** 0.1.11.181: a label centred on {@code cx}. */
    protected static void centred(GuiGraphics g, Component c, float cx, float y, int rgb) {
        PumpCrossSection.text(g, c, cx - PumpCrossSection.width(c, 1F) / 2, y, rgb, 1F);
    }

    /** Every figure over the meter; the lines in full over the readouts when one did not fit. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot != null || rx < TEXT_X || rx >= TEXT_X + TEXT_W || ry < readY() || ry >= STRIP_Y - 3) return;
        RunReport run = runReport();
        List<Component> tip = new ArrayList<>(cutLines);
        if (run != null && ry >= meterY() - 1 && ry < meterY() + RunPanel.H + 1) tip = RunPanel.details(run, runLimit(run));
        if (!tip.isEmpty()) g.renderComponentTooltip(this.font, tip, mouseX, mouseY);
    }

    protected static String f(String pattern, Object... args) { return String.format(Locale.ROOT, pattern, args); }

    /** 0.1.11.183: "stored / capacity EU" for the bar: in full below ten million, else three figures in k, M, G... */
    protected static Component stored(long e, long cap) {
        return Component.literal(compact(e) + " / " + compact(cap) + " EU");
    }

    /** The EU a generator has stored, as the bar under the readouts. */
    protected void energyBar(GuiGraphics g, int x, int sy, String label, GeneratorMenu<?> menu) {
        long e = menu.energy.get(), cap = Math.max(1, menu.maxEnergy.get());
        bar(g, x, sy, Component.translatable(label), e / (double) cap, stored(e, cap));
    }

    protected static String compact(long v) {
        return Quantity.compact(v, 10_000_000L);
    }

    /** 0.1.11.144: the calm chrome (title on the left, no lamp or upgrade hint). */
    @Override
    protected boolean calmChrome() { return true; }
}
