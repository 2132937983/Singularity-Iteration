package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.blockentity.producer.MiningRangeProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * 采矿机工作范围渲染器。0.1.11.255 起由 {@link MinerRangeFx} 画出贴着地面的全息范围，只在需要时显示。
 *
 * <p>可在配置文件中通过 {@code MinerRange.enableRangeDisplay} 关闭。
 */
@SuppressWarnings("null")
public class mio_icif_MinerRangeRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {

    public mio_icif_MinerRangeRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** 供方块实体渲染器注册使用的工厂方法，便于同一渲染器注册到多种采矿机。 */
    public static <T extends BlockEntity> BlockEntityRendererProvider<T> provider() {
        return mio_icif_MinerRangeRenderer::new;
    }

    @Override
    public void render(T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        if (blockEntity instanceof com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider miner)
            MinerRangeFx.render(blockEntity, miner, partialTick, poseStack, bufferSource);
    }

    @Override
    public int getViewDistance() {
        // 高级采矿机工作半径最大可达 32 格，需要更大的可视距离以免边界被提前裁剪
        return 256;
    }

    @Override
    public boolean shouldRenderOffScreen(T blockEntity) {
        // 边界可能延伸出机器所在方块，忽略基于方块本体的视锥裁剪
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(T blockEntity) {
        if (!(blockEntity instanceof MiningRangeProvider provider)) {
            return BlockEntityRenderer.super.getRenderBoundingBox(blockEntity);
        }
        // 0.1.11.255：拖动滑块时可能比现在的范围大；边界随地形起伏，角上的光柱通到世界底部
        int radius = Math.max(provider.getMiningRangeRadius(),
            blockEntity instanceof com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider ? 48 : 0);
        BlockPos pos = blockEntity.getBlockPos();
        Level level = blockEntity.getLevel();
        int bottom = level == null ? pos.getY() - 64 : level.getMinBuildHeight();
        return new AABB(
            pos.getX() - radius - 2, Math.min(bottom, pos.getY()), pos.getZ() - radius - 2,
            pos.getX() + radius + 3, pos.getY() + 96, pos.getZ() + radius + 3
        );
    }
}
