package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.PriorityDistributor;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** The weighted fluid distributor. */
public class WeightedFluidDistributorElcMenu extends ElectricMenu<mio_icif_weighted_fluid_distributor_elc> {

    public static final int FLUID_INPUT_SLOT = 0, FLUID_OUTPUT_SLOT = 1;

    /** {@link PriorityDistributor#code}: the block entity's own data reaches a client only with its chunk. */
    public final Value order = value(m -> PriorityDistributor.code(m.getPriority()));
    public final Tank fluid = tank(mio_icif_weighted_fluid_distributor_elc::getFluidTank);

    public WeightedFluidDistributorElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (mio_icif_weighted_fluid_distributor_elc) null);
        blockPos = opened.readBlockPos();
    }

    public WeightedFluidDistributorElcMenu(int id, Inventory inventory, @Nullable mio_icif_weighted_fluid_distributor_elc machine) {
        super(mio_icif_menus.WEIGHTED_FLUID_DISTRIBUTOR_ELC_MENU_TYPE.get(), id, inventory, machine, 2);
        slot(FLUID_INPUT_SLOT, 8, 108, stack -> stack.getCapability(Capabilities.FluidHandler.ITEM) != null);
        output(FLUID_OUTPUT_SLOT, 152, 108);
        player(inventory, 129, 187);
    }
}
