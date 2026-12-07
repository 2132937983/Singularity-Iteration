package com.miophas.singularity_iteration.common.client.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

final class WorldModelGeometry {
    private final Map<QuadCollection, Variant> baked = Collections.synchronizedMap(new WeakHashMap<>());

    QuadCollection track(QuadCollection base, Variant variant) {
        if (base != QuadCollection.EMPTY) {
            baked.put(base, variant);
        }
        return base;
    }

    void apply(ModelEvent.ModifyBakingResult event, Predicate<BlockState> usesModel) {
        var models = event.getBakingResult().blockStateModels();
        Map<BlockStateModel, BlockStateModel> wrappers = new java.util.IdentityHashMap<>();
        models.replaceAll((state, model) -> usesModel.test(state)
            ? wrappers.computeIfAbsent(model, this::wrap)
            : model);
    }

    private BlockStateModel wrap(BlockStateModel model) {
        return new DelegateBlockStateModel(model) {
            @Override
            public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                    List<BlockStateModelPart> parts) {
                int start = parts.size();
                delegate.collectParts(level, pos, state, random, parts);
                for (int i = start; i < parts.size(); i++) {
                    if (parts.get(i) instanceof SimpleModelWrapper base) {
                        Variant variant = baked.get(base.quads());
                        if (variant != null) {
                            parts.set(i, variant.part(level, pos, state, base));
                        }
                    }
                }
            }

            @Override
            public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
                List<BlockStateModelPart> parts = new ArrayList<>(1);
                collectParts(level, pos, state, RandomSource.create(state.getSeed(pos)), parts);
                int flags = delegate.materialFlags(level, pos, state);
                for (BlockStateModelPart part : parts) {
                    flags |= part.materialFlags();
                }
                return flags;
            }
        };
    }

    @FunctionalInterface
    interface Variant {
        BlockStateModelPart part(BlockAndTintGetter level, BlockPos pos, BlockState state, SimpleModelWrapper base);
    }
}
