package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The neutron polymerizer. */
public class NeutronPolymerizerMenu extends ElectricMenu<mio_icif_neutron_polymerizer> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;
    public static final int INPUT_X = 12, INPUT_Y = 19, OUTPUT_X = 150, OUTPUT_Y = 30, BATTERY_X = 12, BATTERY_Y = 41;

    /** The ticks done of the job and all of them; the stage at work and the tick it starts at. */
    public final Value progress = value(m -> (long) Math.floor(m.getJobProgress())), maxProgress = value(mio_icif_neutron_polymerizer::getJobTicks),
        stage = value(mio_icif_neutron_polymerizer::getStage), stageStart = value(mio_icif_neutron_polymerizer::getStageStart);
    public final Value rampPermille = value(m -> Math.round(m.getRamp() * 1000)), speedPermille = value(m -> Math.round(m.getProgressPerTick() * m.speedFactor() * 1000)),
        power = value(m -> m.isWorking() ? m.getEffectiveEnergyPerTick() : 0), radiationRadius = value(mio_icif_neutron_polymerizer::getRadiationRadius);
    /** The item id of the chosen product, -1 for none. */
    public final Value target = value(m -> m.getTarget() == null ? -1 : BuiltInRegistries.ITEM.getId(m.getTarget()));

    public NeutronPolymerizerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public NeutronPolymerizerMenu(int id, Inventory inventory, @Nullable mio_icif_neutron_polymerizer machine) {
        super(mio_icif_menus.NEUTRON_POLYMERIZER_MENU_TYPE.get(), id, inventory, machine, 7);
        input(0, INPUT_X, INPUT_Y);
        battery(2, BATTERY_X, BATTERY_Y);
        output(1, OUTPUT_X, OUTPUT_Y);
        upgrades(3, 4);
        player(inventory, 160, 218);
    }

    @Override protected boolean pressed(mio_icif_neutron_polymerizer machine, Player player, int button) { return button == 0 && machine.cycleTarget(); }
}
