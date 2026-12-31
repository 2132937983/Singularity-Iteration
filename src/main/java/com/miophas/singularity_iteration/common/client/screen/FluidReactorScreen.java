package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.menu.generator.ReactorGuideMenu;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.generator.FluidReactorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** The fluid reactor and the steam reactor: the 6 x 9 grid between the cold and the hot tank, the heat line, SCRAM and the config card. */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class FluidReactorScreen extends CalmScreen<FluidReactorMenu> {

    // 0.1.11.76: the config card controls in the left column below the reactor grid: the card slot (menu CARD_SLOT_X/Y),
    // then the three buttons under it
    private static final int CARD_BUTTON_X = FluidReactorMenu.CARD_SLOT_X + 1, CARD_BUTTON_Y = FluidReactorMenu.CARD_SLOT_Y + 21;
    private final ReactorCardPanel card;

    public FluidReactorScreen(FluidReactorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 212, 243);
        tank(7, 45, 18, 66, () -> held(menu.inputCoolantKind.get(), true, menu.inputFluidAmount.get()), menu.inputFluidCapacity::get, Component.translatable("gui.mio_icif.gauge.empty"));
        tank(187, 45, 18, 66, () -> held(menu.outputCoolantKind.get(), false, menu.outputFluidAmount.get()), menu.outputFluidCapacity::get, Component.translatable("gui.mio_icif.gauge.empty"));
        this.card = new ReactorCardPanel(menu, new int[][] {{CARD_BUTTON_X, CARD_BUTTON_Y}, {CARD_BUTTON_X, CARD_BUTTON_Y + 17},
            {CARD_BUTTON_X, CARD_BUTTON_Y + 34}}, 0xA08B8B8B);
    }

    private static FluidStack held(int kind, boolean cold, int amount) { return amount <= 0 ? FluidStack.EMPTY : new FluidStack(coolantFluid(kind, cold), amount); }

    @Override
    protected void drawMachine(GuiGraphics g, int x, int y) {
        VanillaFrame.inset(g, x + PANEL_X0 - 1, y + PANEL_Y0 - 1, PANEL_X1 - PANEL_X0 + 2, PANEL_Y1 - PANEL_Y0 + 2, 0xFF16191D);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        card.drawButtons(g, x, y, pointerX, pointerY);
        card.drawGhosts(g, x, y);
    }

    // the line of text in the dark panel under the grid
    private static final int INFO_TEXT_X = 9;
    private static final int INFO_TEXT_Y = 138;
    private static final int PANEL_X0 = 7, PANEL_Y0 = 137, PANEL_X1 = 205, PANEL_Y1 = 147;
    private static final int OUTPUT_INK = 0xFF8FE9FF;

    /** 按冷媒下标取冷/热流体（0 = 冷却液，1 = 水；其余按冷却液处理）。 */
    private static Fluid coolantFluid(int kind, boolean cold) {
        return switch (kind) {
            case 1 -> cold ? Fluids.WATER : mio_icif_fluids.HOTWATER.get();
            case 2 -> cold ? Fluids.WATER : mio_icif_fluids.STEAM.get();   // 0.1.10.36: steam reactor
            default -> cold ? mio_icif_fluids.COOLANT.get() : mio_icif_fluids.HOTCOOLANT.get();
        };
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);

        int heat = menu.currentHeat.get();
        int maxHeat = menu.maxHeat.get();
        int heatOutput = menu.heatOutput.get();

        float heatFraction = maxHeat > 0 ? Math.max(0F, Math.min(1F, heat / (float) maxHeat)) : 0F;
        // 0.1.11.76: for a few seconds after a config card button, its result takes the panel
        Component cardStatus = card.status();
        if (cardStatus != null) {
            drawFitted(guiGraphics, this.font, cardStatus, INFO_TEXT_X, INFO_TEXT_Y, PANEL_X1 - 2 - INFO_TEXT_X,
                card.statusBad() ? 0xFFFFB26A : 0xFFB8FFB0, true);
            drawScramRow(guiGraphics, mouseX, mouseY);
            card.drawMismatches(guiGraphics);
            return;
        }
        // 0.1.10.39: a reactor that makes nothing says why (off without a redstone signal, stopped, on hold) in place of the output
        String statusKey = mio_icif_nuclear_reactor_generator.statusKey(menu.status.get());
        Component outputLine = statusKey != null ? Component.translatable(statusKey)
            : Component.translatable("gui.mio_icif.reactor.heat_output", Quantity.exact(heatOutput));
        int outputMax = (PANEL_X1 - PANEL_X0) / 2 - 4;
        int outputWidth = Math.min(this.font.width(outputLine), outputMax);
        drawFittedRight(guiGraphics, this.font, outputLine, PANEL_X1 - 2, INFO_TEXT_Y, outputMax, statusKey != null ? 0xFFFF7A6A : OUTPUT_INK, true);
        drawFitted(guiGraphics, this.font, Component.translatable("gui.mio_icif.nuclear_reactor.heat", Quantity.exact(heat), Quantity.exact(maxHeat)),
            INFO_TEXT_X, INFO_TEXT_Y, PANEL_X1 - 2 - outputWidth - 8 - INFO_TEXT_X, heatInk(heatFraction), true);
        drawScramRow(guiGraphics, mouseX, mouseY);
        card.drawMismatches(guiGraphics);
    }

    @Override
    protected boolean ownTooltip(GuiGraphics g, int mouseX, int mouseY) {
        List<Component> lines = card.tooltip(leftPos, topPos, mouseX, mouseY, hoveredSlot);
        if (lines == null) return false;
        g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        return true;
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        return card.withMismatch(super.getTooltipFromContainerItem(stack), hoveredSlot);
    }

    // ---- 0.1.11.21: SCRAM, reset and the trip setpoint (the same controls as the generator's control room) -------------
    private static final int SCRAM_Y = 149;
    private static final int[][] SCRAM_BUTTONS = {{7, SCRAM_Y, 40, 10, 10}, {50, SCRAM_Y, 40, 10, 11}, {120, SCRAM_Y, 10, 10, 12}, {195, SCRAM_Y, 10, 10, 13}};

    private void drawScramRow(GuiGraphics g, int mouseX, int mouseY) {
        String[] text = {"SCRAM", Component.translatable("gui.mio_icif.reactor.control.reset").getString(), "-", "+"};
        for (int i = 0; i < SCRAM_BUTTONS.length; i++) {
            int[] b = SCRAM_BUTTONS[i];
            boolean hover = mouseX >= leftPos + b[0] && mouseX < leftPos + b[0] + b[2] && mouseY >= topPos + b[1] && mouseY < topPos + b[1] + b[3];
            if (i == 0) SiButton.danger(g, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, Component.literal(text[i]), hover);
            else SiButton.draw(g, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, Component.literal(text[i]), false, hover, true);
        }
        int sp = menu.setpoint.get();
        Component spText = sp >= mio_icif_nuclear_reactor_generator.MAX_SETPOINT
            ? Component.translatable("gui.mio_icif.reactor.control.setpoint_off") : Component.translatable("gui.mio_icif.reactor.control.setpoint", sp + "%");
        drawFitted(g, this.font, spText, 133, SCRAM_Y + 1, 60, menu.tripped.on() ? SiGuiTheme.BAD : SiGuiTheme.INK, false);
    }

    @Override
    protected void init() {
        super.init();
        dial(120, SCRAM_Y, 85, 10, ReactorGuideMenu.SETPOINT, ReactorControlScreen.SETPOINT_STEP, () -> true);
    }

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        out.add(SCRAM_BUTTONS);
        card.spots(out);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (card.mouseClicked(leftPos, topPos, mouseX, mouseY, button)) return true;   // 0.1.11.76
        if (button == 0 && this.minecraft != null && this.minecraft.gameMode != null) {
            int left = (this.width - this.imageWidth) / 2, top = (this.height - this.imageHeight) / 2;
            for (int[] b : SCRAM_BUTTONS)
                if (mouseX >= left + b[0] && mouseX < left + b[0] + b[2] && mouseY >= top + b[1] && mouseY < top + b[1] + b[3]) {
                    UiSound.play(b[4] == 11 ? mio_icif_sounds.UI_RESET : mio_icif_sounds.UI_CLICK);
                    if (b[4] >= 12) step(ReactorGuideMenu.SETPOINT, (b[4] == 12 ? -1 : 1) * ReactorControlScreen.SETPOINT_STEP * Steps.factor());
                    else press(b[4]);
                    return true;
                }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 热量文字颜色：低于 50 % 为浅绿，低于 85 % 为琥珀色，其余为红色。 */
    static int heatInk(float fraction) {
        return fraction < 0.5F ? 0xFFB8FFB0 : fraction < 0.85F ? 0xFFFFD36A : 0xFFFF7A6A;
    }
}