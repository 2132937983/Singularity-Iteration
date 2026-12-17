package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 富铁作物 - 产出铁粒
 */
public class IronRichCrop extends UniformCropTemplate {
    public static final MapCodec<IronRichCrop> CODEC = simpleCodec(IronRichCrop::new);

    public IronRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_IRON_RICH.get(),
                () -> Items.IRON_NUGGET);
    }

    public IronRichCrop() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.0F).sound(SoundType.CROP));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }
}