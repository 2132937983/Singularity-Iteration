// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.wiring.SubstationMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.477: a substation. Above, its bus cut open: two copper bars with the capacitors between them, filled as far as the bus
 * is; below, a row for the line of each cabinet: which way its energy goes, its voltage, how much, how important it is and its
 * switch. The cabinet whose window this is has a white frame.
 */
@OnlyIn(Dist.CLIENT)
public class SubstationScreen extends mio_icif_screen<SubstationMenu> {
    private static final String K = "gui.mio_icif.substation.";
    private static final int W = 176, CH_X = 9, CH_Y = 17, CH_W = 158, CH_H = 44, READ_Y = 66, ROWS = 6, ROW_X = 7, ROW_Y = 95, ROW_W = 162, ROW_H = 16;
    private static final int KEY_X = 97, KEY_W = 40, SWITCH_X = 139, SWITCH_W = 22, CHARGE = 0xFF8FD0F0, TO_LINE = 0xFFF2C14E, FROM_LINE = 0xFF8FE06A;
    private static final String[] RIGHT = {"##.....", "####...", "######.", "#######", "######.", "####...", "##....."},
        LEFT = {".....##", "...####", ".######", "#######", ".######", "...####", ".....##"};

    private final SiButton[] priorities = new SiButton[ROWS], switches = new SiButton[ROWS];
    private int first;

    public SubstationScreen(SubstationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = W;
        imageHeight = ROW_Y + ROWS * ROW_H + 8;
    }

    @Override
    protected boolean calmChrome() { return true; }

