package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.block.reactor.mio_icif_Entity_IC_TNT_Primed;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public class mio_icif_IC_TNT_Renderer extends PrimedBlockRenderer<mio_icif_Entity_IC_TNT_Primed> {
    public mio_icif_IC_TNT_Renderer(EntityRendererProvider.Context context) {
        super(context, 10F);
    }

    @Override
    protected int fuse(mio_icif_Entity_IC_TNT_Primed entity) {
        return entity.getFuse();
    }

    @Override
    protected BlockState block(mio_icif_Entity_IC_TNT_Primed entity) {
        var state = entity.getBlockState();
        return state == null ? Blocks.TNT.defaultBlockState() : state;
    }

    @Override
    protected boolean flashes(int fuse) {
        return fuse / 5 % 2 == 0;
    }
}
