package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 富铜作物 - 产出铜粒
 */
public class CopperRichCrop extends UniformCropTemplate {
    public static final MapCodec<CopperRichCrop> CODEC = simpleCodec(CopperRichCrop::new);

    public CopperRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_COPPER_RICH.get(),
                () -> mio_icif_resources.COPPER_NUGGET.get());
    }

    public CopperRichCrop() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.0F).sound(SoundType.CROP));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }
}