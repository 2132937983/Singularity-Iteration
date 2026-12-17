package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.ReactorCoolantInjectorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The two coolant injectors: nine slots of coolant, and what is in reserve. */
@OnlyIn(Dist.CLIENT)
public class CoolantInjectorScreen<T extends ReactorCoolantInjectorMenu> extends CalmScreen<T> {

    public CoolantInjectorScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        energy(29, 37, menu.energy, menu.maxEnergy);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        centred(g, Component.literal(percent(share(menu.energy, menu.maxEnergy))), x + 34, y + 54, 50, MUTED);
        if (menu.reserveCount.get() > 0)
            drawFitted(g, font, Component.translatable("gui.mio_icif.reactor_coolant_injector.reserve", menu.reserveCount.get()), x + 122, y + 40, 48, MUTED, false);
    }
}
