package com.miophas.singularity_iteration.common.blockentity.build;

import com.miophas.singularity_iteration.common.block.build.mio_icif_tank;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The tank of every material: its type and its capacity come from the block. */
public class mio_icif_tank_entity extends AbstractTankBlockEntity<mio_icif_tank_entity> {
    public mio_icif_tank_entity(BlockPos pos, BlockState state) {
        this((mio_icif_tank) state.getBlock(), pos, state);
    }

    private mio_icif_tank_entity(mio_icif_tank block, BlockPos pos, BlockState state) {
        super(block.entityType(), pos, state, block.capacity());
    }

    /** One class for all materials, so the type tells them apart. */
    @Override
    protected boolean sameTankGroup(BlockEntity other) { return other != null && other.getType() == getType(); }
}
