package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.storage.TransformerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 变压器的 GUI 类
 * 显示当前模式、红石信号状态、能量缓冲等信息（只读）
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_transformer extends mio_icif_screen<TransformerMenu> {

    private static final ResourceLocation GUI_TEXTURE =
        ResourceLocation.parse("mio_icif:textures/gui/gui_transformer.png");

    /** The mode buttons, in the order of their menu button ids. */
    private static final String[] MODES = {"redstone_control", "step_down", "step_up"};
    private static final int MODE_X = 7, MODE_Y = 65, MODE_W = 143, MODE_H = 19;

    public mio_icif_gui_transformer(TransformerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 219;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        // 绘制背景
        guiGraphics.blit(GUI_TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        for (int i = 0; i < MODES.length; i++)
            SiButton.draw(guiGraphics, x + MODE_X, y + MODE_Y + i * MODE_H, MODE_W, MODE_H,
                Component.translatable("gui.mio_icif.transformer.button." + MODES[i]), i == menu.modeButton(), i == modeAt(mouseX, mouseY), true);
    }

    /** The mode button under the mouse, or -1. */
    private int modeAt(double mouseX, double mouseY) {
        double rx = mouseX - leftPos - MODE_X, ry = mouseY - topPos - MODE_Y;
        return rx >= 0 && rx < MODE_W && ry >= 0 && ry < MODE_H * MODES.length ? (int) ry / MODE_H : -1;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);

        TransformerMenu menu = this.getMenu();
        if (menu != null) {
            boolean stepUp = menu.stepsUp();
            // 绘制输入文本 (49, 29) - 菜单同步
            long inputValue = stepUp
                ? menu.lowSideLimit.get()
                : menu.highSideLimit.get();
            Component inputText = Component.translatable("gui.mio_icif.transformer.input", inputValue);
            drawFitted(guiGraphics, this.font, inputText, 49, 29, 92, DspUi.TEXT, false);

            // 绘制输出文本 (49, 45) - 菜单同步
            long outputValue = stepUp
                ? menu.highSideLimit.get()
                : menu.lowSideLimit.get();
            Component outputText = Component.translatable("gui.mio_icif.transformer.output", outputValue);
            drawFitted(guiGraphics, this.font, outputText, 49, 45, 92, DspUi.TEXT, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.menu != null && this.minecraft != null && this.minecraft.gameMode != null) {
            int modeButtonId = modeAt(mouseX, mouseY);
            if (modeButtonId >= 0) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, modeButtonId);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
