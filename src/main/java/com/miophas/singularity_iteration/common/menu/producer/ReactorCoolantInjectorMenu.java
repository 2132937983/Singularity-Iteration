package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.AbstractReactorCoolantInjector;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/** The two coolant injectors: nine slots of coolant and the upgrades. */
public abstract class ReactorCoolantInjectorMenu extends ElectricMenu<AbstractReactorCoolantInjector> {
    public static final int GRID_X = 62, GRID_Y = 17;

    public final Value reserveCount = value(AbstractReactorCoolantInjector::getReserveCoolantCount);

    protected ReactorCoolantInjectorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable AbstractReactorCoolantInjector machine) {
        super(type, id, inventory, machine, AbstractReactorCoolantInjector.SLOT_COUNT);
        for (int i = 0; i < 9; i++) input(i, GRID_X + i % 3 * 18, GRID_Y + i / 3 * 18);
        upgrades(AbstractReactorCoolantInjector.UPGRADE_SLOT_START, AbstractReactorCoolantInjector.UPGRADE_SLOT_COUNT);
        player(inventory, 84, 142);
    }
}
