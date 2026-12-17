package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 富锡作物 - 产出锡粒
 */
public class TinRichCrop extends UniformCropTemplate {
    public static final MapCodec<TinRichCrop> CODEC = simpleCodec(TinRichCrop::new);

    public TinRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_TIN_RICH.get(),
                () -> mio_icif_resources.TIN_NUGGET.get());
    }

    public TinRichCrop() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.0F).sound(SoundType.CROP));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }
}