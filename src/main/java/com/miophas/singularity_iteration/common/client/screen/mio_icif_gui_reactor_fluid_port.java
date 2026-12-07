package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.menu.generator.ReactorFluidPortMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * GUI class for the fluid port of the fluid nuclear reactor.
 *
 * Functions:
 * - Shows one plugin slot (for plugin items of a future design).
 * - Shows fluid information (reserved).
 */
@SuppressWarnings("null")
public class mio_icif_gui_reactor_fluid_port extends mio_icif_screen<ReactorFluidPortMenu> {

    private static final Identifier GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_reactor_fluid_port.png");

    // 备用纹理（如果没有专用纹理）
    @SuppressWarnings("unused")
    private static final Identifier DEFAULT_GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_generic.png");

    public mio_icif_gui_reactor_fluid_port(ReactorFluidPortMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        // 绘制背景
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        super.extractLabels(guiGraphics, mouseX, mouseY);

        // 绘制玩家物品栏标签 (this call sat inside the comment)
        guiGraphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }
}

