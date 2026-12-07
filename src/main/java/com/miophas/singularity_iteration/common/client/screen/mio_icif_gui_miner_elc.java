package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import static com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.*;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.MinerElcMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Miner screen. 0.1.11.253 (miner overhaul K3): the calm layout, 176 x 240: the shaft and the layer that is mined in the
 * window, the drill, the pipes and the scanner beside it, the readings ({@link MinerReadout}) with the Retract button, then
 * the storage and the battery.
 */
@SuppressWarnings("null")
public class mio_icif_gui_miner_elc extends mio_icif_screen<MinerElcMenu> {
    private static final int VIEW_X = 8, VIEW_Y = 16, READ_Y = 74, BUTTON_W = 52, BOLT_X = 138, BOLT_Y = 134;

    /** 0.1.10.36: the Retract button. */
    private SiButton retractButton;
    private boolean shownMode;
    private int shownStatus = -1;
    private final MinerReadout readout = new MinerReadout();
    /** 0.1.11.255: the size of the range and its slider, in the window. */
    private final MinerRangePanel rangePanel = new MinerRangePanel(menu, 0xFFFFC22E, MinerGroundView.W, MinerGroundView.LAYER_H, id -> {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    });

    public mio_icif_gui_miner_elc(MinerElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MinerElcMenu.GUI_WIDTH;
        this.imageHeight = MinerElcMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected void init() {
        super.init();
        MinerGroundView.reset();
        retractButton = addRenderableWidget(new SiButton(leftPos + 169 - BUTTON_W, topPos + READ_Y, BUTTON_W, 14, Component.empty(), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
        }));
        shownStatus = -1;
        updateRetractButton();
    }

    /** Label: "Retract" (off) or "Mine" (on, press to mine again); tooltip: what it does and the current status. */
    private void updateRetractButton() {
        if (retractButton == null) return;
        boolean mode = menu.retractMode();
        int status = menu.status();
        if (mode == shownMode && status == shownStatus) return;
        shownMode = mode; shownStatus = status;
        retractButton.setMessage(Component.translatable(mode ? "gui.siteration.miner.mine" : "gui.siteration.miner.retract"));
        Component tip = Component.translatable("gui.siteration.miner.retract_help");
        if (status > 0) tip = tip.copy().append("\n").append(Component.translatable("gui.siteration.miner.status." + status)
            .withStyle(status == 1 ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
        retractButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tip));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateRetractButton();
    }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.x == MinerElcMenu.PIPE_X && slot.y == MinerElcMenu.PIPE_Y) return new ItemStack(mio_icif_blocks.BLOCK_MINING_PIPE.get());
        if (slot.x == MinerElcMenu.DRILL_X) {
            var type = slot.y == MinerElcMenu.DRILL_Y ? SlotType.DRILL : slot.y == MinerElcMenu.SCANNER_Y ? SlotType.SCANNER
                : slot.y == MinerElcMenu.BATTERY_Y ? SlotType.BATTERY : null;
            if (type != null) return SlotSilhouettes.forType(type);
        }
        return super.slotGhost(slot);
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0 && slot.x <= imageWidth) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.inset(g, x + VIEW_X - 1, y + VIEW_Y - 1, MinerGroundView.W + 2, MinerGroundView.LAYER_H + 2, VanillaFrame.SLOT);
        rangePanel.tick(x + VIEW_X, y + VIEW_Y);
        if (!rangePanel.open()) MinerGroundView.shaft(g, font, x + VIEW_X, y + VIEW_Y, menu);
        rangePanel.draw(g, font, mouseX, mouseY);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.getEnergy() / (double) Math.max(1, menu.getMaxEnergy()));
        readout.draw(g, font, menu, Component.literal(String.valueOf(menu.reading(DEPTH))),
            Component.translatable(MinerReadout.K + "depth", menu.reading(LAYERS)),             MinerReadout.K + "steps", x + 8, y + READ_Y, 160, 160 - BUTTON_W - 4);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (button == 0 && rangePanel.clicked(mouseX, mouseY, font)) { playClick(); return true; }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return rangePanel.scrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
        if (hoveredSlot != null || retractButton != null && retractButton.isMouseOver(mouseX, mouseY)) return;
        if (rangePanel.tooltip(g, font, mouseX, mouseY) || readout.tooltip(g, font, mouseX, mouseY, menu, 160)) return;
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (rx >= BOLT_X - 1 && rx < BOLT_X + 10 && ry >= BOLT_Y - 1 && ry < BOLT_Y + 14)
            g.setTooltipForNextFrame(font, Component.translatable("gui.siteration.pump.tip.energy", menu.getEnergy(), menu.getMaxEnergy()), mouseX, mouseY);
        else if (rx >= VIEW_X && rx < VIEW_X + MinerGroundView.W && ry >= VIEW_Y && ry < VIEW_Y + MinerGroundView.LAYER_H) {
            java.util.List<net.minecraft.util.FormattedCharSequence> tip = new java.util.ArrayList<>(font.split(Component.translatable(MinerReadout.K + "view"), 200));
            if (menu.reading(REMAINING) >= 0) tip.addAll(font.split(Component.translatable(MinerReadout.K + "remaining_layer", menu.reading(REMAINING)), 200));
            g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
        }
    }
}
