package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WindRoseBuffer;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.item.rotors.mio_icif_rotor;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The wind kinetic generator. */
public class WindKineticGeneratorMenu extends MachineMenu<mio_icif_Wind_Kinetic_Generator> {
    /** 0.1.11.181: the rotor at the hub of the drawn turbine. */
    public static final int SLOT_X = 16, SLOT_Y = 22;
    /** One of the block entity's STATUS_ values; KU/t; the rotor's life in percent, -1 without one. */
    public final Value status = value(mio_icif_Wind_Kinetic_Generator::getStatus), output = value(mio_icif_Wind_Kinetic_Generator::getCurrentKineticOutput),
        rotorHealth = value(mio_icif_Wind_Kinetic_Generator::getRotorHealthPercent);
    /** The wind that drives it and the wind of the world, where that comes from and where the rotor looks (degrees). */
    public final Value wind = value(mio_icif_Wind_Kinetic_Generator::getWindStrength), worldWind = value(mio_icif_Wind_Kinetic_Generator::getRawWind),
        bearing = value(mio_icif_Wind_Kinetic_Generator::getWindBearing), facing = value(mio_icif_Wind_Kinetic_Generator::getFacingBearing);
    /** What its direction, the wake of others and blocks in front leave, thousandths. */
    public final Value facingFactor = value(m -> Math.round(m.getFacingFactor() * 1000)), wakeFactor = value(m -> Math.round(m.getWakeFactor() * 1000)),
        openFactor = value(m -> Math.round(m.getObstructionFactor() * 1000));
    public final Value stormProtection = flag(mio_icif_Wind_Kinetic_Generator::hasStormProtection);
    /** See {@link WindRoseBuffer#data}. */
    public final Values rose = values(WindRoseBuffer.DATA_INTS, m -> m.getRose().data());

    public WindKineticGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public WindKineticGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_Wind_Kinetic_Generator machine) {
        super(mio_icif_menus.WIND_KINETIC_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 1);
        slot(0, SLOT_X, SLOT_Y, stack -> stack.getItem() instanceof mio_icif_rotor);
        player(inventory, 162, 220);
    }

    /** Button 0: storm protection on or off. */
    @Override
    protected boolean pressed(mio_icif_Wind_Kinetic_Generator machine, Player player, int button) {
        if (button != 0) return false;
        machine.toggleStormProtection();
        return true;
    }
}
