package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.menu.producer.FluidDistributorElcMenu;
import com.miophas.singularity_iteration.common.network.FluidDistributorModePacket;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@SuppressWarnings("null")
public class mio_icif_gui_fluid_distributor_elc extends mio_icif_screen<FluidDistributorElcMenu> {

    private static final Identifier GUI_TEXTURE =
        Identifier.parse("siteration:textures/gui/gui_fluid_distributor_elc.png");

    private static final int TANK_X = 29;
    private static final int TANK_Y = 38;
    private static final int TANK_WIDTH = 55;
    private static final int TANK_HEIGHT = 47;

    private static final int MODE_BUTTON_X = 117;
    private static final int MODE_BUTTON_Y = 58;
    private static final int MODE_BUTTON_WIDTH = 18;
    private static final int MODE_BUTTON_HEIGHT = 8;

    private mio_icif_fluid_distributor_elc distributor;

    public mio_icif_gui_fluid_distributor_elc(FluidDistributorElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 184;
    }

    @Override
    protected void init() {
        super.init();
        this.inventoryLabelY = this.imageHeight - 94;

        BlockPos pos = menu.getBlockPos();
        if (pos != null && minecraft != null && minecraft.level != null) {
            BlockEntity be = minecraft.level.getBlockEntity(pos);
            if (be instanceof mio_icif_fluid_distributor_elc dist) {
                this.distributor = dist;
            }
        }
    }

    private boolean isHoveringModeButton(int screenMouseX, int screenMouseY) {
        int relX = screenMouseX - leftPos;
        int relY = screenMouseY - topPos;
        return relX >= MODE_BUTTON_X && relX <= MODE_BUTTON_X + MODE_BUTTON_WIDTH &&
               relY >= MODE_BUTTON_Y && relY <= MODE_BUTTON_Y + MODE_BUTTON_HEIGHT;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int relX = (int) mouseX - leftPos;
        int relY = (int) mouseY - topPos;
        if (relX >= MODE_BUTTON_X && relX <= MODE_BUTTON_X + MODE_BUTTON_WIDTH &&
            relY >= MODE_BUTTON_Y && relY <= MODE_BUTTON_Y + MODE_BUTTON_HEIGHT) {
            FluidDistributorElcMenu m = this.getMenu();
            if (m != null && m.getBlockPos() != null) {
                ClientPacketDistributor.sendToServer(new FluidDistributorModePacket(m.getBlockPos()));
                if (distributor != null) {
                    distributor.toggleMode();
                }
            }
        }

        return super.mouseClicked(mouseEvent, doubleClick);
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        if (distributor != null) {
            int fluidAmount = menu.getFluidAmount();
            int fluidCapacity = menu.getFluidCapacity();
            int fluidId = menu.getFluidId();
            if (fluidAmount > 0 && fluidCapacity > 0 && fluidId >= 0) {
                FluidStack displayFluid = new FluidStack(BuiltInRegistries.FLUID.byId(fluidId), fluidAmount);
                mio_icif_GuiUtils.renderFluidBar(guiGraphics, x + TANK_X, y + TANK_Y,
                    TANK_WIDTH, TANK_HEIGHT, displayFluid, fluidCapacity);
            }
        }

        if (isHoveringModeButton(mouseX, mouseY)) {
            guiGraphics.fill(x + MODE_BUTTON_X, y + MODE_BUTTON_Y,
                x + MODE_BUTTON_X + MODE_BUTTON_WIDTH, y + MODE_BUTTON_Y + MODE_BUTTON_HEIGHT,
                0x40FFFFFF);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        drawTitle(guiGraphics);
        guiGraphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);

        drawFitted(guiGraphics, this.font, Component.translatable("gui.siteration.fluid_distributor.mode_info"), 110, 47, 34, 0x2A2E33, false);

        boolean active = (distributor != null && distributor.isActive()) || menu.isActive();
        if (active) {
            drawFitted(guiGraphics, this.font, Component.translatable("gui.siteration.fluid_distributor.mode_concentrate"), 96, 71, 60, 0x2A2E33, false);
        } else {
            drawFitted(guiGraphics, this.font, Component.translatable("gui.siteration.fluid_distributor.mode_distribute"), 96, 71, 60, 0x2A2E33, false);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);

        if (isHoveringModeButton(mouseX, mouseY)) {
            guiGraphics.setTooltipForNextFrame(this.font, Component.translatable("gui.siteration.fluid_distributor.toggle_mode"), mouseX, mouseY);
        }
    }
}