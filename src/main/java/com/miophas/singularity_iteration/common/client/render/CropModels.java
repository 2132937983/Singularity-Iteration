// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.crop.mio_icif_crop_entity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.crop.PlantType;
import com.mojang.blaze3d.platform.Transparency;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import org.jspecify.annotations.Nullable;

/** Adds crop growth models to the chunk mesh alongside the crop sticks. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class CropModels {
    private static final Map<String, Identifier> TEXTURE_IDS = new ConcurrentHashMap<>();
    private static final Map<TextureAtlasSprite, BlockStateModelPart> CROP_PARTS = new ConcurrentHashMap<>();
    private static final Identifier[] FALLBACK = {
        Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/crop/fallback_1"),
        Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/crop/fallback_2"),
        Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/crop/fallback_3"),
        Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/crop/fallback_4")
    };

    private CropModels() {}

    @SubscribeEvent
    static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CROP_PARTS.clear();
        var models = event.getBakingResult().blockStateModels();
        Block[] cropBlocks = {mio_icif_blocks.CROP_STICK.get(), mio_icif_blocks.CROP_STICK_UPGRADED.get()};
        for (Block block : cropBlocks) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                models.computeIfPresent(state, (key, model) -> new Wrapped(model));
            }
        }
    }

    private static @Nullable TextureAtlasSprite resolveTexture(mio_icif_crop_entity crop) {
        PlantType plant = crop.getPlant();
        if (plant == null) return null;
        int stage = crop.getGrowthStage();
        String texturePath = plant.getTexture(stage);
        if (texturePath == null || texturePath.isEmpty()) return null;
        Identifier location = TEXTURE_IDS.computeIfAbsent(texturePath, path -> {
            Identifier id = Identifier.tryParse(path);
            return id == null ? FALLBACK[0] : id;
        });

        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS);
        TextureAtlasSprite sprite = atlas.getSprite(location);
        if (sprite == atlas.missingSprite()) {
            int frame = Math.clamp(Math.round(4F * Math.max(1, stage) / Math.max(1, plant.getMaxGrowthStage())), 1, 4);
            sprite = atlas.getSprite(FALLBACK[frame - 1]);
        }
        return sprite;
    }

    private static BlockStateModelPart bakeHashCross(TextureAtlasSprite sprite) {
        float yTop = 13F / 16F;
        float minSpan = 1.6F / 16F;
        float maxSpan = 14.4F / 16F;
        float pLow = 3.9F / 16F;
        float pHigh = 12.1F / 16F;
        Material.Baked material = new Material.Baked(sprite, false);
        QuadCollection.Builder quads = new QuadCollection.Builder();
        addDoubleSided(quads, material, pLow, minSpan, pLow, yTop, maxSpan, Direction.WEST, Direction.EAST);
        addDoubleSided(quads, material, pHigh, minSpan, pHigh, yTop, maxSpan, Direction.WEST, Direction.EAST);
        addDoubleSided(quads, material, minSpan, pLow, maxSpan, yTop, pLow, Direction.NORTH, Direction.SOUTH);
        addDoubleSided(quads, material, minSpan, pHigh, maxSpan, yTop, pHigh, Direction.NORTH, Direction.SOUTH);
        return new SimpleModelWrapper(quads.build(), false, material);
    }

    private static void addDoubleSided(QuadCollection.Builder out, Material.Baked material,
                                       float x0, float z0, float x1, float y1, float z1,
                                       Direction front, Direction back) {
        for (Direction face : new Direction[]{front, back}) {
            MutableQuad quad = new MutableQuad().setCubeFace(face, x0, 0F, z0, x1, y1, z1)
                .setSprite(material, Transparency.TRANSPARENT).setShade(false).setAmbientOcclusion(false);
            quad.setUvFromSprite(0, 0F, 0F).setUvFromSprite(1, 0F, 1F)
                .setUvFromSprite(2, 1F, 1F).setUvFromSprite(3, 1F, 0F);
            out.addUnculledFace(quad.toBakedQuad());
        }
    }

    private static final class Wrapped extends DelegateBlockStateModel {
        Wrapped(BlockStateModel original) {
            super(original);
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
                                 RandomSource random, List<BlockStateModelPart> parts) {
            super.collectParts(level, pos, state, random, parts);
            if (level.getBlockEntity(pos) instanceof mio_icif_crop_entity crop) {
                TextureAtlasSprite texture = resolveTexture(crop);
                if (texture != null) parts.add(CROP_PARTS.computeIfAbsent(texture, CropModels::bakeHashCross));
            }
        }

        @Override
        public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            int flags = super.materialFlags(level, pos, state);
            if (level.getBlockEntity(pos) instanceof mio_icif_crop_entity crop) {
                TextureAtlasSprite texture = resolveTexture(crop);
                if (texture != null) flags |= CROP_PARTS.computeIfAbsent(texture, CropModels::bakeHashCross).materialFlags();
            }
            return flags;
        }
    }
}
