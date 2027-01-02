package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.storage.BatBoxMenu;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;

/**
 * The screen of every battery box (BatBox to EESU and their charge pads). 0.1.11.268: the machine chamber with the bank map,
 * 176 x 244. Above, the box's side with its meter stripes lit by the bank's charge, the input coming in from the left and
 * packets going out of the output face to the right; the bank's stored energy, its state and what went in and out last tick;
 * below, the bank from above (each column lit by its charge, stacked boxes counted), its size and packets; the charge slots
 * and the armour slots in one row.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_bat_box extends mio_icif_screen<BatBoxMenu> {
    private static final String K = "gui.mio_icif.battery.";
    private static final int REDSTONE_BUTTON_X = 152, REDSTONE_BUTTON_Y = 4;
    private static final int CH_X = 9, CH_Y = 17, CH_W = 158, CH_H = 54, BOX = 48;
    private static final int READ_Y = 76, MAP_X = 7, MAP_Y = 104, MAP_W = 62, MAP_H = 32, INFO_X = 71, INFO_W = 98;
    private static final String[] TIERS = {"bat_box", "cesu", "mfe", "mfsu", "lesu", "eesu", "flywheel", "smes"};
    /** 0.1.11.456: one picture for each tier (tools/forge/designs/storage.py): a side of the empty box, of the full one, its outlet. */
    private static final int ART = 32;
    private static final int[] COLOURS = {0xFFC98D4A, 0xFFE86A1A, 0xFFF2C12E, 0xFF3FD8E8, 0xFF9AA3AD, 0xFFA54CFF, 0xFFE8524A, 0xFFA470FF};

    private boolean isRedstoneButtonPressed = false;

    public mio_icif_gui_bat_box(BatBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = BatBoxMenu.GUI_WIDTH;
        this.imageHeight = BatBoxMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    private int tier() { int t = menu.tier.get(); return t >= 0 && t < TIERS.length ? t : 3; }

    private int colour() { return menu.tier.get() >= 0 && menu.tier.get() < COLOURS.length ? COLOURS[menu.tier.get()] : 0xFF9AA3AD; }

    private double share() { return menu.maxEnergy.get() > 0 ? Math.min(1, menu.energy.get() / (double) menu.maxEnergy.get()) : 0; }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0 && slot.x < imageWidth) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        drawRedstoneButton(g, x + REDSTONE_BUTTON_X, y + REDSTONE_BUTTON_Y, isRedstoneButtonPressed);
        MachineArt.iron(g, x + CH_X - 2, y + CH_Y - 2, CH_W + 4, CH_H + 4);
        g.enableScissor(x + CH_X, y + CH_Y, x + CH_X + CH_W, y + CH_Y + CH_H);
        chamber(g, x, y, time);
        g.disableScissor();
        readouts(g, x, y);
        map(g, x + MAP_X, y + MAP_Y, time);
        info(g, x + INFO_X, y + MAP_Y);
    }

    /** The box's side as the gauge, the input cable on the left, packets leaving the output face on the right. */
    private void chamber(GuiGraphics g, int x, int y, double time) {
        int cx = x + CH_X, cy = y + CH_Y;
        g.fill(cx, cy, cx + CH_W, cy + CH_H, 0xFF262B31);
        for (int i = 0; i < CH_W; i += 8) g.fill(cx + i, cy, cx + i + 1, cy + CH_H, 0xFF2D333A);
        for (int j = 0; j < CH_H; j += 8) g.fill(cx, cy + j, cx + CH_W, cy + j + 1, 0xFF2D333A);
        int bx = cx + 55, by = cy + 3, line = by + 24;
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/gui/storage/" + TIERS[tier()] + ".png");
        boolean bank = menu.bankSize.get() > 1;
        // the bank behind it
        if (bank) {
            for (int k = 1; k <= 2; k++) for (int sd = -1; sd <= 1; sd += 2) {
                int nx = sd < 0 ? bx - 26 * k : bx + BOX + 26 * k - 32;
                g.blit(tex, nx, by + 8, 32, 32, 0, 0, ART, ART, ART * 3, ART);
                g.fill(nx, by + 8, nx + 32, by + 40, 0xB8262B31);
            }
        }
        // the input cable
        boolean in = menu.bankIn.get() > 0, out = menu.bankOut.get() > 0;
        g.fill(cx, line - 1, bx, line + 3, 0xFF1B1F24);
        g.fill(cx, line, bx, line + 2, in ? 0xFF3B4F2E : 0xFF34383C);
        if (in) for (int i = 0; i < 4; i++) {
            int dx = cx + (int) (((time * 0.7 + i / 4.0) % 1) * (bx - cx - 3));
            g.fill(dx, line, dx + 3, line + 2, 0xFF8FE06A);
        }
        // the output cable, a dash for each packet
        int ox = bx + BOX;
        g.fill(ox, line - 1, cx + CH_W, line + 3, 0xFF1B1F24);
        g.fill(ox, line, cx + CH_W, line + 2, out ? 0xFF5A4A1E : 0xFF34383C);
        long packet = Math.max(1, menu.packetSize.get());
        int packets = out ? (int) Math.min(10, Math.max(1, Math.ceil(menu.bankOut.get() / (double) packet))) : 0;
        for (int i = 0; i < packets; i++) {
            int dx = ox + (int) (((time * 0.9 + i / (double) packets) % 1) * (cx + CH_W - ox - 3));
            g.fill(dx, line, dx + 3, line + 2, 0xFFF2C14E);
        }
        // the box's side; its cells light up from below with the charge
        g.blit(tex, bx, by, BOX, BOX, 0, 0, ART, ART, ART * 3, ART);
        // 0.1.11.458: where its cells stand in the picture: the bars of the crystal boxes over the whole side, the others in a window
        boolean bars = tier() == 3 || tier() == 5;
        int top = bars ? 3 : 10, bottom = bars ? 45 : 38, lit = (int) Math.round(share() * (bottom - top));
        if (lit > 0) {
            g.enableScissor(bx, by + bottom - lit, bx + BOX, by + bottom);
            g.blit(tex, bx, by, BOX, BOX, ART, 0, ART, ART, ART * 3, ART);
            g.disableScissor();
        }
        if (in && share() < 1) g.fill(bx + 6, by + bottom - lit, bx + BOX - 6, by + bottom - lit + 1, 0x99FFFFFF);
        // the output face, small, where the packets leave
        g.blit(tex, ox - 4, by + 30, 16, 16, ART * 2, 0, ART, ART, ART * 3, ART);
        // the lamps: input, output, output shut by redstone
        int lx = cx + CH_W - 22, ly = cy + 4;
        UuMachineArt.lamp(g, lx, ly, 0xFF8FE06A, in);
        UuMachineArt.lamp(g, lx + 7, ly, 0xFFF2C14E, out);
        UuMachineArt.lamp(g, lx + 14, ly, 0xFFF0552F, !menu.outputOn.on() && ((int) (time * 3)) % 2 == 0);
    }

    private void readouts(GuiGraphics g, int x, int y) {
        Component energy = Component.literal(compact(menu.energy.get()) + " EU");
        g.pose().pushPose();
        g.pose().translate(x + 8, y + READ_Y, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawString(font, energy, 0, 0, SiGuiTheme.INK, false);
        g.pose().popPose();
        String key = share() >= 1 ? "state.full" : menu.bankIn.get() > menu.bankOut.get() ? "state.charging" : menu.bankOut.get() > 0 ? "state.discharging" : "state.idle";
        int ink = share() >= 1 ? SiGuiTheme.WARN : key.equals("state.idle") ? SiGuiTheme.DIM : SiGuiTheme.GOOD;
        Component state = Component.translatable(K + key);
        int sw = Math.min(font.width(state), 50);
        drawFitted(g, font, state, x + 168 - sw, y + READ_Y + 5, sw, ink, false);
        drawFitted(g, font, Component.translatable(K + "io", compact(menu.bankIn.get()), compact(menu.bankOut.get())), x + 8, y + READ_Y + 18, 160, SiGuiTheme.DIM, false);
    }

    /** The bank from above, north up: each column lit by its charge, stacked boxes counted, this box framed in white. */
    private void map(GuiGraphics g, int x, int y, double time) {
        VanillaFrame.inset(g, x, y, MAP_W, MAP_H, 0xFF16191D);
        int mw = AbstractEnergyStorageBlockEntity.MAP_W, mh = AbstractEnergyStorageBlockEntity.MAP_H;
        int minX = mw, minZ = mh, maxX = -1, maxZ = -1;
        for (int j = 0; j < mh; j++) for (int i = 0; i < mw; i++) {
            if (menu.fill(i, j) == 0) continue;
            minX = Math.min(minX, i); maxX = Math.max(maxX, i); minZ = Math.min(minZ, j); maxZ = Math.max(maxZ, j);
        }
        if (maxX < 0) return;
        int cw = maxX - minX + 1, ch = maxZ - minZ + 1, cell = Math.max(3, Math.min(11, Math.min((MAP_W - 6) / cw, (MAP_H - 6) / ch)));
        int ox = x + 1 + (MAP_W - 2 - cw * cell) / 2, oy = y + 1 + (MAP_H - 2 - ch * cell) / 2;
        int self = menu.map.get(0), selfX = self % mw, selfZ = self / mw, colour = colour();
        for (int j = minZ; j <= maxZ; j++) for (int i = minX; i <= maxX; i++) {
            if (menu.fill(i, j) == 0 || cell <= 4) continue;
            int px = ox + (i - minX) * cell, py = oy + (j - minZ) * cell;
            if (menu.fill(i + 1, j) != 0) g.fill(px + cell - 2, py + cell / 2 - 1, px + cell + 2, py + cell / 2 + 1, 0xFF4A525C);
            if (menu.fill(i, j + 1) != 0) g.fill(px + cell / 2 - 1, py + cell - 2, px + cell / 2 + 1, py + cell + 2, 0xFF4A525C);
        }
        for (int j = minZ; j <= maxZ; j++) for (int i = minX; i <= maxX; i++) {
            int fill = menu.fill(i, j);
            if (fill == 0) continue;
            int px = ox + (i - minX) * cell + 1, py = oy + (j - minZ) * cell + 1, w = cell - 2;
            g.fill(px, py, px + w, py + w, 0xFF2B3037);
            double v = (fill - 1) / 14.0;
            int h = (int) Math.round((w - 2) * v), alpha = (int) (0x60 + 0x9F * v);
            if (h > 0) g.fill(px + 1, py + w - 1 - h, px + w - 1, py + w - 1, alpha << 24 | (colour & 0xFFFFFF));
            g.fill(px, py, px + w, py + 1, 0xFF59626C);
            int stack = menu.stack(i, j);
            if (stack > 1 && w >= 7) {
                String n = String.valueOf(stack);
                g.drawString(font, n, px + (w - font.width(n)) / 2 + 1, py + (w - 8) / 2 + 1, 0xFFFFFFFF, true);
            }
            if (i == selfX && j == selfZ) {
                g.fill(px - 1, py - 1, px + w + 1, py, 0xFFFFFFFF);
                g.fill(px - 1, py + w, px + w + 1, py + w + 1, 0xFFFFFFFF);
                g.fill(px - 1, py, px, py + w, 0xFFFFFFFF);
                g.fill(px + w, py, px + w + 1, py + w, 0xFFFFFFFF);
            }
        }
    }

    private void info(GuiGraphics g, int x, int y) {
        VanillaFrame.inset(g, x, y, INFO_W, MAP_H, VanillaFrame.WELL);
        int left = x + 4, right = x + INFO_W - 4, w = INFO_W - 8, n = menu.bankSize.get();
        if (n > 1) {
            Component p = Component.translatable(K + "packets", compact(Math.min(menu.bankPackets.get(), EnergyPacketPolicy.MAX_PACKETS_PER_ROUND)));
            int pw = Math.min(font.width(p), w / 2);
            drawFitted(g, font, Component.translatable(K + "bank", n), left, y + 4, w - pw - 4, SiGuiTheme.INK, false);
            drawFitted(g, font, p, right - pw, y + 4, pw, SiGuiTheme.DIM, false);
            drawFitted(g, font, Component.translatable(K + "packet", compact(menu.packetSize.get()), compact(menu.maxEnergy.get())), left, y + 13, w, SiGuiTheme.DIM, false);
        } else {
            drawFitted(g, font, Component.translatable(K + "alone"), left, y + 4, w, SiGuiTheme.INK, false);
            // 0.1.11.476: a store for high power says what it can do; the others say how they grow
            Component hint = menu.bankPackets.get() > 1 ? Component.translatable(K + "power", compact(menu.bankPackets.get() * menu.packetSize.get()))
                : Component.translatable(K + (menu.tier.get() < 0 ? "alone.none" : "alone.hint"));
            drawFitted(g, font, hint, left, y + 13, w, SiGuiTheme.DIM, false);
        }
        String pct = Quantity.percent(share());
        int bw = w - 22;
        VanillaFrame.inset(g, left, y + 23, bw, 6, 0xFF1B2230);
        int f = (int) Math.round((bw - 2) * share());
        if (f > 0) {
            g.fill(left + 1, y + 24, left + 1 + f, y + 28, colour());
            g.fill(left + 1, y + 24, left + 1 + f, y + 25, 0xAAFFFFFF);
        }
        g.drawString(font, pct, right - font.width(pct), y + 22, SiGuiTheme.DIM, false);
    }

    /** EU in full below ten thousand, else in k, M or B with up to three figures. */
    private static String compact(long v) {
        return Quantity.compact(v);   // 0.1.11.367: was B
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isHoveringRedstoneButton((int) mouseX, (int) mouseY, REDSTONE_BUTTON_X, REDSTONE_BUTTON_Y)) {
            isRedstoneButtonPressed = Steps.choice(button) != 0;   // the base sends it: the next mode, or the one before
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        isRedstoneButtonPressed = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int rx = mx - leftPos, ry = my - topPos;
        return rx >= x && rx < x + w && ry >= y && ry < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null) return;
        if (isHoveringRedstoneButton(mouseX, mouseY, REDSTONE_BUTTON_X, REDSTONE_BUTTON_Y)) {
            renderRedstoneModeTooltip(g, mouseX, mouseY, menu.redstoneMode.get());
            return;
        }
        List<FormattedCharSequence> tip = new ArrayList<>();
        boolean bank = menu.bankSize.get() > 1;
        if (in(mouseX, mouseY, CH_X + 55, CH_Y + 3, BOX, BOX) || in(mouseX, mouseY, 8, READ_Y, 120, 16) || in(mouseX, mouseY, INFO_X, MAP_Y + 20, INFO_W, 12)) {
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d EU", menu.energy.get(), menu.maxEnergy.get())).getVisualOrderText());
            if (bank) tip.add(Component.translatable(K + "own", Quantity.exact(menu.ownEnergy.get())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        } else if (in(mouseX, mouseY, CH_X + CH_W - 23, CH_Y + 3, 21, 6)) {
            for (String lamp : new String[]{"in", "out", "off"}) tip.addAll(font.split(Component.translatable(K + "lamp." + lamp), 220));
        } else if (in(mouseX, mouseY, MAP_X, MAP_Y, MAP_W, MAP_H)) {
            tip.addAll(font.split(Component.translatable(K + "map.hint"), 220));
        } else if (bank && in(mouseX, mouseY, INFO_X, MAP_Y, INFO_W, 20)) {
            tip.addAll(font.split(Component.translatable(K + "bank.hint", Quantity.exact(menu.bankPackets.get())), 220));
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }
}
