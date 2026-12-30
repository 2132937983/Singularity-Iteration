// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import com.miophas.singularity_iteration.common.suit.QuantumModStationBlockEntity;
import com.miophas.singularity_iteration.common.suit.QuantumModStationMenu;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.FitPreview;
import com.miophas.singularity_iteration.common.suit.ModuleText;
import com.miophas.singularity_iteration.common.client.screen.SuitPreview;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import java.util.Locale;
import net.minecraft.util.FormattedCharSequence;

/**
 * Universal Suit Modification Station screen: the bay of the piece, the installed units with eject buttons, progress, power.
 * 0.1.11.447: a piece takes any number of units, so the list scrolls and shows which of them run; beside the window stands the
 * piece itself with the unit that is about to go in ({@link FitPanel}).
 */
public class QuantumModStationScreen extends mio_icif_screen<QuantumModStationMenu> {
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/gui/gui_quantum_modification_station.png");
    private static final int ENERGY_X = 8, ENERGY_Y = 18, ENERGY_W = 10, ENERGY_H = 70;
    private static final int PROGRESS_X = 36, PROGRESS_Y = 42, PROGRESS_W = 6, PROGRESS_H = 28;

    public QuantumModStationScreen(QuantumModStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = QuantumModStationMenu.GUI_WIDTH;
        this.imageHeight = QuantumModStationMenu.GUI_HEIGHT;
        this.inventoryLabelY = 113;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight, 256, 256);
        // energy column
        float e = menu.energy.get() / (float) menu.maxEnergy.get();
        int fill = (int) (Math.min(1, e) * (ENERGY_H - 2));
        g.fill(x + ENERGY_X + 1, y + ENERGY_Y + ENERGY_H - 1 - fill, x + ENERGY_X + ENERGY_W - 1, y + ENERGY_Y + ENERGY_H - 1, 0xFF3FB6FF);
        for (int i = 1; i < 7; i++) g.fill(x + ENERGY_X + 1, y + ENERGY_Y + i * 10, x + ENERGY_X + 4, y + ENERGY_Y + i * 10 + 1, 0x70000000);
        // install progress: rises from the unit slot to the piece slot
        int p = (int) (menu.installProgress.get() / (float) SuitModules.INSTALL_TICKS * PROGRESS_H);
        if (p > 0) {
            long t = System.currentTimeMillis() / 80;
            g.fill(x + PROGRESS_X, y + PROGRESS_Y + PROGRESS_H - p, x + PROGRESS_X + PROGRESS_W, y + PROGRESS_Y + PROGRESS_H, 0xFF4DE1C1);
            int band = (int) (t % PROGRESS_H);
            if (band < p) g.fill(x + PROGRESS_X, y + PROGRESS_Y + PROGRESS_H - band - 1, x + PROGRESS_X + PROGRESS_W, y + PROGRESS_Y + PROGRESS_H - band, 0xFFE8FFFA);
        }
        fit.read(menu.suit(), incoming());
        int[] box = fitBox();
        if (box != null) fit.render(g, font, box);
        renderList(g, x, y, mouseX, mouseY);
        renderCore(g, x, y, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ 0.1.9.0 core socket

    private static final int CORE_X = 27, CORE_Y = 91, CORE_EJECT_X = 46, CORE_EJECT_Y = 95;

    /** The piece takes a frame core (a suit helmet or chestplate). */
    private boolean coreSocket() {
        ItemStack suit = menu.suit();
        EquipmentSlot slot = SuitModules.slotOf(suit);
        return SuitModules.isSuitPiece(suit) && (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST);
    }

    private void renderCore(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        if (!coreSocket()) return;
        var core = FrameCores.core(menu.suit());
        int bx = x + CORE_X, by = y + CORE_Y;
        int edge = core == null ? 0xFF3A4A52 : 0xFF000000 | core.color();
        g.fill(bx - 1, by - 1, bx + 18, by + 18, edge);
        g.fill(bx, by, bx + 17, by + 17, 0xFF0B1A20);
        // socket diamond when empty
        if (core == null) {
            int cx = bx + 8, cy = by + 8;
            for (int k = 0; k < 5; k++) g.fill(cx - k, cy - 4 + k, cx + k + 1, cy - 3 + k, 0x403A6EA5);
            for (int k = 0; k < 4; k++) g.fill(cx - 3 + k, cy + 1 + k, cx + 4 - k, cy + 2 + k, 0x403A6EA5);
            return;
        }
        g.renderItem(new ItemStack(SuitRegistry.coreItem(core)), bx, by);
        int ex = x + CORE_EJECT_X, ey = y + CORE_EJECT_Y;
        boolean over = mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9;
        g.fill(ex, ey, ex + 9, ey + 9, over ? 0xFFFF5A4C : 0xFF8A3A34);
        g.drawString(font, "\u00D7", ex + 2, ey + 1, 0xFFFFFFFF, false);
    }

    // ------------------------------------------------------------------ the units

    private static final int ROW = 11, ROWS = 5, ROWS_Y = 21, EJECT = 9;
    private final FitPanel fit = new FitPanel();
    private int scroll;

    private int[] fitBox() { return SuitPreview.place(leftPos, topPos, imageWidth, imageHeight, width); }

    /** The unit in the slot, or one in the inventory under the mouse: both are compared before anything happens. */
    private ItemStack incoming() {
        if (!menu.unit().isEmpty()) return menu.unit();
        return hoveredSlot != null && UnitRef.ofItem(hoveredSlot.getItem()) != null ? hoveredSlot.getItem() : ItemStack.EMPTY;
    }

    private int first() {
        scroll = Math.max(0, Math.min(scroll, menu.installed().size() - ROWS));
        return scroll;
    }

    /** The index of the unit in the row under the mouse, or -1. */
    private int rowAt(double mx, double my) {
        int x = leftPos + QuantumModStationMenu.LIST_X, y = topPos + QuantumModStationMenu.LIST_Y + ROWS_Y;
        if (mx < x + 2 || mx >= x + QuantumModStationMenu.LIST_W - 4 || my < y || my >= y + ROWS * ROW) return -1;
        int i = first() + (int) ((my - y) / ROW);
        return i < menu.installed().size() ? i : -1;
    }

    private boolean onEject(double mx) {
        int x = leftPos + QuantumModStationMenu.LIST_X + QuantumModStationMenu.LIST_W - 5 - EJECT;
        return mx >= x && mx < x + EJECT;
    }

    private void renderList(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        int lx = x + QuantumModStationMenu.LIST_X, ly = y + QuantumModStationMenu.LIST_Y, lw = QuantumModStationMenu.LIST_W, lh = QuantumModStationMenu.LIST_H;
        ItemStack suit = menu.suit();
        EquipmentSlot slot = SuitModules.slotOf(suit);
        boolean nano = SuitModules.isNanoPiece(suit), piece = slot != null && SuitModules.isSuitPiece(suit);
        List<UnitRef> units = menu.installed();
        float blink = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 160.0);
        if (piece) {
            int[] load = FitPreview.load(suit);
            int cap = load[1];
            g.drawString(font, Component.translatable("gui.mio_icif.fit.bay", load[0], cap), lx + 4, ly + 3, nano ? 0xFF6FE6FF : 0xFF7CFFB2, false);
            // the upgrades of the bay, and the one in the slot
            int level = nano ? SuitModules.latticeLevel(suit) : SuitModules.bayLevel(suit), most = nano ? SuitModules.LATTICE_MAX_LEVEL : SuitModules.BAY_MAX_LEVEL;
            boolean next = nano ? QuantumModStationBlockEntity.isDensifier(menu.unit()) && SuitModules.canDensify(suit)
                : QuantumModStationBlockEntity.isBayExpander(menu.unit()) && SuitModules.canExpand(suit);
            for (int k = 0; k < most; k++) {
                int dx = lx + lw - 6 - k * 6, dy = ly + 6;
                int c = k < level ? 0xFFFFD45A : next && k == level ? (int) (0x50 + 0x80 * blink) << 24 | 0xFFD45A : 0x50FFD45A;
                g.fill(dx - 1, dy - 2, dx + 1, dy + 2, c);
                g.fill(dx - 2, dy - 1, dx + 2, dy + 1, c);
            }
            // one cell for each point of the bay, in the colour of the discipline that uses it
            int bx = lx + 4, by = ly + 15, bw = lw - 8, at = 0;
            float cell = bw / (float) Math.max(1, cap);
            for (UnitRef u : units) {
                if (!SuitModules.runs(suit, u.key())) continue;
                for (int k = 0, n = u.load(nano).size(); k < n && at < cap; k++, at++)
                    g.fill(bx + Math.round(at * cell), by, bx + Math.round((at + 1) * cell) - 1, by + 3, 0xFF000000 | tint(u));
            }
            int then = fit.fit() == null ? 0 : FitPreview.load(fit.fit().after())[0];
            for (; at < cap; at++) g.fill(bx + Math.round(at * cell), by, bx + Math.round((at + 1) * cell) - 1, by + 3, at < then ? (int) (0x50 + 0x80 * blink) << 24 | 0xFFFFFF : 0x306FE6FF);
        }
        int over = rowAt(mouseX, mouseY);
        for (int i = first(), n = 0; i < units.size() && n < ROWS; i++, n++) {
            UnitRef u = units.get(i);
            int ry = ly + ROWS_Y + n * ROW, tx = lx + 13;
            boolean run = SuitModules.runs(suit, u.key());
            g.fill(lx + 2, ry, lx + lw - 4, ry + ROW - 1, i == over ? 0x40FFFFFF : 0x18FFFFFF);
            g.fill(lx + 2, ry, lx + 3, ry + ROW - 1, 0xFF000000 | tint(u));
            if (u.discipline() != null) DisciplineIcon.draw(g, u.discipline(), lx + 4, ry + 1, run ? 0xFF000000 | tint(u) : 0xFF4A5A66);
            if (SuitModules.tier(suit, u.key()) >= 2) {
                g.drawString(font, "II", tx, ry + 1, 0xFFD9B8FF, false);
                tx += 9;
            }
            int size = u.load(nano).size(), right = lx + lw - 7 - EJECT;
            drawFitted(g, font, Component.translatable(u.nameKey()), tx, ry + 1, right - 8 - tx, run ? 0xFFE8F4F8 : 0xFF7E919C, false);
            g.drawString(font, Integer.toString(size), right - 6, ry + 1, run ? 0xFF6FE6FF : 0xFF4A5A66, false);
            int ex = lx + lw - 5 - EJECT;
            g.fill(ex, ry, ex + EJECT, ry + ROW - 1, i == over && onEject(mouseX) ? 0xFFFF5A4C : 0xFF6A2E2A);
            g.drawString(font, "\u00D7", ex + 2, ry + 1, 0xFFFFFFFF, false);
        }
        if (units.size() > ROWS) {   // the bar of the list
            int h = ROWS * ROW - 1, knob = Math.max(6, h * ROWS / units.size()), ky = ly + ROWS_Y + (h - knob) * first() / (units.size() - ROWS);
            g.fill(lx + lw - 3, ly + ROWS_Y, lx + lw - 1, ly + ROWS_Y + h, 0x306FE6FF);
            g.fill(lx + lw - 3, ky, lx + lw - 1, ky + knob, 0xFF6FE6FF);
        }
        if (units.isEmpty()) {
            Component hint = Component.translatable(suit.isEmpty() ? "gui.mio_icif.station.insert_piece" : !piece ? "gui.mio_icif.station.not_quantum"
                : nano ? "gui.mio_icif.station.no_units_nano" : "gui.mio_icif.station.no_units");
            List<FormattedCharSequence> lines = font.split(hint, lw - 8);
            for (int i = 0; i < lines.size() && i < 5; i++) g.drawString(font, lines.get(i), lx + 4, ly + 24 + i * 10, 0xFF8FA4AE, false);
        }
        QuantumModStationBlockEntity.Status status = menu.status();
        int color = switch (status) {
            case WORKING, UPGRADING, CORE_INSTALL, CORE_SWAP -> 0xFF4DE1C1;
            case IDLE -> 0xFF8FA4AE;
            case CORE_RETURNED -> 0xFFFFD27A;
            default -> 0xFFFF7A5C;
        };
        Component text = Component.translatable("gui.mio_icif.station.status." + status.name().toLowerCase(Locale.ROOT));
        if (status == QuantumModStationBlockEntity.Status.IDLE && piece) {
            text = Component.translatable("gui.mio_icif.fit.running", SuitModules.runningKeys(suit).size(), units.size());
            color = 0xFF7CD8FF;
        }
        drawFitted(g, font, text, lx + 4, ly + lh - 10, lw - 8, color, false);
    }

