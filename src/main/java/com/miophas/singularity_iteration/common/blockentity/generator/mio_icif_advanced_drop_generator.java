package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;


@SuppressWarnings("null")
public class mio_icif_advanced_drop_generator extends mio_icif_drop_generator {

    /** 0.1.11.13: the same machine with bigger numbers (it was a full copy of the basic class). */
    /** EU a tick, and how many times the fuel value of the basic one an item has. */
    public static final long PRODUCTION = 40;
    public static final int VALUE_SCALE = 2;
    private static final Profile ADVANCED = new Profile(100000L, 512L, CableTier.HV, PRODUCTION, 5, VALUE_SCALE);

    public mio_icif_advanced_drop_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.ADVANCED_DROP_GENERATOR_ENTITY_TYPE.get(), ADVANCED);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_advanced_drop_generator blockEntity) {
        mio_icif_drop_generator.tick(level, pos, state, blockEntity);
    }

}
