package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WaterPhysics;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.item.IKineticRotor;
import java.util.function.ToLongFunction;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The water kinetic generator. */
public class WaterKineticGeneratorMenu extends MachineMenu<mio_icif_Water_Kinetic_Generator> {
    /** 0.1.11.181: the rotor at the hub of the disc (its centre at 37, 45 in WaterRotorScreen). */
    public static final int ROTOR_X = 29, ROTOR_Y = 37;
    /** KU/t now and over time, what the wake of others leaves in thousandths. */
    public final Value output = value(mio_icif_Water_Kinetic_Generator::getCurrentKineticOutput), meanOutput = value(mio_icif_Water_Kinetic_Generator::getMeanOutput),
        wake = value(m -> Math.round(m.getWakeFactor() * 1000));
    public final Value durability = value(mio_icif_Water_Kinetic_Generator::getRotorDurability), maxDurability = value(mio_icif_Water_Kinetic_Generator::getRotorMaxDurability);
    /** In natural water; where it comes from ({@link WaterPhysics.Source}) and its speed there in thousandths. */
    public final Value inWater = flag(mio_icif_Water_Kinetic_Generator::isInNaturalWater), source = value(m -> m.getSource().ordinal()),
        current = value(m -> m.getLevel() == null ? 0 : Math.round(1000 * WaterPhysics.biomeSpeed(m.getLevel(), m.getBlockPos(), m.getSource())));
    /** The rotor's disc: its diameter, its cells and those in water, the water's mean speed there in thousandths, and each cell ({@link WaterPhysics#unpack}). */
    public final Value diameter = disc(d -> d.diameter()), discCells = disc(d -> d.discCells()), waterCells = disc(d -> d.waterCells()),
        speed = disc(d -> Math.round(d.meanSpeed() * 1000));
    public final Values cells = values(WaterPhysics.PACKED, m -> {
        int[] packed = new int[WaterPhysics.PACKED];
        if (m.getDisc() != null) for (int i = 0; i < packed.length; i++) packed[i] = WaterPhysics.pack(m.getDisc().cells(), i);
        return packed;
    });
    public final Value moonPhase = value(m -> m.getLevel() == null ? 0 : m.getLevel().getMoonPhase()),
        dayTime = value(m -> m.getLevel() == null ? 0 : Math.floorMod(m.getLevel().getDayTime(), 24000L));

    public WaterKineticGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public WaterKineticGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_Water_Kinetic_Generator machine) {
        super(mio_icif_menus.WATER_KINETIC_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 1);
        slot(0, ROTOR_X, ROTOR_Y, stack -> stack.getItem() instanceof IKineticRotor && !stack.is(mio_icif_items.ROTOR_WOOD.get()));
        player(inventory, 162, 220);
    }

    private Value disc(ToLongFunction<WaterPhysics.Disc> read) { return value(m -> m.getDisc() == null ? 0 : read.applyAsLong(m.getDisc())); }
}
