package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** The fluid regulator. */
public class FluidRegulatorElcMenu extends ElectricMenu<mio_icif_fluid_regulator_elc> {

    /** The mB it passes on, a second (mode 0) or a tick (mode 1). */
    public final Value outputmb = value(mio_icif_fluid_regulator_elc::getOutputmb), mode = value(mio_icif_fluid_regulator_elc::getMode);
    public final Tank fluid = tank(mio_icif_fluid_regulator_elc::getFluidTank);

    /** Where the machine is; the screen asks before the first numbers arrive. */
    public final BlockPos blockPos;

    public FluidRegulatorElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) { this(id, inventory, null, opened.readBlockPos()); }

    public FluidRegulatorElcMenu(int id, Inventory inventory, mio_icif_fluid_regulator_elc machine) { this(id, inventory, machine, machine.getBlockPos()); }

    private FluidRegulatorElcMenu(int id, Inventory inventory, @Nullable mio_icif_fluid_regulator_elc machine, BlockPos pos) {
        super(mio_icif_menus.FLUID_REGULATOR_ELC_MENU_TYPE.get(), id, inventory, machine, 3);
        blockPos = pos;
        battery(0, 8, 57);
        slot(1, 58, 53, stack -> stack.getCapability(Capabilities.FluidHandler.ITEM) != null);
        output(2, 58, 71);
        player(inventory, 102, 160);
    }
}
