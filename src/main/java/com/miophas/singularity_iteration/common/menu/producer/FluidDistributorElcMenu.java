package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** The fluid distributor. */
public class FluidDistributorElcMenu extends ElectricMenu<mio_icif_fluid_distributor_elc> {

    public final Value active = flag(mio_icif_fluid_distributor_elc::isActive);
    public final Tank fluid = tank(mio_icif_fluid_distributor_elc::getFluidTank);

    /** Where the machine is; the screen asks before the first numbers arrive. */
    public final BlockPos blockPos;

    public FluidDistributorElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) { this(id, inventory, null, opened.readBlockPos()); }

    public FluidDistributorElcMenu(int id, Inventory inventory, mio_icif_fluid_distributor_elc machine) { this(id, inventory, machine, machine.getBlockPos()); }

    private FluidDistributorElcMenu(int id, Inventory inventory, @Nullable mio_icif_fluid_distributor_elc machine, BlockPos pos) {
        super(mio_icif_menus.FLUID_DISTRIBUTOR_ELC_MENU_TYPE.get(), id, inventory, machine, 2);
        blockPos = pos;
        slot(0, 9, 54, stack -> stack.getCapability(Capabilities.FluidHandler.ITEM) != null);
        output(1, 9, 72);
        player(inventory, 102, 160);
    }
}
