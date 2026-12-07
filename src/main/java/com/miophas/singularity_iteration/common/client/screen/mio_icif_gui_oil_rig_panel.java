package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.menu.oilrig.OilRigPanelMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

@SuppressWarnings("null")
public class mio_icif_gui_oil_rig_panel extends mio_icif_screen<OilRigPanelMenu> {

    private static final Identifier GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_default.png");

    public mio_icif_gui_oil_rig_panel(OilRigPanelMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        OilRigPanelMenu menu = this.getMenu();

        drawTitle(guiGraphics);

        int drillX = menu.getDrillX();
        int drillY = menu.getDrillY();
        int drillZ = menu.getDrillZ();
        int coreState = menu.getCoreState();

        int labelY = 20;
        int valueY = 32;
        int leftX = 8;

        guiGraphics.text(this.font,
            Component.translatable("gui.siteration.oil_rig.coordinate"),
            leftX, labelY, 0xFF404040, false);

        String coordStr = String.format("X: %d  Y: %d  Z: %d", drillX, drillY, drillZ);
        guiGraphics.text(this.font, coordStr, leftX, valueY, 0xFF404040, false);

        labelY = 48;
        valueY = 60;
        guiGraphics.text(this.font,
            Component.translatable("gui.siteration.oil_rig.state"),
            leftX, labelY, 0xFF404040, false);

        Component stateText = getCoreStateText(coreState);
        guiGraphics.text(this.font, stateText, leftX, valueY, 0xFF404040, false);
    }

    private Component getCoreStateText(int coreState) {
        return switch (coreState) {
            case -1 -> Component.translatable("gui.siteration.oil_rig.state.no_energy")
                    .withStyle(ChatFormatting.RED);
            case 2 -> Component.translatable("gui.siteration.oil_rig.state.finished")
                    .withStyle(ChatFormatting.GREEN);
            case 3 -> Component.translatable("gui.siteration.oil_rig.state.working")
                    .withStyle(ChatFormatting.AQUA);
            default -> Component.translatable("gui.siteration.oil_rig.state.incomplete")
                    .withStyle(ChatFormatting.YELLOW);
        };
    }
}