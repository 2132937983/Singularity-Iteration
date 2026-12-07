package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_foam;
import com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_block_foam_entity;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import org.jspecify.annotations.Nullable;

/** Adds the copied block's model to foam and wire chunk geometry, including its biome tint. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class DisguiseModels {
    private DisguiseModels() {}

    @SubscribeEvent
    static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        var models = event.getBakingResult().blockStateModels();
        for (var entry : models.entrySet()) {
            BlockState state = entry.getKey();
            if (disguised(state)) entry.setValue(new Wrapped(entry.getValue(), state.getBlock() instanceof mio_icif_block_wire));
        }
    }

    private static boolean disguised(BlockState state) {
        if (state.getBlock() instanceof mio_icif_block_foam) return state.getValue(mio_icif_block_foam.DISGUISED);
        return state.getBlock() instanceof mio_icif_block_wire && state.hasProperty(mio_icif_block_wire.CASING)
            && mio_icif_block_wire.disguised(state);
    }

    static @Nullable BlockState disguiseAt(BlockAndTintGetter level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        Block block = null;
        if (be instanceof mio_icif_block_foam_entity foam && foam.hasDisguise()) {
            block = foam.getDisguisedBlock();
        } else if (be instanceof mio_icif_wire wire && wire.hasDisguise()) {
            BlockState state = wire.getBlockState();
            if (state.hasProperty(mio_icif_block_wire.CASING) && mio_icif_block_wire.foamlogged(state)) block = wire.getDisguisedBlock();
        }
        return block == null || block == Blocks.AIR ? null : block.defaultBlockState();
    }

    private static BlockStateModel modelOf(BlockState disguise) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(disguise);
    }

    private static BakedQuad tint(BakedQuad quad, BlockAndTintGetter level, BlockPos pos, BlockState disguise) {
        int tintIndex = quad.materialInfo().tintIndex();
        if (tintIndex < 0) return quad;
        var source = Minecraft.getInstance().getBlockColors().getTintSource(disguise, tintIndex);
        int color = source == null ? -1 : source.colorInWorld(disguise, level, pos);
        MutableQuad tinted = new MutableQuad().setFrom(quad).setTintIndex(-1);
        for (int i = 0; i < 4; i++) tinted.setColor(i, ARGB.multiply(tinted.color(i), color));
        return tinted.toBakedQuad();
    }

    static final class Wrapped extends DelegateBlockStateModel {
        private final boolean wire;

        Wrapped(BlockStateModel original, boolean wire) {
            super(original);
            this.wire = wire;
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
                                 RandomSource rand, List<BlockStateModelPart> parts) {
            if (wire) super.collectParts(level, pos, state, rand, parts);
            BlockState disguise = disguiseAt(level, pos);
            if (disguise == null || disguised(disguise)) return;
            List<BlockStateModelPart> shown = new ArrayList<>();
            modelOf(disguise).collectParts(level, pos, disguise, rand, shown);
            for (BlockStateModelPart part : shown) {
                QuadCollection.Builder geometry = new QuadCollection.Builder();
                for (BakedQuad quad : part.getQuads(null)) geometry.addUnculledFace(tint(quad, level, pos, disguise));
                for (Direction side : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(side)) geometry.addCulledFace(side, tint(quad, level, pos, disguise));
                }
                parts.add(new SimpleModelWrapper(geometry.build(), part.useAmbientOcclusion(), part.particleMaterial()));
            }
        }

        @Override
        public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            BlockState disguise = disguiseAt(level, pos);
            int own = wire ? super.materialFlags(level, pos, state) : 0;
            return disguise == null || disguised(disguise) ? own : own | modelOf(disguise).materialFlags(level, pos, disguise);
        }

        @Override
        public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            BlockState disguise = disguiseAt(level, pos);
            return disguise == null || disguised(disguise) ? super.particleMaterial(level, pos, state)
                : modelOf(disguise).particleMaterial(level, pos, disguise);
        }
    }
}
