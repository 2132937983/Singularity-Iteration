package com.miophas.singularity_iteration.common.client.screen;

import static com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.*;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.machine.mining.MinerMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.util.FormattedCharSequence;

/**
 * Miner screen. 0.1.11.253 (miner overhaul K3): the calm layout, 176 x 240: the shaft and the layer that is mined in the
 * window, the drill, the pipes and the scanner beside it, the readings ({@link MinerReadout}) with the Retract button, then
 * the storage and the battery.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class MinerScreen extends mio_icif_screen<MinerMenu> {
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

    public MinerScreen(MinerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MinerMenu.GUI_WIDTH;
        this.imageHeight = MinerMenu.GUI_HEIGHT;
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
        boolean mode = menu.retractMode.on();
        int status = menu.status.get();
        if (mode == shownMode && status == shownStatus) return;
        shownMode = mode; shownStatus = status;
        retractButton.setMessage(Component.translatable(mode ? "gui.mio_icif.miner.mine" : "gui.mio_icif.miner.retract"));
        Component tip = Component.translatable("gui.mio_icif.miner.retract_help");
        if (status > 0) tip = tip.copy().append("\n").append(Component.translatable("gui.mio_icif.miner.status." + status)
            .withStyle(status == 1 ? ChatFormatting.GREEN : ChatFormatting.RED));
        retractButton.setTooltip(Tooltip.create(tip));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateRetractButton();
    }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.x == MinerMenu.PIPE_X && slot.y == MinerMenu.PIPE_Y) return new ItemStack(mio_icif_blocks.BLOCK_MINING_PIPE.get());
        if (slot.x == MinerMenu.DRILL_X) {
            var type = slot.y == MinerMenu.DRILL_Y ? SlotType.DRILL : slot.y == MinerMenu.SCANNER_Y ? SlotType.SCANNER
                : slot.y == MinerMenu.BATTERY_Y ? SlotType.BATTERY : null;
            if (type != null) return SlotSilhouettes.forType(type);
        }
        return super.slotGhost(slot);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0 && slot.x <= imageWidth) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.inset(g, x + VIEW_X - 1, y + VIEW_Y - 1, MinerGroundView.W + 2, MinerGroundView.LAYER_H + 2, VanillaFrame.SLOT);
        rangePanel.tick(x + VIEW_X, y + VIEW_Y);
        if (!rangePanel.open()) MinerGroundView.shaft(g, font, x + VIEW_X, y + VIEW_Y, menu);
        rangePanel.draw(g, font, mouseX, mouseY);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.energy.get() / (double) Math.max(1, menu.maxEnergy.get()));
        readout.draw(g, font, menu, Component.literal(String.valueOf(menu.reading(DEPTH))),
            Component.translatable(MinerReadout.K + "depth", menu.reading(LAYERS)),             MinerReadout.K + "steps", x + 8, y + READ_Y, 160, 160 - BUTTON_W - 4);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && rangePanel.clicked(mouseX, mouseY, font)) { playClick(); return true; }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return rangePanel.scrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return rangePanel.dragged(mouseX) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return button == 0 && rangePanel.released() || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void removed() {
        rangePanel.close();
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (hoveredSlot != null || retractButton != null && retractButton.isMouseOver(mouseX, mouseY)) return;
        if (rangePanel.tooltip(g, font, mouseX, mouseY) || readout.tooltip(g, font, mouseX, mouseY, menu, 160)) return;
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (rx >= BOLT_X - 1 && rx < BOLT_X + 10 && ry >= BOLT_Y - 1 && ry < BOLT_Y + 14)
            g.renderTooltip(font, Component.translatable("gui.mio_icif.pump.tip.energy", menu.energy.get(), menu.maxEnergy.get()), mouseX, mouseY);
        else if (rx >= VIEW_X && rx < VIEW_X + MinerGroundView.W && ry >= VIEW_Y && ry < VIEW_Y + MinerGroundView.LAYER_H) {
            List<FormattedCharSequence> tip = new ArrayList<>(font.split(Component.translatable(MinerReadout.K + "view"), 200));
            if (menu.reading(REMAINING) >= 0) tip.addAll(font.split(Component.translatable(MinerReadout.K + "remaining_layer", menu.reading(REMAINING)), 200));
            g.renderTooltip(font, tip, mouseX, mouseY);
        }
    }
}
