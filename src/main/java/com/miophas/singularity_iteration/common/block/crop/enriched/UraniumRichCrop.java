package com.miophas.singularity_iteration.common.block.crop.enriched;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * 富铀作物 - 产出铀238，不支持骨粉催熟
 */
public class UraniumRichCrop extends UniformCropTemplate {
    public static final MapCodec<UraniumRichCrop> CODEC = simpleCodec(UraniumRichCrop::new);

    public UraniumRichCrop(BlockBehaviour.Properties properties) {
        super(properties,
                () -> mio_icif_normal.SEED_URANIUM_RICH.get(),
                () -> mio_icif_resources.URAN_238_SMALL.get());
    }

    public UraniumRichCrop() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.0F).sound(SoundType.CROP));
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return false;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return false;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        // 铀作物不支持骨粉催熟
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }
}