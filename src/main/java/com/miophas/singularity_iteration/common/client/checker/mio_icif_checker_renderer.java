package com.miophas.singularity_iteration.common.client.checker;

import com.miophas.singularity_iteration.common.blockentity.checker.mio_icif_checker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Voltage checker renderer.
 * It renders the voltage information when the crosshair points at a voltage checker.
 */
@SuppressWarnings("null")
public class mio_icif_checker_renderer {

    /**
     * 渲染GUI事件处理
     * 在准心指向电压检测器时显示电压信息
 */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        
        // 检查是否指向方法
    if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockHitResult blockHit = (BlockHitResult) mc.hitResult;
        BlockPos pos = blockHit.getBlockPos();

        // 检查是否指向电压检测器
        if (mc.level == null) return;
        BlockEntity blockEntity = mc.level.getBlockEntity(pos);
        if (!(blockEntity instanceof mio_icif_checker checker)) {
            return;
        }

        // 获取检测到的电压和等级
        long detectedVoltage = checker.getDetectedVoltage();
        String tierName = getTierName(checker.getDetectedTier().tierIndex);
        long inputEnergy = checker.getInputEnergy();
        
        // 获取格式化的电压显示文本
        String voltageText;
        if (detectedVoltage <= 0) {
            voltageText = Component.translatable("gui.mio_icif.checker.no_voltage").getString();
        } else {
            voltageText = Component.translatable("gui.mio_icif.checker.voltage_display", 
                detectedVoltage + " EU/t", tierName).getString();
        }
        
        // 获取格式化的输入电能文本
        String inputEnergyText;
        if (inputEnergy <= 0) {
            inputEnergyText = Component.translatable("gui.mio_icif.checker.no_input").getString();
        } else {
            inputEnergyText = Component.translatable("gui.mio_icif.checker.input_energy_display", 
                inputEnergy + " EU/t").getString();
        }
        
        // 渲染文本到准心右上方
        renderVoltageText(event.getGuiGraphics(), voltageText, inputEnergyText, mc.font);
    }

    /**
     * 获取能量等级文本（LV = 能量等级1，MV = 能量等级2 ……）
     */
    private static String getTierName(int tierIndex) {
        return tierIndex < 0 ? "未知" : "能量等级" + (tierIndex + 1);
    }

    /**
     * 渲染电压文本到准心右上方
     */
    private static void renderVoltageText(GuiGraphics graphics, String voltageText, String inputEnergyText, Font font) {
        Minecraft mc = Minecraft.getInstance();

        // 获取屏幕中心（准心位置）
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;

        // 计算文本位置（准心右上方法
    int textX = centerX + 15; // 准心右侧15像素
        int textY = centerY - 10; // 准心上方10像素

        // Show the input energy only when there is an input.
    boolean hasInput = !inputEnergyText.equals(Component.translatable("gui.mio_icif.checker.no_input").getString());

        // 获取文本宽度
        int voltageWidth = font.width(voltageText);
        int maxWidth = voltageWidth;
        if (hasInput) {
            int inputWidth = font.width(inputEnergyText);
            maxWidth = Math.max(voltageWidth, inputWidth);
        }

        // Draw the background (semi-transparent black).
    int bgHeight = hasInput ? font.lineHeight * 2 + 6 : font.lineHeight + 4; // Set the height by whether there is an input.
    graphics.fill(textX - 2, textY - 2, textX + maxWidth + 2, textY + bgHeight, 0xAA000000);

        // 绘制电压文本（白色）
        graphics.drawString(font, voltageText, textX, textY, 0xFFFFFF);

        // 绘制输入电能文本（绿色）- 仅当有输入时显示
        if (hasInput) {
            graphics.drawString(font, inputEnergyText, textX, textY + font.lineHeight + 2, 0x55FF55);
        }
    }
}