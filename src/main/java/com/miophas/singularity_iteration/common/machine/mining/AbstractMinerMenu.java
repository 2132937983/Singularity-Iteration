package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.common.machine.MinerState;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/** What the screens of both miners read (0.1.11.253). */
public abstract class AbstractMinerMenu<E extends AbstractMinerBlockEntity> extends ElectricMenu<E> {

    private final Values readings = values(MinerStateProvider.READINGS, AbstractMinerBlockEntity::readings);

    protected AbstractMinerMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, int size) { super(type, id, inventory, machine, size); }

    /** A reading, see {@link MinerStateProvider#readings}. */
    public int reading(int i) { return readings.get(i); }
    public MinerState state() { return MinerState.byId(reading(MinerStateProvider.STATE)); }
}