    private int shown() { return Math.min(ROWS, menu.count.get() - first); }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < ROWS; i++) {
            int at = i, y = topPos + ROW_Y + i * ROW_H + 2;
            priorities[i] = addRenderableWidget(SiButton.choice(leftPos + ROW_X + KEY_X, y, KEY_W, 12, Component.empty(), by -> step(SubstationMenu.PRIORITY + first + at, by)));
            priorities[i].setTooltip(Tooltip.create(Component.translatable(K + "priority.hint").append("\n").append(Steps.choiceHint())));
            switches[i] = addRenderableWidget(new SiButton(leftPos + ROW_X + SWITCH_X, y, SWITCH_W, 12, Component.empty(), b -> step(SubstationMenu.SWITCH + first + at, 1)).sound(mio_icif_sounds.UI_TOGGLE));
            switches[i].setTooltip(Tooltip.create(Component.translatable(K + "switch.hint")));
        }
        keys();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        keys();
    }

    /** The keys follow the rows. */
    private void keys() {
        first = Math.clamp(first, 0, Math.max(0, menu.count.get() - ROWS));
        for (int i = 0; i < ROWS; i++) {
            priorities[i].visible = switches[i].visible = i < shown();
            if (i >= shown()) continue;
            var row = menu.row(first + i);
            priorities[i].setMessage(Component.translatable("gui.mio_icif.grid_panel.priority." + row.priority()));
            switches[i].setMessage(Component.translatable(K + (row.off() ? "off" : "on")));
            switches[i].selected(false);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (menu.count.get() <= ROWS || scrollY == 0) return false;
        first -= (int) Math.signum(scrollY);
        keys();
        return true;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        MachineArt.iron(g, x + CH_X - 2, y + CH_Y - 2, CH_W + 4, CH_H + 4);
        long in = 0, out = 0;
        for (int i = 0; i < menu.count.get(); i++) {
            int flow = menu.row(i).flow();
            if (flow > 0) out += flow; else in -= flow;
        }
        g.enableScissor(x + CH_X, y + CH_Y, x + CH_X + CH_W, y + CH_Y + CH_H);
        bus(g, x + CH_X, y + CH_Y, in > 0, out > 0, UuMachineArt.time(partialTick));
        g.disableScissor();
        readouts(g, x, y, Math.max(in, out));
        for (int i = 0; i < ROWS; i++) row(g, x + ROW_X, y + ROW_Y + i * ROW_H, i < shown() ? menu.row(first + i) : null);
        if (menu.count.get() > ROWS) {
            int h = ROWS * ROW_H, bar = h * ROWS / menu.count.get(), top = y + ROW_Y + (h - bar) * first / (menu.count.get() - ROWS);
            g.fill(x + W - 6, y + ROW_Y, x + W - 4, y + ROW_Y + h, VanillaFrame.SLOT);
            g.fill(x + W - 6, top, x + W - 4, top + bar, VanillaFrame.SHADOW);
        }
    }

    private static void copper(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 5, 0xFF7A3E22);
        g.fill(x, y, x + w, y + 4, 0xFFB8683C);
        g.fill(x, y, x + w, y + 1, 0xFFE2A070);
    }

    /** The bars, and a capacitor every 17 pixels; what moves along a bar is what goes through the station. */
    private void bus(GuiGraphics g, int x, int y, boolean in, boolean out, double time) {
        g.fill(x, y, x + CH_W, y + CH_H, 0xFF262B31);
        for (int i = 0; i < CH_W; i += 8) g.fill(x + i, y, x + i + 1, y + CH_H, 0xFF2D333A);
        for (int j = 0; j < CH_H; j += 8) g.fill(x, y + j, x + CH_W, y + j + 1, 0xFF2D333A);
        copper(g, x, y + 4, CH_W);
        copper(g, x, y + CH_H - 9, CH_W);
        double part = menu.level.get() / 1000.0;
        int top = y + 13, h = CH_H - 26, lit = (int) Math.round((h - 4) * part);
        for (int i = 0; i < 9; i++) {
            int cx = x + 6 + i * 17;
            for (int post = 2; post <= 7; post += 5) {
                g.fill(cx + post, y + 9, cx + post + 2, top, 0xFF9AA3AD);
                g.fill(cx + post, top + h, cx + post + 2, y + CH_H - 9, 0xFF6E7680);
            }
            g.fill(cx, top, cx + 11, top + h, 0xFF8D969F);
            g.fill(cx, top, cx + 3, top + h, 0xFFC9D0D6);
            g.fill(cx + 9, top, cx + 11, top + h, 0xFF5B636C);
            g.fill(cx + 3, top + 2, cx + 8, top + h - 2, 0xFF1B2026);
            g.fill(cx + 3, top + h - 2 - lit, cx + 8, top + h - 2, CHARGE);
            if (lit > 0) g.fill(cx + 3, top + h - 2 - lit, cx + 8, top + h - 1 - lit, 0xFFFFFFFF);
        }
        // the two marks of the rule: below the first it asks every line, above the second it has something left
        for (int mark : new int[] {HubRule.LOW, HubRule.HIGH}) {
            int my = top + h - 2 - (int) Math.round((h - 4) * mark / 100.0);
            g.fill(x, my, x + 4, my + 1, 0xFFE8EDF2);
            g.fill(x + CH_W - 4, my, x + CH_W, my + 1, 0xFFE8EDF2);
        }
        if (in || out) for (int i = 0; i < 8; i++) {
            int at = (int) ((time * .8 + i / 8.0) % 1 * CH_W);
            g.fill(x + at, y + 5, x + at + 4, y + 7, 0xFFFFF3D0);
            g.fill(x + CH_W - 4 - at, y + CH_H - 8, x + CH_W - at, y + CH_H - 6, 0xFFFFF3D0);
        }
    }

    private void readouts(GuiGraphics g, int x, int y, long flow) {
        double part = menu.level.get() / 1000.0;
        g.pose().pushPose();
        g.pose().translate(x + 8, y + READ_Y, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawString(font, Quantity.percent(part), 0, 0, SiGuiTheme.INK, false);
        g.pose().popPose();
        boolean low = flow > 0 && part * 100 < HubRule.LOW;
        Component state = Component.translatable(K + (menu.count.get() < 2 ? "state.alone" : low ? "state.low" : flow > 0 ? "state.busy" : "state.idle"));
        drawFittedRight(g, font, state, x + 168, y + READ_Y + 5, 96, menu.count.get() < 2 || low ? SiGuiTheme.WARN : flow > 0 ? SiGuiTheme.GOOD : SiGuiTheme.DIM, false);
        drawFitted(g, font, Component.translatable(K + "bus", Quantity.compact(menu.stored.get()), Quantity.compact(flow)), x + 8, y + READ_Y + 18, 160, SiGuiTheme.DIM, false);
    }

    private void row(GuiGraphics g, int x, int y, SubstationMenu.Row row) {
        VanillaFrame.inset(g, x, y, ROW_W, ROW_H, row == null ? VanillaFrame.PANEL : VanillaFrame.WELL);
        if (row == null) return;
        if (row.self()) {
            g.fill(x + 1, y + 1, x + 3, y + ROW_H - 1, SiGuiTheme.ACCENT);
        }
        int flow = row.flow();
        if (row.open() && flow != 0) SiButton.picture(g, x + 6, y + 4, flow > 0 ? RIGHT : LEFT, flow > 0 ? SiGuiTheme.WARN : SiGuiTheme.GOOD);
        else g.fill(x + 8, y + 7, x + 11, y + 9, row.open() ? SiGuiTheme.LED_OFF : SiGuiTheme.BAD);
        if (!row.open()) {
            drawFitted(g, font, Component.translatable(K + (row.off() ? "line.off" : row.signal() ? "line.signal" : "line.none")), x + 16, y + 4, KEY_X - 19, SiGuiTheme.DIM, false);
            return;
        }
        drawFitted(g, font, Component.literal(NetworkWalker.tierName(row.packet())), x + 17, y + 4, 21, SiGuiTheme.INK, false);
        drawFitted(g, font, flow == 0 ? Component.translatable(K + "line.idle") : Component.literal(Quantity.compact(Math.abs((long) flow)) + " EU/t"), x + 40, y + 4, KEY_X - 43, flow == 0 ? SiGuiTheme.DIM : SiGuiTheme.INK, false);
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int rx = mx - leftPos, ry = my - topPos;
        return rx >= x && rx < x + w && ry >= y && ry < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        List<FormattedCharSequence> tip = new ArrayList<>();
        if (in(mouseX, mouseY, CH_X, CH_Y, CH_W, CH_H) || in(mouseX, mouseY, 8, READ_Y, 60, 16)) tip.addAll(font.split(Component.translatable(K + "bus.hint", HubRule.LOW, HubRule.HIGH), 220));
        for (int i = 0; i < shown(); i++) if (in(mouseX, mouseY, ROW_X, ROW_Y + i * ROW_H, KEY_X - 1, ROW_H)) {
            var row = menu.row(first + i);
            var at = menu.boundBlockEntity();
            Component front = Component.translatable("gui.mio_icif.side." + row.front().getSerializedName());
            if (row.self()) tip.add(Component.translatable(K + "here", front).getVisualOrderText());
            else if (at != null) {
                var pos = at.getBlockPos().offset(row.offset());
                tip.add(Component.translatable(K + "at", pos.getX(), pos.getY(), pos.getZ(), front).getVisualOrderText());
            }
            if (!row.connected()) tip.addAll(font.split(Component.translatable(K + "line.none.hint"), 220));
            else {
                tip.add(Component.translatable(K + (row.flow() > 0 ? "gives" : row.flow() < 0 ? "takes" : "rests"), Quantity.exact(Math.abs((long) row.flow()))).getVisualOrderText());
                tip.add(Component.translatable(K + "packet", Quantity.exact(row.packet()), row.modules(), HubRule.MODULES).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }
}
