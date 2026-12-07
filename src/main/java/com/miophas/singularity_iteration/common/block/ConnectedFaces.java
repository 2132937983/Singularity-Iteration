package com.miophas.singularity_iteration.common.block;

import com.miophas.singularity_iteration.common.block.generator.SolarFootprint;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_solar_distiller;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.269: connected textures. The blocks that link up (the solar panels that tie into a grid, the Solar Distiller, the
 * battery boxes and their charge pads) carry one boolean a face, true where the block beside it is linked to it by the same
 * rule as their parallel logic. The models draw a face's frame only on the edges whose neighbour is not linked, so an array
 * reads as one piece and a block that is not linked keeps its frame.
 * <ul>
 *   <li>solar panels: {@link SolarFootprint#joins} (the same panel, both faces joining);</li>
 *   <li>Solar Distillers: another Solar Distiller north, south, east or west (not stacked);</li>
 *   <li>battery boxes: a box of the same tier on any face (a charge pad counts as its tier).</li>
 * </ul>
 */
public final class ConnectedFaces {
    private ConnectedFaces() {}

    public static final Map<Direction, BooleanProperty> BY_DIRECTION = PipeBlock.PROPERTY_BY_DIRECTION;

    /** Adds the six face properties. */
    public static void add(StateDefinition.Builder<Block, BlockState> builder) {
        for (BooleanProperty p : BY_DIRECTION.values()) builder.add(p);
    }

    /** The state with no face linked. */
    public static BlockState none(BlockState state) {
        for (BooleanProperty p : BY_DIRECTION.values()) if (state.hasProperty(p)) state = state.setValue(p, false);
        return state;
    }

    /** The state with each face set from the blocks around {@code pos} (null stays null). */
    public static @Nullable BlockState of(@Nullable BlockState state, BlockGetter level, BlockPos pos) {
        if (state == null) return null;
        for (Direction d : Direction.values()) state = update(state, d, level.getBlockState(pos.relative(d)));
        return state;
    }

    /** The state with the face toward {@code direction} set from the block there. */
    public static BlockState update(BlockState state, Direction direction, BlockState neighbour) {
        BooleanProperty p = BY_DIRECTION.get(direction);
        if (!state.hasProperty(p)) return state;
        boolean linked = links(state, direction, neighbour);
        return state.getValue(p) == linked ? state : state.setValue(p, linked);
    }

    /** Whether {@code state} links with {@code other} beside it toward {@code direction}. */
    public static boolean links(BlockState state, Direction direction, BlockState other) {
        Block block = state.getBlock();
        if (block instanceof mio_icif_block_solar_distiller)
            return direction.getAxis().isHorizontal() && other.getBlock() == block;
        if (SolarFootprint.isPanel(state)) return direction.getAxis().isHorizontal() && SolarFootprint.joins(state, direction, other);
        int tier = batteryTier(block);
        return tier >= 0 && tier == batteryTier(other.getBlock());
    }

    /** The battery tier of a box or its charge pad (0 BatBox to 5 EESU), or -1. */
    public static int batteryTier(Block block) {
        Block[][] tiers = {
            {mio_icif_blocks.BAT_BOX.get(), mio_icif_blocks.BATBOX_CHARGER.get()},
            {mio_icif_blocks.CESU.get(), mio_icif_blocks.CESU_CHARGER.get()},
            {mio_icif_blocks.MFE.get(), mio_icif_blocks.MFE_CHARGER.get()},
            {mio_icif_blocks.MFSU.get(), mio_icif_blocks.MFSU_CHARGER.get()},
            {mio_icif_blocks.LESU.get(), mio_icif_blocks.LESU_CHARGER.get()},
            {mio_icif_blocks.EESU.get(), mio_icif_blocks.EESU_CHARGER.get()}};
        for (int i = 0; i < tiers.length; i++) if (tiers[i][0] == block || tiers[i][1] == block) return i;
        return -1;
    }
}
