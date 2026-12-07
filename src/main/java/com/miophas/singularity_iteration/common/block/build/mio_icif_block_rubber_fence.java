package com.miophas.singularity_iteration.common.block.build;

import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

public class mio_icif_block_rubber_fence extends FenceBlock {
    public mio_icif_block_rubber_fence(Properties properties) {
        super(properties);
    }
    
    public mio_icif_block_rubber_fence(net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.Block> registryId) {
        super(Properties.of().setId(registryId)
            .mapColor(MapColor.WOOD)
            .strength(2.0f, 3.0f)
            .sound(SoundType.WOOD)
            .ignitedByLava());
    }
}