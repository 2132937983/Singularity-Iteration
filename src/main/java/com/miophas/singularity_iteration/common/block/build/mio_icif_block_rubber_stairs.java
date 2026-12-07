package com.miophas.singularity_iteration.common.block.build;

import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;

public class mio_icif_block_rubber_stairs extends StairBlock {
    public mio_icif_block_rubber_stairs(BlockState baseState, Properties properties) {
        super(baseState, properties);
    }
    
    public mio_icif_block_rubber_stairs(BlockState baseState, net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.Block> registryId) {
        super(baseState, Properties.of().setId(registryId)
            .mapColor(MapColor.WOOD)
            .strength(2.0f, 3.0f)
            .sound(SoundType.WOOD)
            .ignitedByLava());
    }
}