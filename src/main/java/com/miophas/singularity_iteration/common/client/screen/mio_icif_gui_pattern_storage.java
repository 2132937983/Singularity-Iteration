package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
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
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;

/**
 * The pattern storage's screen. 0.1.11.260: the calm layout, 176 x 240. For the pattern in the middle the window shows what
 * the Replicator takes for a copy now: UU-matter, EU and time. What the scan took is not shown any more.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_pattern_storage extends mio_icif_screen<PatternStorageMenu> {
    private static final String K = "gui.mio_icif.pattern_storage.", S = "gui.mio_icif.scanner.";
    /** 0.1.11.264: the machine chamber. The library rack on top, the display case below it on the left, the window beside it. */
    private static final int LIB_X = 9, LIB_Y = 17, CELL = 10, LIB_COLS = 16;
    private static final int CASE_X = 9, CASE_Y = 63, CASE_W = 44, CASE_H = 60, SHOW_X = 15, SHOW_Y = 76, ARROW_Y = 122, ARROW_W = 13, ARROW_H = 10;
    private static final int WIN_X = 57, WIN_Y = 61, WIN_W = 112, WIN_H = 72, LINE = 11, BOLT_X = 160, BOLT_Y = 4;
    private static final int IO_X = 29, IO_Y = 139, IO_W = 68, IO_GAP = 4, IO_H = 14;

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
        previous = button(CASE_X, ARROW_Y, ARROW_W, ARROW_H, Component.literal("<"), "previous", 0).sound(mio_icif_sounds.PATTERN_PICK);
        next = button(CASE_X + CASE_W - ARROW_W, ARROW_Y, ARROW_W, ARROW_H, Component.literal(">"), "next", 1).sound(mio_icif_sounds.PATTERN_PICK);
        load = button(IO_X, IO_Y, IO_W, IO_H, Component.translatable(K + "import"), "import.hint", 3).sound(null);   // 0.1.11.451: the machine answers these two
        store = button(IO_X + IO_W + IO_GAP, IO_Y, IO_W, IO_H, Component.translatable(K + "export"), "export.hint", 2).sound(null);
        updateButtons();
    }

    private SiButton button(int x, int y, int w, int h, Component text, String tip, int id) {
        SiButton button = addRenderableWidget(new SiButton(leftPos + x, topPos + y, w, h, text, b -> {
            press(id);
        }));
        button.setTooltip(Tooltip.create(Component.translatable(K + tip)));
        return button;
    }

    private void updateButtons() {
        int patterns = menu.maxIndex.get();
        for (SiButton turn : List.of(previous, next)) turn.because(patterns > 1 ? null : Component.translatable(K + (patterns == 0 ? "why.empty" : "why.single")));
        ItemStack crystal = menu.getSlot(PatternStorageMenu.MEMORY_SLOT).getItem();
        boolean full = crystal.getItem() instanceof mio_icif_memory memory && memory.hasData(crystal);
        // 0.1.11.442: a button that could do nothing (a full library, no EU for the crystal) is grey
        String noLoad = !full ? "why.no_pattern" : patterns >= PatternStorageMenu.LIBRARY ? "why.full" : null;
        String noStore = patterns == 0 ? "why.empty" : crystal.isEmpty() || full ? "why.no_crystal" : null;
        load.because(noLoad == null ? null : Component.translatable(K + noLoad));
        store.because(noStore != null ? Component.translatable(K + noStore)
            : menu.energy.get() < mio_icif_pattern_storage.ENERGY_PER_OPERATION ? Component.translatable("gui.mio_icif.why.no_power") : null);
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
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.energy.get() / (double) Math.max(1, menu.maxEnergy.get()));
        library(g, x, y, time);
        showcase(g, x, y, time);
        VanillaFrame.inset(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, VanillaFrame.WELL);
        info(g, x + WIN_X + 4, y + WIN_Y + 5, WIN_W - 8);
    }

    /** The rack of 64 places: each stored pattern as a small item, the chosen one lifted with a white edge, empty places dim. */
    private void library(GuiGraphics g, int x, int y, double time) {
        MachineArt.iron(g, x + LIB_X - 3, y + LIB_Y - 2, 164, 44);
        MachineArt.sunk(g, x + LIB_X - 2, y + LIB_Y - 1, 162, 42, 0xFF30363B);
        int size = menu.maxIndex.get(), chosen = menu.currentIndex.get();
        for (int i = 0; i < PatternStorageMenu.LIBRARY; i++) {
            int cx = x + LIB_X + i % LIB_COLS * CELL, cy = y + LIB_Y + i / LIB_COLS * CELL;
            ItemStack item = i < size ? menu.getLibraryItem(i) : ItemStack.EMPTY;
            if (item.isEmpty()) {
                g.fill(cx + 2, cy + 3, cx + 6, cy + 5, 0xFF454C52);
                g.fill(cx + 3, cy + 2, cx + 5, cy + 6, 0xFF454C52);
                continue;
            }
            boolean pick = i == chosen;
            int lift = pick && Math.sin(time * Math.PI) > 0 ? 1 : 0;
            if (pick) {
                g.fill(cx - 1, cy - 1 - lift, cx + 9, cy + 9 - lift, 0xFFFFFFFF);
                g.fill(cx, cy - lift, cx + 8, cy + 8 - lift, UuMachineArt.CRYSTAL_DARK);
            }
            g.pose().pushPose();
            g.pose().translate(cx, cy - lift, 0);
            g.pose().scale(0.5f, 0.5f, 1);
            g.renderFakeItem(item, 0, 0);
            g.pose().popPose();
            if (!menu.isPriced(i)) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(cx + 6, cy + 6 - lift, cx + 9, cy + 9 - lift, 0xFF22262A);
                g.fill(cx + 7, cy + 7 - lift, cx + 8, cy + 8 - lift, 0xFFF0552F);
                g.pose().popPose();
            }
        }
    }

    /** The display case: the chosen pattern at twice its size, floating in a cone of light; red when it cannot be copied now. */
    private void showcase(GuiGraphics g, int x, int y, double time) {
        MachineArt.steel(g, x + CASE_X - 2, y + CASE_Y - 2, CASE_W + 4, CASE_H + 12);
        VanillaFrame.inset(g, x + CASE_X, y + CASE_Y, CASE_W, CASE_H, UuMachineArt.GLASS);
        ItemStack pattern = menu.getCurrentPattern();
        int size = menu.maxIndex.get(), mid = x + CASE_X + CASE_W / 2;
        boolean priced = !pattern.isEmpty() && menu.price.real() > 0;
        if (!pattern.isEmpty()) {
            int light = priced ? UuMachineArt.CRYSTAL : 0xFFE06050;
            for (int i = 0; i < 22; i++) {
                int half = 5 + (int) Math.round(i * 0.5), alpha = (int) (255 * (0.03 + 0.006 * (22 - i)));
                g.fill(mid - half, y + 117 - i * 2, mid + half, y + 119 - i * 2, alpha << 24 | (light & 0xFFFFFF));
            }
            int dy = (int) Math.round(Math.sin(time * Math.PI / 2));
            UuMachineArt.item(g, pattern, x + SHOW_X, y + SHOW_Y + dy, 2, 0);
            if (!priced) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 220);
                g.fill(x + SHOW_X, y + SHOW_Y + dy, x + SHOW_X + 32, y + SHOW_Y + 32 + dy, 0x70E06050);
                g.pose().popPose();
            }
        }
        int[][] base = {{6, UuMachineArt.CRYSTAL_DARK}, {10, UuMachineArt.CRYSTAL}, {14, UuMachineArt.CRYSTAL_LIGHT}};
        for (int i = 0; i < base.length; i++) g.fill(mid - base[i][0] / 2, y + 118 + i, mid + base[i][0] / 2, y + 119 + i, size > 0 ? base[i][1] : 0xFF59616A);
        String page = Quantity.exact(size <= 0 ? 0 : menu.currentIndex.get() + 1) + " / " + Quantity.exact(size);
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        g.drawString(font, page, mid - font.width(page) / 2, y + CASE_Y + 2, 0xFFFFFFFF, true);
        g.pose().popPose();
        UuMachineArt.lamp(g, x + 49, y + 64, priced ? 0xFF50E080 : 0xFFF0552F, !pattern.isEmpty());
    }

    /** What the Replicator takes for a copy of the chosen pattern now: UU-matter, EU and time. */
    private void info(GuiGraphics g, int left, int ty, int w) {
        ItemStack pattern = menu.getCurrentPattern();
        int bottom = topPos + WIN_Y + WIN_H - 2;
        if (pattern.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable(K + "empty.hint"), w)) {
                if (ty + 8 > bottom) break;
                g.drawString(font, line, left, ty, SiGuiTheme.DIM, false);
                ty += LINE - 1;
            }
            return;
        }
        drawFitted(g, font, pattern.getHoverName(), left, ty, w, SiGuiTheme.INK, false);
        ty += LINE + 2;
        double price = menu.price.real(), scanned = menu.currentUuCost.real();
        if (price <= 0) {
            drawFitted(g, font, Component.translatable(K + "unavailable"), left, ty, w, SiGuiTheme.BAD, false);
            ty += LINE;
            for (FormattedCharSequence line : font.split(Component.translatable(K + "unavailable.hint"), w)) {
                if (ty + 8 > bottom) break;
                g.drawString(font, line, left, ty, SiGuiTheme.DIM, false);
                ty += LINE - 1;
            }
            return;
        }
        row(g, left, ty, w, "copy_price", Component.translatable(S + "mb", UuFormat.mb(price)), SiGuiTheme.GOOD);
        row(g, left, ty + LINE, w, "copy_energy", Component.literal(UuFormat.eu(menu.copyEu.get()) + " EU"), SiGuiTheme.INK);
        row(g, left, ty + 2 * LINE, w, "copy_time", MinerReadout.time((int) Math.min(Integer.MAX_VALUE, UuCopyCost.seconds(price))), SiGuiTheme.INK);
        if (changed(price, scanned))
            drawFitted(g, font, Component.translatable(K + "changed", UuFormat.mb(scanned)), left, ty + 3 * LINE + 2, w, SiGuiTheme.WARN, false);
    }

    /** The library place under the mouse, or -1. */
    private int libraryAt(double mouseX, double mouseY) {
        int rx = (int) Math.floor(mouseX) - leftPos - LIB_X, ry = (int) Math.floor(mouseY) - topPos - LIB_Y;
        if (rx < 0 || ry < 0 || rx >= LIB_COLS * CELL || ry >= PatternStorageMenu.LIBRARY / LIB_COLS * CELL) return -1;
        int i = ry / CELL * LIB_COLS + rx / CELL;
        return i < menu.maxIndex.get() ? i : -1;
    }

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        out.scan(LIB_X, LIB_Y, LIB_COLS * CELL, PatternStorageMenu.LIBRARY / LIB_COLS * CELL, this::libraryAt);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = button == 0 ? libraryAt(mouseX, mouseY) : -1;
        if (i >= 0 && minecraft != null && minecraft.gameMode != null) {
            if (i != menu.currentIndex.get()) {
                UiSound.play(mio_icif_sounds.PATTERN_PICK);
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PatternStorageMenu.PICK + i);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean changed(double price, double scanned) { return scanned > 0 && Math.abs(price - scanned) > 1e-6 * price; }

    private void row(GuiGraphics g, int x, int y, int w, String key, Component value, int ink) {
        int rw = font.width(value);
        drawFitted(g, font, Component.translatable(S + key), x, y, w - rw - 4, SiGuiTheme.DIM, false);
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
            tip.add(Component.translatable("gui.mio_icif.pump.tip.energy", menu.energy.get(), menu.maxEnergy.get()).getVisualOrderText());
        } else if (libraryAt(mouseX, mouseY) >= 0) {
            int i = libraryAt(mouseX, mouseY);
            ItemStack item = menu.getLibraryItem(i);
            tip.addAll(font.split(item.getHoverName(), 200));
            tip.addAll(font.split(Component.translatable(K + (menu.isPriced(i) ? "library.priced" : "unavailable")).withStyle(menu.isPriced(i) ? ChatFormatting.GREEN : ChatFormatting.RED), 200));
            if (i != menu.currentIndex.get()) tip.addAll(font.split(Component.translatable(K + "library.pick").withStyle(ChatFormatting.GRAY), 200));
        } else if (!pattern.isEmpty() && rx >= SHOW_X && rx < SHOW_X + 32 && ry >= SHOW_Y - 1 && ry < SHOW_Y + 33) {
            g.renderTooltip(font, pattern, mouseX, mouseY);
        } else if (!pattern.isEmpty() && rx > WIN_X && rx < WIN_X + WIN_W && ry > WIN_Y && ry < WIN_Y + WIN_H) {
            double price = menu.price.real();
            tip.addAll(font.split(pattern.getHoverName(), 200));
            if (price <= 0) tip.addAll(font.split(Component.translatable(K + "unavailable.hint").withStyle(ChatFormatting.GRAY), 200));
            else {
                if (changed(price, menu.currentUuCost.real()))
                    tip.addAll(font.split(Component.translatable(K + "changed.hint", UuFormat.mb(menu.currentUuCost.real()), UuFormat.mb(price)).withStyle(ChatFormatting.GOLD), 200));
                tip.addAll(font.split(Component.translatable(S + "copy.hint").withStyle(ChatFormatting.GRAY), 200));
            }
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }
}
