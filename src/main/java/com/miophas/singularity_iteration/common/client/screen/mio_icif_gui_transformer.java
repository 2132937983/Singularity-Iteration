package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.menu.storage.TransformerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * 变压器的 GUI 类
 * 显示当前模式、红石信号状态、能量缓冲等信息（只读）
 */
@SuppressWarnings("null")
public class mio_icif_gui_transformer extends mio_icif_screen<TransformerMenu> {

    private static final Identifier GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_transformer.png");

    // Vanilla button sprites in GUI atlas.
    private static final Identifier BUTTON_SPRITE = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final int MODE_BUTTON_X = 7;
    private static final int MODE_BUTTON_WIDTH = 143;
    private static final int MODE_BUTTON_HEIGHT = 19;
    private static final int MODE_BUTTON_REDSTONE_Y = 65;
    private static final int MODE_BUTTON_STEP_DOWN_Y = 84;
    private static final int MODE_BUTTON_STEP_UP_Y = 103;

    public mio_icif_gui_transformer(TransformerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 219;
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        // 绘制背景
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        // 绘制模式按钮
        TransformerMenu menu = this.getMenu();
        if (menu != null) {
            // 绘制三个原版样式按钮 (x=7, y=65开始, 尺寸143x19)
            renderMinecraftButton(
                guiGraphics,
                x + MODE_BUTTON_X, y + MODE_BUTTON_REDSTONE_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT,
                isHoveringButton(mouseX, mouseY, x + MODE_BUTTON_X, y + MODE_BUTTON_REDSTONE_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT)
            );
            renderMinecraftButton(
                guiGraphics,
                x + MODE_BUTTON_X, y + MODE_BUTTON_STEP_DOWN_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT,
                isHoveringButton(mouseX, mouseY, x + MODE_BUTTON_X, y + MODE_BUTTON_STEP_DOWN_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT)
            );
            renderMinecraftButton(
                guiGraphics,
                x + MODE_BUTTON_X, y + MODE_BUTTON_STEP_UP_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT,
                isHoveringButton(mouseX, mouseY, x + MODE_BUTTON_X, y + MODE_BUTTON_STEP_UP_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT)
            );
        }
    }

    /**
     * 渲染原版Minecraft样式按钮
     * @param guiGraphics 图形上下文
     * @param x 按钮X坐标
     * @param y 按钮Y坐标
     * @param width 按钮宽度
     * @param height 按钮高度
     * @param hovered 是否悬停
     */
    private void renderMinecraftButton(GuiGraphicsExtractor guiGraphics, int x, int y, int width, int height, boolean hovered) {
        guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, hovered ? BUTTON_HIGHLIGHTED_SPRITE : BUTTON_SPRITE, x, y, width, height);
    }

    private boolean isHoveringButton(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        super.extractLabels(guiGraphics, mouseX, mouseY);


        TransformerMenu menu = this.getMenu();
        if (menu != null) {
            boolean stepUp = "step_up".equals(menu.getEffectiveMode());
            // 绘制输入文本 (49, 28) - 从实体获取
            long inputValue = stepUp
                ? menu.getLowSideLimit()
                : menu.getHighSideLimit();
            Component inputText = Component.translatable("gui.siteration.transformer.input", inputValue);
            guiGraphics.text(this.font, inputText, 49, 28, 0xFF404040, false);

            // 绘制输出文本 (48, 44) - 从实体获取
            long outputValue = stepUp
                ? menu.getHighSideLimit()
                : menu.getLowSideLimit();
            Component outputText = Component.translatable("gui.siteration.transformer.output", outputValue);
            guiGraphics.text(this.font, outputText, 48, 44, 0xFF404040, false);

            // 绘制三个模式按钮文本
            Component redstoneModeText = Component.translatable("gui.siteration.transformer.button.redstone_control");
            Component stepDownModeText = Component.translatable("gui.siteration.transformer.button.step_down");
            Component stepUpModeText = Component.translatable("gui.siteration.transformer.button.step_up");
            int buttonTextX = MODE_BUTTON_X + MODE_BUTTON_WIDTH / 2;
            guiGraphics.centeredText(this.font, redstoneModeText, buttonTextX, MODE_BUTTON_REDSTONE_Y + 6, 0xFFE0E0E0);
            guiGraphics.centeredText(this.font, stepDownModeText, buttonTextX, MODE_BUTTON_STEP_DOWN_Y + 6, 0xFFE0E0E0);
            guiGraphics.centeredText(this.font, stepUpModeText, buttonTextX, MODE_BUTTON_STEP_UP_Y + 6, 0xFFE0E0E0);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (button == 0 && this.menu != null && this.minecraft != null && this.minecraft.gameMode != null) {
            int x = (this.width - this.imageWidth) / 2;
            int y = (this.height - this.imageHeight) / 2;
            int modeButtonId = getModeButtonId(mouseX, mouseY, x, y);
            if (modeButtonId >= 0) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, modeButtonId);
                return true;
            }
        }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    private int getModeButtonId(double mouseX, double mouseY, int guiLeft, int guiTop) {
        if (isHoveringButton((int) mouseX, (int) mouseY, guiLeft + MODE_BUTTON_X, guiTop + MODE_BUTTON_REDSTONE_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT)) {
            return 0;
        }
        if (isHoveringButton((int) mouseX, (int) mouseY, guiLeft + MODE_BUTTON_X, guiTop + MODE_BUTTON_STEP_DOWN_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT)) {
            return 1;
        }
        if (isHoveringButton((int) mouseX, (int) mouseY, guiLeft + MODE_BUTTON_X, guiTop + MODE_BUTTON_STEP_UP_Y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT)) {
            return 2;
        }
        return -1;
    }
}