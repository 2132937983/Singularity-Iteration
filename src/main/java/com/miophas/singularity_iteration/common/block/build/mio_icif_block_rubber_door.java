package com.miophas.singularity_iteration.common.block.build;

import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

public class mio_icif_block_rubber_door extends DoorBlock {
    public mio_icif_block_rubber_door(Properties properties, BlockSetType blockSetType) {
        super(blockSetType, properties);
    }
    
    public mio_icif_block_rubber_door(net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.Block> registryId) {
        super(BlockSetType.OAK, Properties.of().setId(registryId)
            .mapColor(MapColor.WOOD)
            .strength(3.0f)
            .sound(SoundType.WOOD)
            .noOcclusion()
            .ignitedByLava());
    }
}