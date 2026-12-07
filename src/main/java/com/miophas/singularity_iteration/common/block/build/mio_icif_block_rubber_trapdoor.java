package com.miophas.singularity_iteration.common.block.build;

import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

public class mio_icif_block_rubber_trapdoor extends TrapDoorBlock {
    public mio_icif_block_rubber_trapdoor(Properties properties, BlockSetType blockSetType) {
        super(blockSetType, properties);
    }
    
    public mio_icif_block_rubber_trapdoor(net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.Block> registryId) {
        super(BlockSetType.OAK, Properties.of().setId(registryId)
            .mapColor(MapColor.WOOD)
            .strength(3.0f)
            .sound(SoundType.WOOD)
            .noOcclusion()
            .isValidSpawn((state, level, pos, entityType) -> false)
            .ignitedByLava());
    }
}