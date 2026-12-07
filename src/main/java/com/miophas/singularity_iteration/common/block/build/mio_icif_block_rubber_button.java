package com.miophas.singularity_iteration.common.block.build;

import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

public class mio_icif_block_rubber_button extends ButtonBlock {
    public mio_icif_block_rubber_button(Properties properties, BlockSetType blockSetType, int ticksToStayPressed) {
        super(blockSetType, ticksToStayPressed, properties);
    }
    
    public mio_icif_block_rubber_button(net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.Block> registryId) {
        super(BlockSetType.OAK, 30, Properties.of().setId(registryId)
            .mapColor(MapColor.WOOD)
            .strength(0.5f)
            .sound(SoundType.WOOD)
            .ignitedByLava()
            .noCollision());
    }
}