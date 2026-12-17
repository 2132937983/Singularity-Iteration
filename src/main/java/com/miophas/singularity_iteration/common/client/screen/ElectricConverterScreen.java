package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu.Value;
import com.miophas.singularity_iteration.common.menu.huentity.HeatGeneratorElcMenu;
import com.miophas.singularity_iteration.common.menu.kuentity.KineticGeneratorElcMenu;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The electric heat generator and the electric kinetic generator: a battery, ten parts that each add to the output, the output. */
@OnlyIn(Dist.CLIENT)
public class ElectricConverterScreen<T extends ElectricMenu<?>> extends CalmScreen<T> {

    private final Value output, most;
    private final String unit;

    public static ElectricConverterScreen<HeatGeneratorElcMenu> heat(HeatGeneratorElcMenu m, Inventory inventory, Component title) {
        return new ElectricConverterScreen<>(m, inventory, title, m.transmitHeat, m.maxHeatEmittedPerTick, " HU/t", "mio_icif:resource/item_coil",
            () -> Component.translatable("gui.mio_icif.heat_generator_elc.insert_coil"));
    }

    public static ElectricConverterScreen<KineticGeneratorElcMenu> kinetic(KineticGeneratorElcMenu m, Inventory inventory, Component title) {
        return new ElectricConverterScreen<>(m, inventory, title, m.kineticGeneration, m.maxKineticGeneration, " KU/t", "mio_icif:resource/item_motor",
            () -> Component.translatable("item.mio_icif.resource.item_motor"));
    }

    private ElectricConverterScreen(T menu, Inventory inventory, Component title, Value output, Value most, String unit, String part, Supplier<Component> hint) {
        super(menu, inventory, title, 176, 166);
        this.output = output;
        this.most = most;
        this.unit = unit;
        energy(12, 47, menu.energy, menu.maxEnergy);
        wants(1, 10, ProcessInstrumentScreen.itemOf(part), hint);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        Component now = Component.literal(output.get() + unit);
        VanillaFrame.bigText(g, now, x + 44, y + 66, TITLE);
        int room = 168 - (44 + 2 * font.width(now) + 6);
        if (most.get() > 0 && room > 20)
            drawFittedRight(g, font, Component.translatable("gui.mio_icif.max").append(" " + most.get() + unit), x + 168, y + 70, room, MUTED, false);
    }
}
