package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.entity.dynamite.mio_icif_sticky_dynamite_entity;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class mio_icif_sticky_dynamite_renderer extends DynamiteItemRenderer<mio_icif_sticky_dynamite_entity> {
    public mio_icif_sticky_dynamite_renderer(EntityRendererProvider.Context context) {
        super(context, mio_icif_normal.STICKY_DYNAMITE.get());
    }
}
