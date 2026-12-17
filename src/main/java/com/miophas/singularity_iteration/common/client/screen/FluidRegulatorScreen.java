package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.FluidRegulatorElcMenu;
import com.miophas.singularity_iteration.common.network.FluidRegulatorFlowRatePacket;
import com.miophas.singularity_iteration.common.network.FluidRegulatorModePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

/** The fluid regulator: its tank and the amount it lets through, set digit by digit. */
@OnlyIn(Dist.CLIENT)
public class FluidRegulatorScreen extends CalmScreen<FluidRegulatorElcMenu> {

    private static final int DIGITS_X = 103, DIGIT_W = 16, UP_Y = 22, DOWN_Y = 54;
    private static final int[] STEPS = {1000, 100, 10, 1};
    private static final int PER_TICK = 1001, PER_SECOND = 1002;
    private SiButton unit;

    public FluidRegulatorScreen(FluidRegulatorElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 184);
        energy(12, 40, menu.energy, menu.maxEnergy);
        tank(79, 22, 18, 67, menu.fluid);
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < STEPS.length; i++) {
            int step = STEPS[i], x = leftPos + DIGITS_X + i * DIGIT_W;
            addRenderableWidget(new SiButton(x, topPos + UP_Y, DIGIT_W - 1, 12, Component.literal("+"), b -> change(step)));
            addRenderableWidget(new SiButton(x, topPos + DOWN_Y, DIGIT_W - 1, 12, Component.literal("\u2212"), b -> change(-step)));
        }
        unit = addRenderableWidget(new SiButton(leftPos + DIGITS_X, topPos + 73, 4 * DIGIT_W - 1, 16, Component.empty(), b -> {
            boolean tick = menu.mode.get() == 0;
            menu.mode.show(tick ? 1 : 0);
            if (menu.blockPos != null) PacketDistributor.sendToServer(new FluidRegulatorModePacket(menu.blockPos, tick ? PER_TICK : PER_SECOND));
        }));
        containerTick();
    }

    private void change(int by) {
        menu.outputmb.show(Math.clamp(menu.outputmb.get() + by, 0, 1000));
        if (menu.blockPos != null) PacketDistributor.sendToServer(new FluidRegulatorFlowRatePacket(menu.blockPos, by));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        unit.setMessage(Component.literal("mB ").append(Component.translatable("gui.mio_icif.fluid_regulator." + (menu.mode.get() == 0 ? "per_second" : "per_tick"))));
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        for (int i = 0; i < STEPS.length; i++)
            bigCentred(g, Component.literal(String.valueOf(menu.outputmb.get() / STEPS[i] % 10)), x + DIGITS_X + i * DIGIT_W + 8, y + 37, menu.outputmb.get() >= STEPS[i] ? TITLE : MUTED);
    }
}
