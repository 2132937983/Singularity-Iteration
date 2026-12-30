// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.acoustics.field.Palette;
import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * What a block means for sound: its substance, how much of a cell it closes along each axis and how thick it is there. The
 * shape does the work: a closed door closes one axis, an open one another; a slab leaves half a cell open.
 *
 * <p>A data pack decides with the tags {@code mio_icif:acoustics/<substance>}; without one the vanilla tags and the sound of
 * footsteps say what a block is made of, so blocks of other mods have a place without a list.
 */
final class Materials {
    private static final int GRID = 8;
    private static final Map<Substance, TagKey<Block>> TAGS = new EnumMap<>(Substance.class);
    static {
        for (Substance substance : Substance.values())
            TAGS.put(substance, TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "acoustics/" + substance.name().toLowerCase(Locale.ROOT))));
    }

    final Palette palette = new Palette();
    private final Reference2IntOpenHashMap<BlockState> known = new Reference2IntOpenHashMap<>();

    Materials() { known.defaultReturnValue(-1); }

    /** The number of this state in the {@link Palette}. */
    char of(BlockState state) {
        int id = known.getInt(state);
        if (id < 0) known.put(state, id = read(state));
        return (char) id;
    }

    private char read(BlockState state) {
        try {
            Substance substance = substance(state);
            if (substance == Substance.AIR) return 0;
            VoxelShape shape = state.is(BlockTags.LEAVES) ? net.minecraft.world.phys.shapes.Shapes.block() : state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (Block.isShapeFullBlock(shape)) return palette.full(substance);
            if (shape.isEmpty()) return state.getFluidState().is(FluidTags.WATER) ? palette.full(Substance.WATER) : 0;
            return partly(substance, shape.toAabbs());
        } catch (RuntimeException needsAWorld) {
            return state.isAir() ? 0 : palette.full(Substance.MASONRY);
        }
    }

    private char partly(Substance substance, List<AABB> boxes) {
        boolean[] filled = new boolean[GRID * GRID * GRID];
        int volume = 0;
        for (int x = 0; x < GRID; x++)
            for (int y = 0; y < GRID; y++)
                for (int z = 0; z < GRID; z++) {
                    double px = (x + 0.5) / GRID, py = (y + 0.5) / GRID, pz = (z + 0.5) / GRID;
                    for (AABB box : boxes)
                        if (px >= box.minX && px <= box.maxX && py >= box.minY && py <= box.maxY && pz >= box.minZ && pz <= box.maxZ) {
                            filled[(x * GRID + y) * GRID + z] = true;
                            volume++;
                            break;
                        }
                }
        if (volume == 0) return 0;
        float[] cover = new float[3], thick = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            int closed = 0;
            for (int a = 0; a < GRID; a++)
                for (int b = 0; b < GRID; b++) {
                    boolean hit = false;
                    for (int c = 0; c < GRID && !hit; c++)
                        hit = filled[axis == 0 ? (c * GRID + a) * GRID + b : axis == 1 ? (a * GRID + c) * GRID + b : (a * GRID + b) * GRID + c];
                    if (hit) closed++;
                }
            cover[axis] = closed / (float) (GRID * GRID);
            thick[axis] = closed == 0 ? 0 : volume / (float) (closed * GRID);
        }
        return palette.kind(substance, cover, thick);
    }

    static Substance substance(BlockState state) {
        if (state.isAir()) return Substance.AIR;
        for (var tag : TAGS.entrySet()) if (state.is(tag.getValue())) return tag.getKey();
        if (state.is(BlockTags.LEAVES)) return Substance.LEAVES;
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS)) return Substance.WOOL;
        if (state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES) || state.is(BlockTags.IMPERMEABLE)) return Substance.GLASS;
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS)) return Substance.WOOD;
        SoundType sound = state.getSoundType();
        if (sound == SoundType.METAL || sound == SoundType.COPPER || sound == SoundType.NETHERITE_BLOCK || sound == SoundType.ANVIL
            || sound == SoundType.COPPER_GRATE || sound == SoundType.COPPER_BULB || sound == SoundType.HEAVY_CORE || sound == SoundType.CHAIN || sound == SoundType.LANTERN)
            return state.hasBlockEntity() ? Substance.CASING : Substance.METAL;
        if (sound == SoundType.WOOD || sound == SoundType.LADDER || sound == SoundType.BAMBOO || sound == SoundType.BAMBOO_WOOD || sound == SoundType.CHERRY_WOOD
            || sound == SoundType.NETHER_WOOD || sound == SoundType.SCAFFOLDING || sound == SoundType.CHISELED_BOOKSHELF || sound == SoundType.HANGING_SIGN) return Substance.WOOD;
        if (sound == SoundType.GLASS) return Substance.GLASS;
        if (sound == SoundType.WOOL || sound == SoundType.MOSS || sound == SoundType.MOSS_CARPET || sound == SoundType.SPONGE || sound == SoundType.WET_SPONGE) return Substance.WOOL;
        if (sound == SoundType.SNOW || sound == SoundType.POWDER_SNOW) return Substance.SNOW;
        if (sound == SoundType.GRAVEL || sound == SoundType.GRASS || sound == SoundType.SAND || sound == SoundType.SOUL_SAND || sound == SoundType.SOUL_SOIL
            || sound == SoundType.ROOTED_DIRT || sound == SoundType.MUD || sound == SoundType.SUSPICIOUS_SAND || sound == SoundType.SUSPICIOUS_GRAVEL
            || sound == SoundType.NYLIUM || sound == SoundType.HARD_CROP || sound == SoundType.CROP) return Substance.EARTH;
        return state.hasBlockEntity() ? Substance.CASING : Substance.MASONRY;
    }
}
