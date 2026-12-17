package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** A fluid port with one upgrade slot: the fluid reactor's, and since 0.1.10.39 the Steam Tunnel's. */
public class ReactorFluidPortMenu extends MachineMenu<BlockEntity> {

    /** A block entity whose menu this is. */
    public interface Host {
        MachineItemHandler getItemHandler();
    }

    public ReactorFluidPortMenu(int id, Inventory inventory) { this(id, inventory, null); }

    /** @param port a {@link Host} */
    public ReactorFluidPortMenu(int id, Inventory inventory, @Nullable BlockEntity port) {
        super(mio_icif_menus.REACTOR_FLUID_PORT_MENU_TYPE.get(), id, inventory, port, machine -> ((Host) machine).getItemHandler(), 1);
        input(0, 80, 43);
        player(inventory, 84, 142);
    }
}
