package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.IndustrialWorkbenchMenu;
import com.miophas.singularity_iteration.common.network.WorkbenchClearPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

/** The industrial workbench: the hammer, the cutter, the grid with its key to clear it, and the 18 slots that refill it. */
@OnlyIn(Dist.CLIENT)
public class IndustrialWorkbenchScreen extends CalmScreen<IndustrialWorkbenchMenu> {

    private static final String[] CROSS = {"#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#"};

    public IndustrialWorkbenchScreen(IndustrialWorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 228);
    }

    @Override
    protected void init() {
        super.init();
        SiButton clear = new SiButton(leftPos + 13, topPos + 63, 11, 11, Component.empty(), key -> PacketDistributor.sendToServer(new WorkbenchClearPacket())) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                icon(g, getX(), getY(), 11, CROSS, false, isHoveredOrFocused(), active);
            }
        };
        clear.setTooltip(Tooltip.create(Component.translatable("gui.mio_icif.industrial_workbench.clear")));
        addRenderableWidget(clear);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        VanillaFrame.arrow(g, x + 44, y + 18, 0);
        VanillaFrame.arrow(g, x + 128, y + 18, 0);
        VanillaFrame.arrow(g, x + 92, y + 62, 0);
    }
}
