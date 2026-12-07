package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 富铁作物 - 产出铁粒
 */
public class IronRichCrop extends UniformCropTemplate {
    public static final MapCodec<IronRichCrop> CODEC = simpleCodec(IronRichCrop::new);

    public IronRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_IRON_RICH.get(),
                () -> net.minecraft.world.item.Items.IRON_NUGGET);
    }

    public IronRichCrop() {
        this(defaultRichCropProperties("crop/iron_rich_crop"));
    }

    @Override
    public MapCodec<? extends net.minecraft.world.level.block.CropBlock> codec() {
        return CODEC;
    }
}