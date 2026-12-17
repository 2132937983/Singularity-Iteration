package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** The weighted fluid distributor. */
public class WeightedFluidDistributorElcMenu extends ElectricMenu<mio_icif_weighted_fluid_distributor_elc> {

    public static final int FLUID_INPUT_SLOT = 0, FLUID_OUTPUT_SLOT = 1;

    private final Value facing = value(m -> m.getFacing().get3DDataValue());
    public final Tank fluid = tank(mio_icif_weighted_fluid_distributor_elc::getFluidTank);

    /** Where the machine is; the screen asks before the first numbers arrive. */
    public final BlockPos blockPos;

    public WeightedFluidDistributorElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) { this(id, inventory, null, opened.readBlockPos()); }

    public WeightedFluidDistributorElcMenu(int id, Inventory inventory, mio_icif_weighted_fluid_distributor_elc machine) { this(id, inventory, machine, machine.getBlockPos()); }

    private WeightedFluidDistributorElcMenu(int id, Inventory inventory, @Nullable mio_icif_weighted_fluid_distributor_elc machine, BlockPos pos) {
        super(mio_icif_menus.WEIGHTED_FLUID_DISTRIBUTOR_ELC_MENU_TYPE.get(), id, inventory, machine, 2);
        blockPos = pos;
        slot(FLUID_INPUT_SLOT, 8, 108, stack -> stack.getCapability(Capabilities.FluidHandler.ITEM) != null);
        output(FLUID_OUTPUT_SLOT, 152, 108);
        player(inventory, 129, 187);
    }

    public Direction getFacing() { return Direction.from3DDataValue(facing.get()); }
}