    private static int tint(UnitRef u) { return u.discipline() == null ? u.color() : u.discipline().color; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        if (coreSocket() && FrameCores.core(menu.suit()) != null) {
            int ex = leftPos + CORE_EJECT_X, ey = topPos + CORE_EJECT_Y;
            if (mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9) {
                if (minecraft != null && minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, QuantumModStationMenu.CORE_BUTTON);
                    playClick();
                }
                return true;
            }
        }
        if (fit.view.click(mouseX, mouseY, fitBox())) return true;
        int row = rowAt(mouseX, mouseY);
        if (row >= 0 && onEject(mouseX)) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, row);
                playClick();
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return fit.view.drag(dragX) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        fit.view.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (fit.view.scroll(mouseX, mouseY, scrollY, fitBox())) return true;
        int x = leftPos + QuantumModStationMenu.LIST_X, y = topPos + QuantumModStationMenu.LIST_Y;
        if (mouseX >= x && mouseX < x + QuantumModStationMenu.LIST_W && mouseY >= y && mouseY < y + QuantumModStationMenu.LIST_H) {
            scroll -= (int) Math.signum(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** The panel beside the window belongs to it: a click there drops nothing. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        int[] box = fitBox();
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && (box == null || mouseX < box[0] || mouseX >= box[0] + box[2] || mouseY < box[1] || mouseY >= box[1] + box[3]);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = leftPos, y = topPos;
        if (mouseX >= x + ENERGY_X && mouseX < x + ENERGY_X + ENERGY_W && mouseY >= y + ENERGY_Y && mouseY < y + ENERGY_Y + ENERGY_H) {
            g.renderComponentTooltip(font, List.of(Component.literal(Quantity.exactOf(menu.energy.get(), menu.maxEnergy.get(), "EU")),
                Component.translatable("gui.mio_icif.station.cost", Quantity.exact(SuitModules.INSTALL_EU_PER_TICK), Quantity.ticks(SuitModules.INSTALL_TICKS))
                    .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
        // 0.1.9.0: core socket tooltip
        if (coreSocket() && mouseX >= x + CORE_X - 1 && mouseX < x + CORE_X + 18 && mouseY >= y + CORE_Y - 1 && mouseY < y + CORE_Y + 18) {
            var core = FrameCores.core(menu.suit());
            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.mio_icif.station.core_socket").withStyle(ChatFormatting.AQUA));
            if (core == null) {
                tip.add(Component.translatable("gui.mio_icif.station.core_empty").withStyle(ChatFormatting.GRAY));
            } else {
                tip.add(Component.translatable(core.nameKey()).withStyle(s -> s.withColor(core.color())));
                tip.add(Component.translatable(core.descriptionKey()).withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("gui.mio_icif.station.core_eject").withStyle(ChatFormatting.DARK_GRAY));
            }
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
        int row = rowAt(mouseX, mouseY);
        if (row < 0) return;
        UnitRef u = menu.installed().get(row);
        ItemStack suit = menu.suit();
        int tier = Math.max(1, SuitModules.tier(suit, u.key()));
        List<Component> tip = new ArrayList<>();
        if (onEject(mouseX)) tip.add(Component.translatable("gui.mio_icif.station.eject_hint"));
        else {
            tip.add(Component.translatable(u.nameKey()).withStyle(c -> c.withColor(tint(u))));
            if (tier >= 2) tip.add(Component.translatable("module.mio_icif.tooltip.mk2").withStyle(ChatFormatting.LIGHT_PURPLE));
            boolean run = SuitModules.runs(suit, u.key());
            tip.add(Component.translatable("gui.mio_icif.fit." + (run ? "runs" : "stowed")).withStyle(run ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
            for (var line : font.getSplitter().splitLines(u.description(), 200, Style.EMPTY)) tip.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
            if (u.builtin() != null) {
                tip.addAll(ModuleText.figures(u.builtin(), tier));
                Component action = ModuleText.action(u.builtin()), couplings = ModuleText.couplings(u.builtin());
                if (action != null) tip.add(action.copy().withStyle(ChatFormatting.AQUA));
                if (couplings != null) tip.add(couplings.copy().withStyle(ChatFormatting.DARK_AQUA));
            }
            if (u.drainPerTick() > 0) tip.add(Component.translatable("module.mio_icif.tooltip.drain", u.drainPerTick()).withStyle(ChatFormatting.DARK_GRAY));
        }
        g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }
}
