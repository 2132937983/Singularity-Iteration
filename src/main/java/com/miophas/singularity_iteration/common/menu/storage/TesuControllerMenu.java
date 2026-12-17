package com.miophas.singularity_iteration.common.menu.storage;

import com.miophas.singularity_iteration.common.blockentity.batbox.TesuControllerBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.157: the TESU controller. */
public class TesuControllerMenu extends StorageCoreMenu<TesuControllerBlockEntity> {
    public final Wide outputRate = wide(TesuControllerBlockEntity::outputRate);
    public final Value inputPorts = value(TesuControllerBlockEntity::inputCount), outputPorts = value(TesuControllerBlockEntity::outputCount),
        wirelessPorts = value(TesuControllerBlockEntity::wirelessCount), formed = flag(TesuControllerBlockEntity::isStructureComplete);
    /** The first wrong position, and what belongs there (the ordinal of the part; -1 nothing is wrong). */
    private final Values wrong = values(3, m -> m.wrongAt() instanceof BlockPos at ? new int[] {at.getX(), at.getY(), at.getZ()} : null);
    public final Value expectedPart = value(m -> m.isStructureComplete() || m.wrongAt() == null || m.expected() == null ? -1 : m.expected().ordinal());

    public TesuControllerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public TesuControllerMenu(int id, Inventory inventory, @Nullable TesuControllerBlockEntity machine) {
        super(mio_icif_menus.TESU_CONTROLLER_MENU_TYPE.get(), id, inventory, machine, TesuControllerBlockEntity.CHARGE_SLOT, TesuControllerBlockEntity.DISCHARGE_SLOT);
    }

    public BlockPos wrongAt() { return new BlockPos(wrong.get(0), wrong.get(1), wrong.get(2)); }
}
