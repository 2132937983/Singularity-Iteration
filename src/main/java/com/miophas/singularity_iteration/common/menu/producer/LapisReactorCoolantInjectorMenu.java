package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_lapis_reactor_coolant_injector;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** Menu of the Lapis Coolant Injector; see {@link ReactorCoolantInjectorMenu}. */
public class LapisReactorCoolantInjectorMenu extends ReactorCoolantInjectorMenu {
    public LapisReactorCoolantInjectorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public LapisReactorCoolantInjectorMenu(int id, Inventory inventory, @Nullable mio_icif_lapis_reactor_coolant_injector machine) {
        super(mio_icif_menus.LAPIS_REACTOR_COOLANT_INJECTOR_MENU_TYPE.get(), id, inventory, machine);
    }
}
