package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 富钛作物 - 产出钛粒
 */
public class TitaniumRichCrop extends UniformCropTemplate {
    public static final MapCodec<TitaniumRichCrop> CODEC = simpleCodec(TitaniumRichCrop::new);

    public TitaniumRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_TITANIUM_RICH.get(),
                () -> mio_icif_resources.TITANIUM_NUGGET.get());
    }

    public TitaniumRichCrop() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.0F).sound(SoundType.CROP));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }
}