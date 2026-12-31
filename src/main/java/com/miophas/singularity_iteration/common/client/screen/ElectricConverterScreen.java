package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu.Value;
import com.miophas.singularity_iteration.common.menu.huentity.HeatGeneratorElcMenu;
import com.miophas.singularity_iteration.common.menu.kuentity.KineticGeneratorElcMenu;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The electric heat generator and the electric kinetic generator: a battery, ten parts that each add to the output, the output. */
@OnlyIn(Dist.CLIENT)
public class ElectricConverterScreen<T extends ElectricMenu<?>> extends WorkshopScreen<T> {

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
        super(menu, inventory, title, HEIGHT);
        this.output = output;
        this.most = most;
        this.unit = unit;
        energyHover(9, 21, 13, 32, menu.energy, menu.maxEnergy);
        wants(1, 10, ProcessInstrumentScreen.itemOf(part), hint);
    }

    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected boolean working() { return output.get() > 0; }

    @Override
    protected void machine(Rig r, Motion m) {
        if (menu instanceof HeatGeneratorElcMenu) HeatRigs.resistance(r, m, share(output, most), share(menu.energy, menu.maxEnergy));
        else HeatRigs.motors(r, m, share(menu.energy, menu.maxEnergy));
    }

    @Override protected Component headline() { return Component.literal(Quantity.exact(output.get()) + unit); }

    @Override
    protected Component detail() {
        return Component.translatable("gui.mio_icif.max").append(" " + Quantity.exact(most.get()) + unit);
    }
}
