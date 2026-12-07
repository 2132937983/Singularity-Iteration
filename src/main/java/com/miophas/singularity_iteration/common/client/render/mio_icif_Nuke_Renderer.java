package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.entity.mio_icif_Entity_Nuke_Primed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public class mio_icif_Nuke_Renderer extends PrimedBlockRenderer<mio_icif_Entity_Nuke_Primed> {
    public mio_icif_Nuke_Renderer(EntityRendererProvider.Context context) {
        super(context, 200F);
    }

    @Override
    protected int fuse(mio_icif_Entity_Nuke_Primed entity) {
        return entity.getFuse();
    }

    @Override
    protected BlockState block(mio_icif_Entity_Nuke_Primed entity) {
        return mio_icif_blocks.NUKE.get().defaultBlockState();
    }

    @Override
    protected boolean flashes(int fuse) {
        return fuse <= 100 ? fuse / 2 % 2 == 0 : fuse / 5 % 2 == 0;
    }
}
