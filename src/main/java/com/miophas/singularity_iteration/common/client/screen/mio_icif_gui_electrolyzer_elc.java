package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.menu.producer.ElectrolyzerElcMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * 电解机方块的 GUI类
 */
@SuppressWarnings("null")
public class mio_icif_gui_electrolyzer_elc extends mio_icif_screen<ElectrolyzerElcMenu> {

    private static final Identifier GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_electrolyzer_elc.png");

    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 166;

    private static final int ENERGY_X = 74;
    private static final int ENERGY_Y = 34;

    private static final int STATUS_X = 152;
    private static final int STATUS_Y = 8;
    private static final int STATUS_SIZE = 16;

    public mio_icif_gui_electrolyzer_elc(ElectrolyzerElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = GUI_WIDTH;
        this.imageHeight = GUI_HEIGHT;
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        // 绘制背景
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        ElectrolyzerElcMenu menu = this.getMenu();
        if (menu != null) {
            // 绘制标准能量条（显示电能存储量）
            drawEnergyBar(guiGraphics, x + ENERGY_X, y + ENERGY_Y, menu.getEnergyProgressPixels());

            // 绘制状态图标
            int status = menu.getStatus();
            if (status == 1) {
                // 充电模式
                guiGraphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS_TEXTURE, x + STATUS_X, y + STATUS_Y, (float) 28, (float) 192, STATUS_SIZE, STATUS_SIZE, ATLAS_WIDTH, ATLAS_HEIGHT);
            } else if (status == 2) {
                // 放电模式
                guiGraphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS_TEXTURE, x + STATUS_X, y + STATUS_Y, (float) 46, (float) 192, STATUS_SIZE, STATUS_SIZE, ATLAS_WIDTH, ATLAS_HEIGHT);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        super.extractLabels(guiGraphics, mouseX, mouseY);

        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        ElectrolyzerElcMenu menu = this.getMenu();
        if (menu == null) return;

        // 检查鼠标是否在能量条区域
        if (isHovering(mouseX, mouseY, x + ENERGY_X, y + ENERGY_Y, ENERGY_BAR_WIDTH, ENERGY_BAR_HEIGHT)) {
            renderEnergyTooltip(guiGraphics, mouseX - x, mouseY - y, menu.getEnergy(), menu.getMaxEnergy());
        }

        // 检查鼠标是否在状态图标区域
        if (mouseX >= x + STATUS_X && mouseX <= x + STATUS_X + STATUS_SIZE &&
            mouseY >= y + STATUS_Y && mouseY <= y + STATUS_Y + STATUS_SIZE) {
            int status = menu.getStatus();
            Component tooltip;
            if (status == 1) {
                tooltip = Component.literal("Charging Mode");
            } else if (status == 2) {
                tooltip = Component.literal("Discharging Mode");
            } else {
                tooltip = Component.literal("Idle");
            }
            guiGraphics.setTooltipForNextFrame(this.font, tooltip, mouseX - x, mouseY - y);
        }
    }

    // 0.1.11.3: no containerTick override. It copied the client block entity's values (never ticked on the client and
    // only updated when the chunk loaded) over the values the menu syncs from the server each tick, so the progress,
    // energy and heat bars stayed frozen or flickered.
}