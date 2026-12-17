package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 富铅作物 - 产出铅粒
 */
public class LeadRichCrop extends UniformCropTemplate {
    public static final MapCodec<LeadRichCrop> CODEC = simpleCodec(LeadRichCrop::new);

    public LeadRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_LEAD_RICH.get(),
                () -> mio_icif_resources.LEAD_NUGGET.get());
    }

    public LeadRichCrop() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.0F).sound(SoundType.CROP));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }
}