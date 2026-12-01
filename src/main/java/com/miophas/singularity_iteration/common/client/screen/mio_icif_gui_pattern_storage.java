package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.PatternStorageMenu;
import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.UuFormat;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The pattern storage's screen. 0.1.11.260: the calm layout, 176 x 240. For the pattern in the middle the window shows what
 * the Replicator takes for a copy now: UU-matter, EU and time. What the scan took is not shown any more.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_pattern_storage extends mio_icif_screen<PatternStorageMenu> {
    private static final String K = "gui.mio_icif.pattern_storage.", S = "gui.mio_icif.scanner.";
    private static final int WIN_X = 8, WIN_Y = 62, WIN_W = 160, WIN_H = 69, LINE = 11;
    private static final int ITEM_X = 80, ITEM_Y = 34, ARROW_Y = 35, ARROW_W = 16, ARROW_H = 16, BOLT_X = 160, BOLT_Y = 4;
    private static final int IO_X = 29, IO_Y = 138, IO_W = 68, IO_GAP = 4, IO_H = 14;
    private static final int INK = 0x2A2E33, DIM = 0x50575D, GOOD = 0x1F5A3D, WARN = 0x744A00, BAD = 0xA02418;

    private SiButton previous, next, load, store;

    public mio_icif_gui_pattern_storage(PatternStorageMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PatternStorageMenu.GUI_WIDTH;
        this.imageHeight = PatternStorageMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected void init() {
        super.init();
        previous = button(52, ARROW_Y, ARROW_W, ARROW_H, Component.literal("<"), "previous", 0);
        next = button(176 - 52 - ARROW_W, ARROW_Y, ARROW_W, ARROW_H, Component.literal(">"), "next", 1);
        load = button(IO_X, IO_Y, IO_W, IO_H, Component.translatable(K + "import"), "import.hint", 3);
        store = button(IO_X + IO_W + IO_GAP, IO_Y, IO_W, IO_H, Component.translatable(K + "export"), "export.hint", 2);
        updateButtons();
    }

    private SiButton button(int x, int y, int w, int h, Component text, String tip, int id) {
        SiButton button = addRenderableWidget(new SiButton(leftPos + x, topPos + y, w, h, text, b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }));
        button.setTooltip(Tooltip.create(Component.translatable(K + tip)));
        return button;
    }

    private void updateButtons() {
        previous.active = next.active = menu.getMaxIndex() > 1;
        ItemStack crystal = menu.getSlot(PatternStorageMenu.MEMORY_SLOT).getItem();
        boolean full = crystal.getItem() instanceof com.miophas.singularity_iteration.common.item.resource.mio_icif_memory memory && memory.hasData(crystal);
        load.active = full;
        store.active = !crystal.isEmpty() && !full && menu.getMaxIndex() > 0;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        return slot.x == PatternStorageMenu.MEMORY_X && slot.y == PatternStorageMenu.MEMORY_Y ? SlotSilhouettes.forType(SlotType.MEMORY) : super.slotGhost(slot);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.getEnergy() / (double) Math.max(1, menu.getMaxEnergy()));
        int size = menu.getMaxIndex();
        String page = (size <= 0 ? 0 : menu.getCurrentIndex() + 1) + " / " + size;
        g.drawString(font, page, x + 88 - font.width(page) / 2, y + 20, VanillaFrame.TITLE, false);
        VanillaFrame.slot(g, x + ITEM_X - 1, y + ITEM_Y - 1);
        VanillaFrame.inset(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, 0xFFB9B9B9);
        ItemStack pattern = menu.getCurrentPattern();
        int left = x + WIN_X + 4, w = WIN_W - 8, ty = y + WIN_Y + 4;
        if (pattern.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable(K + "empty.hint"), w)) {
                g.drawString(font, line, left, ty, DIM, false);
                ty += LINE;
            }
            return;
        }
        g.renderItem(pattern, x + ITEM_X, y + ITEM_Y);
        drawFitted(g, font, pattern.getHoverName(), left, ty, w, INK, false);
        ty += LINE + 1;
        double price = menu.getPrice(), scanned = menu.getCurrentUuCost();
        if (price <= 0) {
            drawFitted(g, font, Component.translatable(K + "unavailable"), left, ty, w, BAD, false);
            ty += LINE;
            for (FormattedCharSequence line : font.split(Component.translatable(K + "unavailable.hint"), w)) {
                if (ty + 8 > y + WIN_Y + WIN_H) break;
                g.drawString(font, line, left, ty, DIM, false);
                ty += LINE - 1;
            }
            return;
        }
        row(g, left, ty, w, "copy_price", Component.translatable(S + "mb", UuFormat.mb(price)), GOOD);
        row(g, left, ty + LINE, w, "copy_energy", Component.literal(UuFormat.eu(menu.getCopyEu()) + " EU"), INK);
        row(g, left, ty + 2 * LINE, w, "copy_time", MinerReadout.time((int) Math.min(Integer.MAX_VALUE, UuCopyCost.seconds(price))), INK);
        if (changed(price, scanned))
            drawFitted(g, font, Component.translatable(K + "changed", UuFormat.mb(scanned)), left, ty + 3 * LINE + 2, w, WARN, false);
    }

    private static boolean changed(double price, double scanned) { return scanned > 0 && Math.abs(price - scanned) > 1e-6 * price; }

    private void row(GuiGraphics g, int x, int y, int w, String key, Component value, int ink) {
        int rw = font.width(value);
        drawFitted(g, font, Component.translatable(S + key), x, y, w - rw - 4, DIM, false);
        g.drawString(font, value, x + w - rw, y, ink, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        ItemStack pattern = menu.getCurrentPattern();
        List<FormattedCharSequence> tip = new ArrayList<>();
        if (hoveredSlot != null) {
            if (hoveredSlot.x == PatternStorageMenu.MEMORY_X && hoveredSlot.y == PatternStorageMenu.MEMORY_Y)
                tip.addAll(font.split(Component.translatable(K + "slot.memory"), 200));
        } else if (rx >= BOLT_X - 1 && rx < BOLT_X + 10 && ry >= BOLT_Y - 1 && ry < BOLT_Y + 14) {
            tip.add(Component.translatable("gui.mio_icif.pump.tip.energy", menu.getEnergy(), menu.getMaxEnergy()).getVisualOrderText());
        } else if (!pattern.isEmpty() && rx >= ITEM_X && rx < ITEM_X + 16 && ry >= ITEM_Y && ry < ITEM_Y + 16) {
            g.renderTooltip(font, pattern, mouseX, mouseY);
        } else if (!pattern.isEmpty() && rx > WIN_X && rx < WIN_X + WIN_W && ry > WIN_Y && ry < WIN_Y + WIN_H) {
            double price = menu.getPrice();
            tip.addAll(font.split(pattern.getHoverName(), 200));
            if (price <= 0) tip.addAll(font.split(Component.translatable(K + "unavailable.hint").withStyle(ChatFormatting.GRAY), 200));
            else {
                if (changed(price, menu.getCurrentUuCost()))
                    tip.addAll(font.split(Component.translatable(K + "changed.hint", UuFormat.mb(menu.getCurrentUuCost()), UuFormat.mb(price)).withStyle(ChatFormatting.GOLD), 200));
                tip.addAll(font.split(Component.translatable(S + "copy.hint").withStyle(ChatFormatting.GRAY), 200));
            }
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }
}
