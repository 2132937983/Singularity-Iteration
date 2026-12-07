package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import static com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.*;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_advanced_miner_elc;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.machine.MinerState;
import com.miophas.singularity_iteration.common.menu.producer.AdvancedMinerElcMenu;
import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Advanced miner screen. 0.1.11.253 (miner overhaul K3): the calm layout, 176 x 240: a cut through the scanned ground in
 * the window, the scanner and the battery beside it, the readings ({@link MinerReadout}), the mode and four switches, then
 * the ores the scan found: a click mines or leaves one. The first switch shows the list of filters in their place.
 */
@SuppressWarnings("null")
public class mio_icif_gui_advanced_miner_elc extends mio_icif_screen<AdvancedMinerElcMenu> {
    private static final String K = "gui.siteration.advanced_miner.";
    private static final int VIEW_X = 8, VIEW_Y = 16, READ_Y = 66, BAR_Y = 104, MODE_W = 92, ICON = 12, ICON_STEP = 14;
    private static final int GRID_X = 10, GRID_Y = AdvancedMinerElcMenu.FILTER_START_Y, COLS = 8, ROWS = 2, PITCH = 20;   // room for three digits
    private static final int BOLT_X = 155, BOLT_Y = 53;
    private static final int LIST = 0, SILK = 1, FILL = 2, RESET = 3;
    /** The button each switch presses; the list only changes this screen. */
    private static final int[] SWITCH_BUTTON = {-1, 2, 3, 0};
    private static final String[][] ICONS = {
        {"##.####", ".......", "##.####", ".......", "##.####", ".......", "##.####"},
        {"..###..", ".#...#.", "#.....#", "#######", ".#...#.", "..#.#..", "...#..."},
        {"###.###", "###.###", ".......", "#.###.#", "#.###.#", ".......", "###.###"},
        ProcessInstrumentScreen.ICON_CYCLE};

    private final MinerReadout readout = new MinerReadout();
    /** 0.1.11.255: the size of the range and its slider, in the window. */
    private final MinerRangePanel rangePanel = new MinerRangePanel(menu, 0xFF35D6FF, MinerGroundView.W, MinerGroundView.SECTION_H, this::press);
    private SiButton modeButton;
    private String shownMode = "";
    private int page;

    public mio_icif_gui_advanced_miner_elc(AdvancedMinerElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = AdvancedMinerElcMenu.GUI_WIDTH;
        this.imageHeight = AdvancedMinerElcMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected void init() {
        super.init();
        MinerGroundView.reset();
        modeButton = addRenderableWidget(new SiButton(leftPos + 7, topPos + BAR_Y, MODE_W, ICON, Component.empty(), b -> press(1)));
        shownMode = "";
        updateMode();
    }

    /** The mode on its button. The whitelist opens the list of filters, which it goes by; the other modes the ores. */
    private void updateMode() {
        String mode = menu.modeKey();
        if (modeButton == null || mode.equals(shownMode)) return;
        boolean changed = !shownMode.isEmpty();
        shownMode = mode;
        modeButton.setMessage(Component.translatable(mode));
        modeButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(mode + ".hint")));
        if (menu.isWhitelistMode()) menu.showFilters = true; else if (changed) menu.showFilters = false;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateMode();
        page = Math.clamp(page, 0, pages() - 1);
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private int ores() {
        int n = 0;
        while (n < mio_icif_advanced_miner_elc.MAX_ORES && menu.ore(n) != null) n++;
        return n;
    }

    private int pages() { return Math.max(1, (ores() + COLS * ROWS - 1) / (COLS * ROWS)); }

