// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.menu.generator.NuclearReactorGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.Locale;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.21: the reactor's control room (generator mode): the 9 x 6 grid with the three hottest parts outlined; an
 * annunciator panel (redstone, heat high, trip, rising, columns, output), the SCRAM button, the trip setpoint and reset,
 * the feed rate; the output and the heat balance of the last cycle with the time to the setpoint; the hull record of the
 * last 60 cycles with the setpoint beside the inventory. 0.1.11.446: 316 x 240 (was 300 x 284: the title and the hotbar
 * were off the screen in a small window, and at the automatic GUI scale of a 1080p screen).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ReactorControlScreen extends mio_icif_screen<NuclearReactorGeneratorMenu> {
    private static final String K = "gui.mio_icif.reactor.control.";
    private static final int GX = NuclearReactorGeneratorMenu.REACTOR_SLOTS_X, GY = NuclearReactorGeneratorMenu.REACTOR_SLOTS_Y;
    private static final int PX = 184, PW = 124, RX = 238, RY = 160, RW = 68, RH = 74;
    // buttons: {x, y, w, h, event}
    // 0.1.11.147 (calm layout): the lamps above, then SCRAM, the trip setpoint, reset and the feed, each row wide enough
    // for the vanilla font
    private static final int[][] BUTTONS = {
        {PX + 2, 54, 120, 18, 10},     // SCRAM
        {PX + 2, 77, 11, 11, 12}, {PX + 111, 77, 11, 11, 13},      // setpoint - +
        {PX + 2, 92, 120, 12, 11},    // reset
        {PX + 76, 109, 11, 11, 0}, {PX + 89, 109, 11, 11, 1}, {PX + 102, 109, 20, 11, 2},   // feed - + 1x
    };
    private static final int LAMP_Y = 17, LEFT = 13, HEAD_Y = 125, LINE1_Y = 141, LINE2_Y = 150;   // the last line clear of the inventory (y 160)
    /** One press on the trip setpoint, in percent. */
    static final int SETPOINT_STEP = 5;
    private static final String[] BUTTON_TEXT = {"SCRAM", "−", "+", null, "−", "+", "1x"};

    /** 0.1.11.76: the config card controls, left of the player inventory (the card slot is at the menu's CARD_SLOT_X/Y). */
    private static final int CARD_Y = NuclearReactorGeneratorMenu.CARD_SLOT_Y + 23;
    private final ReactorCardPanel card;

    public ReactorControlScreen(NuclearReactorGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 316;
        this.imageHeight = 240;
        this.card = new ReactorCardPanel(menu, new int[][] {{10, CARD_Y}, {28, CARD_Y}, {46, CARD_Y}}, 0xA0A8ACB1);
    }

    private static String f(String p, Object... a) { return String.format(Locale.ROOT, p, a); }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // 0.1.11.24: one batch (each fill and text otherwise flushed on its own: ~115 draw calls a frame here, ~450 in
        // the control room). Only fills, quads and text are drawn here; a blit (immediate) must sit inside a scissor,
        // which flushes the batch first (PumpCrossSection).
        g.drawManaged(() -> {
            int x = leftPos, y = topPos;
            float u = WindRoseView.u();
            VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
            for (Slot slot : menu.slots) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
            int columns = menu.columns.get();
            for (int row = 0; row < 6; row++)
                for (int col = columns; col < 9; col++) {
                    int sx = x + GX + col * 18, sy = y + GY + row * 18;
                    g.fill(sx, sy, sx + 16, sy + 16, 0x90585D63);
                    FcsDraw.line(g, sx + 3, sy + 3, sx + 13, sy + 13, 1, 0xFFEEF0F1);
                    FcsDraw.line(g, sx + 13, sy + 3, sx + 3, sy + 13, 1, 0xFFEEF0F1);
                }
            // the hottest parts
            for (int k = 0; k < 3; k++) {
                int slot = menu.hottest.get(k), share = menu.hottestShare.get(k);
                if (slot < 0 || share <= 0) continue;
                int sx = x + GX + slot % 9 * 18 - 1, sy = y + GY + slot / 9 * 18 - 1;
                int c = share >= 800 ? SiGuiTheme.BAD : share >= 500 ? 0xFFD9A32B : 0xFF4F9A6A;
                g.fill(sx, sy, sx + 18, sy + 1, c); g.fill(sx, sy + 17, sx + 18, sy + 18, c);
                g.fill(sx, sy, sx + 1, sy + 18, c); g.fill(sx + 17, sy, sx + 18, sy + 18, c);
            }
            drawPanel(g, x, y, u, mouseX, mouseY);
            drawRecord(g, x, y, u);
            drawLines(g, x, y, u);
            card.drawButtons(g, x, y, mouseX, mouseY);
        });
        card.drawGhosts(g, leftPos, topPos);   // items: outside the managed batch
    }

    private double hullShare() { return menu.maxHeat.get() > 0 ? menu.heat.get() / (double) menu.maxHeat.get() : 0; }

    private void drawPanel(GuiGraphics g, int x, int y, float u, int mouseX, int mouseY) {
        int status = menu.status.get();
        boolean tripped = menu.tripped.on(), blink = (System.currentTimeMillis() / 400) % 2 == 0;
        Object[][] lamps = {
            {"lamp.redstone", status != mio_icif_nuclear_reactor_generator.STATUS_OFF && !tripped, SiGuiTheme.GOOD},
            {"lamp.heat", hullShare() >= 0.5, SiGuiTheme.WARN},
            {"lamp.trip", tripped, blink ? SiGuiTheme.BAD : 0xFF7A2A22},
            {"lamp.rising", menu.hullChange.get() > 0, SiGuiTheme.WARN},
            {"lamp.columns", menu.columns.get() >= 9, SiGuiTheme.GOOD},
            {"lamp.output", menu.output.get() > 0, SiGuiTheme.GOOD}};
        for (int i = 0; i < lamps.length; i++) {   // a lamp and its name, three to a column
            int lx = x + PX + 2 + i / 3 * 62, ly = y + LAMP_Y + i % 3 * 12;
            boolean on = (boolean) lamps[i][1];
            VanillaFrame.inset(g, lx, ly, 9, 9, on ? SiGuiTheme.lit((int) lamps[i][2]) : VanillaFrame.PANEL);
            drawFitted(g, font, Component.translatable(K + lamps[i][0]), lx + 12, ly + 1, 48, on ? SiGuiTheme.INK : SiGuiTheme.DIM, false);
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            int[] b = BUTTONS[i];
            int bx = x + b[0], by = y + b[1];
            boolean hover = mouseX >= bx && mouseX < bx + b[2] && mouseY >= by && mouseY < by + b[3];
            Component c = BUTTON_TEXT[i] != null ? Component.literal(BUTTON_TEXT[i]) : Component.translatable(K + "reset");
            if (b[4] == 10) SiButton.danger(g, bx, by, b[2], b[3], c, hover);
            else SiButton.draw(g, bx, by, b[2], b[3], c, false, hover, true);
        }
        int sp = menu.setpoint.get();
        Component spText = sp >= mio_icif_nuclear_reactor_generator.MAX_SETPOINT ? Component.translatable(K + "setpoint_off")
            : Component.translatable(K + "setpoint", sp + "%");
        g.drawString(font, spText, x + PX + PW / 2 - font.width(spText) / 2, y + 79, SiGuiTheme.INK, false);
        g.drawString(font, Component.translatable(K + "feed", Math.max(1, menu.feedRate.get())), x + PX + 2, y + 111, SiGuiTheme.INK, false);
    }

    private void drawRecord(GuiGraphics g, int x, int y, float u) {
        float rx = x + RX, ry = y + RY;
        g.fill((int) rx - 1, (int) ry - 1, (int) rx + RW + 1, (int) ry + RH + 1, 0xFFB8C0C2);
        g.fill((int) rx, (int) ry, (int) rx + RW, (int) ry + RH, 0xFFFBFCFC);
        int sp = menu.setpoint.get();
        if (sp < mio_icif_nuclear_reactor_generator.MAX_SETPOINT) {
            float sy = ry + RH - RH * sp / 100F;
            WindRoseView.dashed(g, rx, sy, rx + RW, sy, SiGuiTheme.BAD);
        }
        int n = mio_icif_nuclear_reactor_generator.RECORD;
        int maxEu = 1;
        for (int i = 0; i < n; i++) maxEu = Math.max(maxEu, menu.euRecord.get(i));
        float px = 0, py = 0, qx = 0, qy = 0;
        for (int i = 0; i < n; i++) {
            float nx = rx + RW * i / (n - 1F);
            float hy = ry + RH - RH * Math.min(1000, menu.hullRecord.get(i)) / 1000F;
            float ey = ry + RH - RH * menu.euRecord.get(i) / (float) maxEu;
            if (i > 0) {
                FcsDraw.line(g, qx, qy, nx, ey, 0.8F, 0x804F9A6A);
                FcsDraw.line(g, px, py, nx, hy, 1.2F, 0xFFD9531E);
            }
            px = nx; py = hy; qx = nx; qy = ey;
        }
        // 0.1.11.147: the record's name is in its tooltip (the feed row took its place)
    }

    /**
     * 0.1.11.147: the output twice the font size under the record, the state beside it (a config card's result for a few
     * seconds after its button); then the hull and the last cycle's balance. A state too long for the row goes down
     * as the first line.
     */
    private void drawLines(GuiGraphics g, int x, int y, float u) {
        int heat = menu.heat.get(), max = menu.maxHeat.get(), sp = menu.setpoint.get();
        double share = hullShare();
        Component side;
        int sideColour;
        Component cardStatus = card.status();
        String key = mio_icif_nuclear_reactor_generator.statusKey(menu.status.get());
        if (cardStatus != null) { side = cardStatus; sideColour = card.statusBad() ? SiGuiTheme.BAD : SiGuiTheme.GOOD; }
        else if (key != null) { side = Component.translatable(key); sideColour = SiGuiTheme.BAD; }
        else { side = Component.translatable(K + (menu.output.get() > 0 ? "running" : "no_output")); sideColour = menu.output.get() > 0 ? SiGuiTheme.GOOD : SiGuiTheme.DIM; }
        int left = x + LEFT, right = x + 308;
        Component head = Component.literal(f("%,d EU/t", menu.output.get()));
        VanillaFrame.bigText(g, head, left, y + HEAD_Y, SiGuiTheme.INK);
        boolean below = 2 * font.width(head) + 8 + font.width(side) > right - left;
        if (!below) g.drawString(font, side, right - font.width(side), y + HEAD_Y + 4, sideColour, false);
        Component hull = Component.translatable(K + "line_hull", f("%,d", heat), f("%,d", max), Quantity.percent(share), Math.max(1, menu.feedRate.get()));
        long delta = menu.hullChange.get();
        long target = sp < mio_icif_nuclear_reactor_generator.MAX_SETPOINT ? (long) max * sp / 100 : max;
        Component eta = delta > 0 ? Component.translatable(K + "eta", Quantity.duration(Math.max(0, (target - heat) / delta))) : Component.translatable(K + "eta_none");
        MutableComponent balance = Component.translatable(K + "line_balance", f("%,d", menu.generated.get()), f("%,d", menu.emitted.get()),
            (delta >= 0 ? "+" : "") + f("%,d", delta)).append(" \u00B7 ").append(eta);
        if (menu.hottest.get(0) >= 0 && menu.hottestShare.get(0) > 0)
            balance.append(" \u00B7 ").append(Component.translatable(K + "hottest", menu.hottest.get(0) / 9 + 1, menu.hottest.get(0) % 9 + 1, Math.round(menu.hottestShare.get(0) / 10.0) + "%"));
        if (below) {
            CutText.draw(g, font, side, left, y + LINE1_Y, right - left, sideColour);
            CutText.draw(g, font, hull, left, y + LINE2_Y, right - left, ReadoutPanel.TEXT);
        } else {
            CutText.draw(g, font, hull, left, y + LINE1_Y, right - left, ReadoutPanel.TEXT);
            CutText.draw(g, font, balance, left, y + LINE2_Y, right - left, ReadoutPanel.MUTED);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 8, 5, VanillaFrame.TITLE, false);
        // 0.1.11.76: the card section's label, centred over the card slot
        Component label = Component.translatable("gui.mio_icif.reactor_card.label");
        int cx = NuclearReactorGeneratorMenu.CARD_SLOT_X + 8, w = Math.min(56, this.font.width(label));
        drawFitted(g, this.font, label, cx - w / 2, NuclearReactorGeneratorMenu.CARD_SLOT_Y - 12, 56, SiGuiTheme.DIM, false);
        card.drawMismatches(g);
    }

    @Override
    protected void renderCustomTooltips(GuiGraphics g, int mouseX, int mouseY) {
        List<Component> lines = card.tooltip(leftPos, topPos, mouseX, mouseY, hoveredSlot);
        if (lines != null) g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        return card.withMismatch(super.getTooltipFromContainerItem(stack), hoveredSlot);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (rx >= PX && rx < PX + PW && ry >= LAMP_Y && ry < 122 && hoveredSlot == null)
            g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip_scram1"), Component.translatable(K + "tip_scram2"),
                Component.translatable(K + "tip_scram3")), mouseX, mouseY);
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the record chart's legend, hidden for now (the SCRAM panel keeps its control help)
        // else if (rx >= RX && rx < RX + RW && ry >= RY && ry < RY + RH)
        //     g.renderComponentTooltip(this.font, List.of(Component.translatable(K + "tip_record1"), Component.translatable(K + "tip_record2")), mouseX, mouseY);
    }

    @Override
    protected void init() {
        super.init();
        dial(PX + 2, 77, 120, 11, NuclearReactorGeneratorMenu.SETPOINT, SETPOINT_STEP, () -> true);
        dial(PX + 2, 109, 99, 11, NuclearReactorGeneratorMenu.FEED, 1, () -> true);
    }

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        out.add(BUTTONS);
        card.spots(out);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (card.mouseClicked(leftPos, topPos, mouseX, mouseY, button)) return true;   // 0.1.11.76
        if (button == 0 && this.minecraft != null && this.minecraft.gameMode != null) {
            for (int[] b : BUTTONS) {
                if (mouseX >= leftPos + b[0] && mouseX < leftPos + b[0] + b[2] && mouseY >= topPos + b[1] && mouseY < topPos + b[1] + b[3]) {
                    UiSound.play(b[4] == 11 || b[4] == 2 ? mio_icif_sounds.UI_RESET : mio_icif_sounds.UI_CLICK);
                    switch (b[4]) {
                        case 0 -> step(NuclearReactorGeneratorMenu.FEED, -Steps.factor());
                        case 1 -> step(NuclearReactorGeneratorMenu.FEED, Steps.factor());
                        case 12 -> step(NuclearReactorGeneratorMenu.SETPOINT, -SETPOINT_STEP * Steps.factor());
                        case 13 -> step(NuclearReactorGeneratorMenu.SETPOINT, SETPOINT_STEP * Steps.factor());
                        default -> press(b[4]);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 0.1.11.147: the calm layout (no lamp or upgrade hint, window text in the vanilla font). */
    @Override
    protected boolean calmChrome() { return true; }
}
