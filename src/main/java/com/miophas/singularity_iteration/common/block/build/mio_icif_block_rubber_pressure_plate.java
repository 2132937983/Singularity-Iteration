package com.miophas.singularity_iteration.common.block.build;

import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

public class mio_icif_block_rubber_pressure_plate extends PressurePlateBlock {
    public mio_icif_block_rubber_pressure_plate(Properties properties, BlockSetType blockSetType) {
        super(blockSetType, properties);
    }
    
    public mio_icif_block_rubber_pressure_plate(net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.Block> registryId) {
        super(BlockSetType.OAK, Properties.of().setId(registryId)
            .mapColor(MapColor.WOOD)
            .strength(0.5f)
            .sound(SoundType.WOOD)
            .ignitedByLava()
            .noCollision());
    }
}