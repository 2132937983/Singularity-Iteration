package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.HeatRigs;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu.Value;
import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceAdvancedMenu;
import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceMenu;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The blast furnace and the advanced one: ore from the left, compressed air from below, the metal and the slag on the right. */
@OnlyIn(Dist.CLIENT)
public class BlastFurnaceScreen<T extends MachineMenu<?>> extends WorkshopScreen<T> {

    private final Value heat, maxHeat, progress, maxProgress, air, airCapacity;

    public static BlastFurnaceScreen<BlastFurnaceMenu> plain(BlastFurnaceMenu m, Inventory inventory, Component title) {
        return new BlastFurnaceScreen<>(m, inventory, title, m.heat, m.maxHeat, m.progress, m.maxProgress, m.airAmount, m.airCapacity);
    }

    public static BlastFurnaceScreen<BlastFurnaceAdvancedMenu> advanced(BlastFurnaceAdvancedMenu m, Inventory inventory, Component title) {
        return new BlastFurnaceScreen<>(m, inventory, title, m.heat, m.maxHeat, m.progress, m.maxProgress, m.airAmount, m.airCapacity);
    }

    private BlastFurnaceScreen(T menu, Inventory inventory, Component title, Value heat, Value maxHeat, Value progress, Value maxProgress, Value air, Value airCapacity) {
        super(menu, inventory, title, HEIGHT);
        this.heat = heat;
        this.maxHeat = maxHeat;
        this.progress = progress;
        this.maxProgress = maxProgress;
        this.air = air;
        this.airCapacity = airCapacity;
        wants(3, 1, SlotSilhouettes.forType(SlotType.FLUID_INPUT), () -> mio_icif_fluids.AIR.get().getFluidType().getDescription());
        work(84, 20, 28, 54, progress, maxProgress);
        hover(9, 20, 13, 54, () -> List.of(mio_icif_fluids.AIR.get().getFluidType().getDescription(), amount(air.get(), airCapacity.get(), "mB")));
        hover(129, 21, 25, 25, () -> heatTip(heat, maxHeat));
    }

    private static List<Component> heatTip(Value heat, Value maxHeat) {
        Component now = Component.translatable("gui.mio_icif.gauge.heat", Quantity.exact(heat.get()), Quantity.exact(maxHeat.get()));
        return heat.get() >= maxHeat.get() ? List.of(now) : List.of(now, Component.translatable("gui.mio_icif.blast_furnace.needs_heat"));
    }

    private boolean hot() { return heat.get() >= maxHeat.get(); }
    private boolean running() { return hot() && air.get() > 0 && progress.get() > 0 && halted() == null; }

    @Override protected Bay.Era era() { return Bay.Era.FORGE; }
    @Override protected boolean working() { return running(); }
    @Override protected double done() { return share(progress, maxProgress); }

    @Override
    protected void machine(Rig r, Motion m) {
        HeatRigs.blast(r, m, share(air, airCapacity), share(heat, maxHeat), running() ? done() : 0, running() || air.get() > 0 && heat.get() > 0 && !hot());
    }

    /** How far the charge is; before that, how warm the furnace is. */
    @Override protected Component headline() { return Component.literal(percent(running() ? done() : share(heat, maxHeat))); }
    @Override protected double share() { return share(heat, maxHeat); }
    @Override protected Component figures() { return amount(heat.get(), maxHeat.get(), "HU"); }

    @Override
    protected Component detail() {
        return Component.translatable("gui.mio_icif.blast_furnace.air_line", Quantity.exact(air.get()));
    }
}
