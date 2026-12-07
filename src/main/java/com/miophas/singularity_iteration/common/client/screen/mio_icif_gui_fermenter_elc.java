package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import com.miophas.singularity_iteration.common.menu.producer.FermenterElcMenu;
import net.neoforged.neoforge.fluids.FluidStack;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;

/**
 * 发酵机方块的 GUI类
 * 复刻 IC2 原版发酵机的GUI 布局
 */
@SuppressWarnings("null")
public class mio_icif_gui_fermenter_elc extends mio_icif_screen<com.miophas.singularity_iteration.common.menu.producer.FermenterElcMenu> {

    private static final Identifier GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_fermenter_elc.png");
    // GUI 尺寸：IC2 原版发酵机高度为 184
    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 184;

    // 进度条：方向向右
    private static final int PROGRESS_X = 38;
    private static final int PROGRESS_Y = 88;

    // 热量条：方向向右
    private static final int HEAT_X = 42;
    private static final int HEAT_Y = 41;

    // 生物质流体槽：IC2 createPlain(38, 49, 48, 30)
    private static final int BIOMASS_TANK_X = 38;
    private static final int BIOMASS_TANK_Y = 49;
    private static final int BIOMASS_TANK_WIDTH = 48;
    private static final int BIOMASS_TANK_HEIGHT = 30;

    // 沼气流体槽：IC2 createNormal(127, 24)，尺寸 16x51
    private static final int BIOGAS_TANK_X = 127;
    private static final int BIOGAS_TANK_Y = 24;
    private static final int BIOGAS_TANK_WIDTH = 16;
    private static final int BIOGAS_TANK_HEIGHT = 51;

    // 流体颜色（临时占位，最终应读取流体纹理）

    public mio_icif_gui_fermenter_elc(FermenterElcMenu menu, Inventory playerInventory, Component title) {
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

        FermenterElcMenu menu = this.getMenu();
        if (menu == null) return;

        // 绘制生物质流体
        int biomassAmount = menu.getBiomassAmount();
        int biomassCapacity = menu.getBiomassCapacity();
        if (biomassAmount > 0 && biomassCapacity > 0) {
            mio_icif_GuiUtils.renderFluidBar(guiGraphics, x + BIOMASS_TANK_X, y + BIOMASS_TANK_Y,
                BIOMASS_TANK_WIDTH, BIOMASS_TANK_HEIGHT,
                new FluidStack(mio_icif_fluids.BIOMASS.get(), biomassAmount), biomassCapacity);
        }

        // 绘制沼气流体
        int biogasAmount = menu.getBiogasAmount();
        int biogasCapacity = menu.getBiogasCapacity();
        if (biogasAmount > 0 && biogasCapacity > 0) {
            mio_icif_GuiUtils.renderFluidBar(guiGraphics, x + BIOGAS_TANK_X, y + BIOGAS_TANK_Y,
                BIOGAS_TANK_WIDTH, BIOGAS_TANK_HEIGHT,
                new FluidStack(mio_icif_fluids.BIOGAS.get(), biogasAmount), biogasCapacity);
        }

        // 绘制进度条
        int progressPixels = menu.getProgressPixels(FERMENTER_PROGRESS_WIDTH);
        drawFermenterProgress(guiGraphics, x + PROGRESS_X, y + PROGRESS_Y, progressPixels);

        // 绘制热量条
        int heat = menu.getHeat();
        int maxHeat = menu.getMaxHeat();
        if (heat > 0 && maxHeat > 0) {
            int heatPixels = (heat * FERMENTER_HEAT_WIDTH) / maxHeat;
            drawFermenterHeat(guiGraphics, x + HEAT_X, y + HEAT_Y, heatPixels);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        super.extractLabels(guiGraphics, mouseX, mouseY);

        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        FermenterElcMenu menu = this.getMenu();
        if (menu == null) return;

        // 进度条提示
        if (mouseX >= x + PROGRESS_X && mouseX <= x + PROGRESS_X + FERMENTER_PROGRESS_WIDTH &&
                mouseY >= y + PROGRESS_Y && mouseY <= y + PROGRESS_Y + FERMENTER_PROGRESS_HEIGHT) {
            guiGraphics.setTooltipForNextFrame(this.font,
                Component.literal(menu.getProgress() + "/" + menu.getMaxProgress()),
                mouseX - x, mouseY - y);
        }

        // 热量提示
        if (mouseX >= x + HEAT_X && mouseX <= x + HEAT_X + FERMENTER_HEAT_WIDTH &&
            mouseY >= y + HEAT_Y && mouseY <= y + HEAT_Y + FERMENTER_HEAT_HEIGHT) {
            guiGraphics.setTooltipForNextFrame(this.font,
                Component.literal("Heat: " + menu.getHeat() + "/" + menu.getMaxHeat() + " HU"),
                mouseX - x, mouseY - y);
        }

        // 生物质槽提示
        if (mouseX >= x + BIOMASS_TANK_X && mouseX <= x + BIOMASS_TANK_X + BIOMASS_TANK_WIDTH &&
            mouseY >= y + BIOMASS_TANK_Y && mouseY <= y + BIOMASS_TANK_Y + BIOMASS_TANK_HEIGHT) {
            guiGraphics.setTooltipForNextFrame(this.font,
                Component.literal((menu.getBiomassAmount() > 0 ? com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids.BIOMASS.get().getFluidType().getDescription().getString() + ": " : "") + menu.getBiomassAmount() + "/" + menu.getBiomassCapacity() + " mB"),
                mouseX - x, mouseY - y);
        }

        // 沼气槽提示
        if (mouseX >= x + BIOGAS_TANK_X && mouseX <= x + BIOGAS_TANK_X + BIOGAS_TANK_WIDTH &&
            mouseY >= y + BIOGAS_TANK_Y && mouseY <= y + BIOGAS_TANK_Y + BIOGAS_TANK_HEIGHT) {
            guiGraphics.setTooltipForNextFrame(this.font,
                Component.literal((menu.getBiogasAmount() > 0 ? com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids.BIOGAS.get().getFluidType().getDescription().getString() + ": " : "") + menu.getBiogasAmount() + "/" + menu.getBiogasCapacity() + " mB"),
                mouseX - x, mouseY - y);
        }
    }


}