    /** The whitelist decides alone, so the ores cannot be chosen. */
    private boolean listed() { return menu.isWhitelistMode(); }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots)
            if (slot.x >= 0 && slot.x <= imageWidth && slot.isActive()) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.inset(g, x + VIEW_X - 1, y + VIEW_Y - 1, MinerGroundView.W + 2, MinerGroundView.SECTION_H + 2, VanillaFrame.SLOT);
        rangePanel.tick(x + VIEW_X, y + VIEW_Y);
        if (!rangePanel.open()) MinerGroundView.section(g, font, x + VIEW_X, y + VIEW_Y, menu);
        rangePanel.draw(g, font, mouseX, mouseY);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.getEnergy() / (double) Math.max(1, menu.getMaxEnergy()));
        int left = menu.reading(REMAINING);
        Component head = menu.state() == MinerState.SCANNING ? Component.translatable(K + "found", MinerReadout.grouped(Math.max(0, left)))
            : left < 0 ? Component.literal("—") : Component.translatable(K + "left", MinerReadout.grouped(left));
        readout.draw(g, font, menu, head, Component.empty(), MinerReadout.K + "blocks", x + 8, y + READ_Y, 160, 160);
        for (int i = 0; i < ICONS.length; i++) icon(g, x + iconX(i), y + BAR_Y, ICONS[i], on(i), over(i, mouseX, mouseY));
        if (!menu.showFilters) oreList(g, x, y, mouseX, mouseY);
    }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.x != AdvancedMinerElcMenu.MACHINE_X || slot.y > AdvancedMinerElcMenu.BATTERY_Y) return super.slotGhost(slot);
        return SlotSilhouettes.forType(slot.y == AdvancedMinerElcMenu.SCANNER_Y ? SlotType.SCANNER : SlotType.BATTERY);
    }

    private static int iconX(int i) { return 169 - (ICONS.length - i) * ICON_STEP + ICON_STEP - ICON; }

    private boolean over(int i, double mouseX, double mouseY) {
        double rx = mouseX - leftPos - iconX(i), ry = mouseY - topPos - BAR_Y;
        return rx >= 0 && rx < ICON && ry >= 0 && ry < ICON;
    }

    private boolean on(int i) {
        return switch (i) {
            case LIST -> menu.showFilters;
            case SILK -> menu.isSilkTouchMode();
            case FILL -> menu.isFillHoles();
            default -> false;
        };
    }

    /** A vanilla raised key with a 7 x 7 icon; pressed in and white when it is on. */
    private static void icon(GuiGraphicsExtractor g, int x, int y, String[] rows, boolean on, boolean hover) {
        if (on) VanillaFrame.inset(g, x, y, ICON, ICON, 0xFF6B6B6B);
        else {
            g.fill(x, y, x + ICON, y + ICON, VanillaFrame.SHADOW);
            g.fill(x, y, x + ICON - 1, y + ICON - 1, VanillaFrame.LIGHT);
            g.fill(x + 1, y + 1, x + ICON - 1, y + ICON - 1, hover ? 0xFFD8D8E8 : 0xFFB8B8B8);
        }
        for (int j = 0; j < rows.length; j++)
            for (int i = 0; i < rows[j].length(); i++)
                if (rows[j].charAt(i) == '#') g.fill(x + 2 + i, y + 2 + j, x + 3 + i, y + 3 + j, on ? 0xFFFFFFFF : 0xFF404040);
    }

    /** The place in the whole list of the ore under the mouse, or -1. */
    private int oreAt(double mouseX, double mouseY) {
        if (menu.showFilters) return -1;
        double rx = mouseX - leftPos - GRID_X + 1, ry = mouseY - topPos - GRID_Y + 1;
        if (rx < 0 || ry < 0 || rx >= PITCH * COLS || ry >= 18 * ROWS || rx % PITCH >= 18) return -1;
        int i = page * COLS * ROWS + (int) ry / 18 * COLS + (int) rx / PITCH;
        return i < ores() ? i : -1;
    }

    private void oreList(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        int count = ores(), first = page * COLS * ROWS, hovered = oreAt(mouseX, mouseY);
        for (int i = 0; i < COLS * ROWS; i++) {
            int sx = x + GRID_X + i % COLS * PITCH, sy = y + GRID_Y + i / COLS * 18;
            VanillaFrame.slot(g, sx - 1, sy - 1);
            if (first + i >= count) continue;
            Block ore = menu.ore(first + i);
            if (ore == null) continue;
            boolean off = menu.oreLeft(first + i) || listed();
            ItemStack stack = icon(ore);
            g.fakeItem(stack, sx, sy);
            g.pose().pushMatrix();
            g.nextStratum();   // above the item
            if (off || menu.oreCount(first + i) == 0) g.fill(sx, sy, sx + 16, sy + 16, 0xA08B8B8B);
            if (first + i == hovered && !listed()) g.fill(sx, sy, sx + 16, sy + 16, 0x60FFFFFF);
            if (off && !listed()) cross(g, sx + 10, sy + 1);
            else {
                String n = brief(menu.oreCount(first + i));
                g.text(font, n, sx + 17 - font.width(n), sy + 9, 0xFFFFFFFF, true);
            }
            g.pose().popMatrix();
        }
        if (count == 0 && menu.reading(REMAINING) >= 0 && menu.state() != MinerState.SCANNING) {
            Component none = Component.translatable(K + "no_ores");
            g.pose().pushMatrix();
            g.nextStratum();
            g.text(font, MinerReadout.fit(font, none, 156), x + 88 - Math.min(156, font.width(none)) / 2, y + GRID_Y + 13, 0xFFFFFFFF, true);
            g.pose().popMatrix();
        }
        if (pages() > 1) {
            String text = page + 1 + "/" + pages();
            g.text(font, text, x + 7 + MODE_W + (iconX(0) - 7 - MODE_W - font.width(text)) / 2, y + BAR_Y + 2, GuiInk.text(VanillaFrame.TITLE), false);
        }
    }

    private static void cross(GuiGraphicsExtractor g, int x, int y) {
        for (int i = 0; i < 5; i++) {
            g.fill(x + i, y + i, x + i + 1, y + i + 1, 0xFFC0392B);
            g.fill(x + 4 - i, y + i, x + 5 - i, y + i + 1, 0xFFC0392B);
        }
    }

    /** At most three characters, so that it fits the slot; the tooltip has the whole number. */
    private static String brief(int n) { return n < 1000 ? String.valueOf(n) : n < 1_000_000 ? n / 1000 + "k" : n / 1_000_000 + "M"; }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (button == 0) {
            if (rangePanel.clicked(mouseX, mouseY, font)) { playClick(); return true; }
            for (int i = 0; i < ICONS.length; i++) {
                if (!over(i, mouseX, mouseY)) continue;
                if (i == LIST) menu.showFilters = !menu.showFilters; else press(SWITCH_BUTTON[i]);
                playClick();
                return true;
            }
            int ore = oreAt(mouseX, mouseY);
            if (ore >= 0) {
                if (!listed()) {
                    press(mio_icif_advanced_miner_elc.ORE_BUTTON + ore);
                    playClick();
                }
                return true;
            }
        }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (rangePanel.scrolled(mouseX, mouseY, scrollY)) return true;
        double rx = mouseX - leftPos - GRID_X + 1, ry = mouseY - topPos - GRID_Y + 1;
        if (!menu.showFilters && pages() > 1 && rx >= 0 && ry >= 0 && rx < PITCH * COLS && ry < 18 * ROWS) {
            page = Math.clamp(page - (int) Math.signum(scrollY), 0, pages() - 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent mouseEvent, double dragX, double dragY) {
        double mouseX = mouseEvent.x();
        return rangePanel.dragged(mouseX) || super.mouseDragged(mouseEvent, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent mouseEvent) {
        int button = mouseEvent.button();
        return button == 0 && rangePanel.released() || super.mouseReleased(mouseEvent);
    }

    @Override
    public void removed() {
        rangePanel.close();
        super.removed();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        List<FormattedCharSequence> tip = new ArrayList<>();
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (hoveredSlot != null) {
            if (hoveredSlot instanceof PhantomSlot && !hoveredSlot.hasItem()) tip.addAll(font.split(Component.translatable(K + "filter_slot"), 200));
        } else if (rangePanel.tooltip(g, font, mouseX, mouseY) || readout.tooltip(g, font, mouseX, mouseY, menu, 160)) {
            return;
        } else if (rx >= BOLT_X - 1 && rx < BOLT_X + 10 && ry >= BOLT_Y - 1 && ry < BOLT_Y + 14) {
            tip.add(Component.translatable("gui.siteration.pump.tip.energy", menu.getEnergy(), menu.getMaxEnergy()).getVisualOrderText());
        } else if (rx >= VIEW_X && rx < VIEW_X + MinerGroundView.W && ry >= VIEW_Y && ry < VIEW_Y + MinerGroundView.SECTION_H) {
            tip.addAll(font.split(Component.translatable(K + "view"), 200));
        } else {
            for (int i = 0; i < ICONS.length; i++) if (over(i, mouseX, mouseY)) {
                String key = K + new String[]{"list", "silk_touch", "fill", "reset"}[i];
                tip.add(Component.translatable(i == LIST || i == RESET ? key : key + (on(i) ? ".on" : ".off")).getVisualOrderText());
                for (var line : font.split(Component.translatable(key + ".hint").withStyle(ChatFormatting.GRAY), 200)) tip.add(line);
            }
            int ore = oreAt(mouseX, mouseY);
            Block block = ore < 0 ? null : menu.ore(ore);
            if (block != null) {
                tip.add(block.getName().getVisualOrderText());
                tip.add(Component.translatable("gui.siteration.miner.remaining", MinerReadout.grouped(menu.oreCount(ore))).withStyle(ChatFormatting.GRAY).getVisualOrderText());
                String key = K + (listed() ? "ore.listed" : menu.oreLeft(ore) ? "ore.left" : "ore.mined");
                tip.addAll(font.split(Component.translatable(key).withStyle(ChatFormatting.GRAY), 200));
            }
        }
        if (!tip.isEmpty()) g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
    }

    /** 0.1.11.299: one stack an ore while the screen is open (a new one for each cell, each frame before). */
    private final java.util.Map<Block, ItemStack> icons = new java.util.IdentityHashMap<>();

    private ItemStack icon(Block ore) { return icons.computeIfAbsent(ore, ItemStack::new); }
}
