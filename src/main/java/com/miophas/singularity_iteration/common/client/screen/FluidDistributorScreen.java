package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.FluidDistributorElcMenu;
import com.miophas.singularity_iteration.common.network.FluidDistributorModePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

/** The fluid distributor: its tank, and whether it shares out to all sides or gathers from them. */
@OnlyIn(Dist.CLIENT)
public class FluidDistributorScreen extends CalmScreen<FluidDistributorElcMenu> {

    private static final String K = "gui.mio_icif.fluid_distributor.";
    private SiButton mode;

    public FluidDistributorScreen(FluidDistributorElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 184);
        tank(32, 22, 48, 68, menu.fluid);
        wants(0, "mio_icif:cell/item_cell_empty");
    }

    @Override
    protected void init() {
        super.init();
        mode = addRenderableWidget(new SiButton(leftPos + 88, topPos + 34, 80, 16, Component.empty(), b -> {
            if (menu.blockPos != null) PacketDistributor.sendToServer(new FluidDistributorModePacket(menu.blockPos));
        }));
        mode.setTooltip(Tooltip.create(Component.translatable(K + "toggle_mode")));
        containerTick();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        mode.setMessage(Component.translatable(K + (menu.active.on() ? "mode_concentrate" : "mode_distribute")));
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        g.drawString(font, Component.translatable(K + "mode_info"), x + 88, y + 23, MUTED, false);
        int line = y + 55;
        for (var part : font.split(Component.translatable(K + (menu.active.on() ? "concentrate.desc" : "distribute.desc")), 80)) {
            if (line > y + 84) break;
            g.drawString(font, part, x + 88, line, MUTED, false);
            line += 10;
        }
    }
}
