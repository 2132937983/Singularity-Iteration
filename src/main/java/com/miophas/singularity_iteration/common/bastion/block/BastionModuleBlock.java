// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.470 (BASTION): one cell of a module ({@link Kit}). It knows which part it is and how the module is turned, and from both it finds the others: no block entity, nothing
 * that ticks. Whoever breaks one of them breaks the module and gets one item back.
 *
 * <p>Light passes as it would in a room built of these things: it comes in at the front of a wall and does not leave at its back.
 */
public class BastionModuleBlock extends Block {
    /** The states of a block are made while its parent class is built, before it has a field: what is being made stands here. Registration runs on one thread. */
    private static Kit.Kind making;

    private static final Map<Integer, IntegerProperty> PARTS = new ConcurrentHashMap<>();
    public static final IntegerProperty TURN_4 = IntegerProperty.create("turn", 0, 3), TURN_8 = IntegerProperty.create("turn", 0, 7), TURN_16 = IntegerProperty.create("turn", 0, 15);
    private static final VoxelShape[] PLATES = new VoxelShape[64];

    private final Kit.Kind kind;
    /** What one points at, and what one bumps into: the same but for a few. */
    private final VoxelShape[][] shapes, walls;

    /** Only by way of {@link #make}. */
    protected BastionModuleBlock(Kit.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        shapes = shapes(kind, true);
        walls = Arrays.stream(kind.boxes()).anyMatch(b -> b.length > 6) ? shapes(kind, false) : shapes;
        registerDefaultState(stateDefinition.any().setValue(part(kind), 0).setValue(turn(kind), 0));
    }

    private static VoxelShape[][] shapes(Kit.Kind kind, boolean all) {
        VoxelShape[][] shapes = new VoxelShape[kind.turns()][];
        Map<String, VoxelShape> same = new HashMap<>();      // the rows of a wall are alike, and the game asks for every state while it starts
        for (int t = 0; t < shapes.length; t++) {
            Kit.Layout l = Kit.layout(kind, t);
            shapes[t] = new VoxelShape[l.cells().length];
            for (int p = 0; p < shapes[t].length; p++) {
                List<float[]> boxes = l.solid(p, all);
                shapes[t][p] = same.computeIfAbsent(Arrays.deepToString(boxes.toArray()), k -> {
                    VoxelShape s = Shapes.empty();
                    for (float[] b : boxes) s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
                    return s.optimize();
                });
            }
        }
        return shapes;
    }

    public static BastionModuleBlock of(Kit.Kind kind, BlockBehaviour.Properties properties) { return make(kind, properties, BastionModuleBlock::new); }

    /** A module that does more than stand there has a class of its own. */
    public static BastionModuleBlock make(Kit.Kind kind, BlockBehaviour.Properties properties, BiFunction<Kit.Kind, BlockBehaviour.Properties, BastionModuleBlock> how) {
        making = kind;
        try {
            // A block that "does not occlude" is never asked for its shape by the light. So a wall or a roof, which has one, must be one that does.
            return how.apply(kind, (kind.shut() == Kit.Shut.BACK || kind.shut() == Kit.Shut.TOP ? properties : properties.noOcclusion()).lightLevel(state -> light(kind, state)));
        } finally {
            making = null;
        }
    }

    private static IntegerProperty part(Kit.Kind kind) { return PARTS.computeIfAbsent(Math.max(2, kind.parts()), n -> IntegerProperty.create("part", 0, n - 1)); }
    private static IntegerProperty turn(Kit.Kind kind) { return kind.turns() == 16 ? TURN_16 : kind.turns() == 4 ? TURN_4 : TURN_8; }

    private static int light(Kit.Kind kind, BlockState state) {
        Kit.Layout l = Kit.layout(kind, state.getValue(turn(kind)));
        int part = state.getValue(part(kind));
        return kind.light() > 0 && part < l.cells().length && l.lit(part) ? kind.light() : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(part(making), turn(making)); }

    /** Also while its states are being made. */
    public Kit.Kind kind() { return kind != null ? kind : making; }
    public Kit.Layout layout(BlockState state) { return Kit.layout(kind(), state.getValue(turn(kind()))); }

    /** A few turns have fewer parts than others: the numbers that are left over are never set down. */
    public int part(BlockState state) { return Math.min(state.getValue(part(kind())), layout(state).cells().length - 1); }

    public BlockState state(int turn, int part) { return defaultBlockState().setValue(turn(kind), turn).setValue(part(kind), part); }

    /** The module that a cell belongs to. */
    public Stand stand(BlockState state, BlockPos pos) {
        Kit.Layout l = layout(state);
        int[] c = l.cells()[part(state)];
        return new Stand(kind, l.turn(), pos.getX() - c[0], pos.getY() - c[1], pos.getZ() - c[2]);
    }

    public static BlockPos cell(Stand s, int part) {
        int[] c = s.layout().cells()[part];
        return new BlockPos(s.x() + c[0], s.y() + c[1], s.z() + c[2]);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        if (level.isClientSide || moved || next.is(this)) return;      // moved: by a machine that carries all of it, or by the lines below
        Stand s = stand(state, pos);
        for (int p = 0; p < s.layout().cells().length; p++) {
            BlockPos at = cell(s, p);
            if (!at.equals(pos) && level.isLoaded(at) && kept(level.getBlockState(at), state(s.turn(), p)) == level.getBlockState(at))
                level.setBlock(at, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS | UPDATE_MOVE_BY_PISTON);
        }
    }

    // ------------------------------------------------------------------ what one bumps into, and what light does
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shapes[state.getValue(turn(kind))][part(state)]; }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return walls[state.getValue(turn(kind))][part(state)]; }

    /** This cell stands open now: light goes through it. Asked for while the states are made, too. */
    protected boolean openTo(BlockState state) { return false; }

    /** What a cell keeps of the one that it takes the place of. */
    protected BlockState kept(BlockState from, BlockState to) { return to; }

    /**
     * The sides that are shut by a plate: light goes in and out at the front. The game also hides what stands behind such a plate. Behind a straight wall nobody sees that; behind
     * a slanted one there is a corner to look into, so a part of it without a lamp keeps the light out altogether and has no plate.
     */
    private int plates(BlockState state) {
        if (openTo(state)) return 0;
        Kit.Layout l = layout(state);
        int part = part(state), s = l.shut(part);
        return s == Kit.ALL || kind().slanted(l.turn()) && !l.lit(part) ? 0 : s;
    }

    private boolean dark(BlockState state) { return !openTo(state) && layout(state).shut(part(state)) != 0 && plates(state) == 0; }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) { return plates(state) != 0; }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return plate(plates(state)); }

    /** Thin plates on the sides that are shut. */
    private static VoxelShape plate(int sides) {
        if (sides == 0) return Shapes.empty();
        VoxelShape s = PLATES[sides];
        if (s != null) return s;
        s = Shapes.empty();
        if ((sides & Kit.DOWN) != 0) s = Shapes.or(s, Block.box(0, 0, 0, 16, 1, 16));
        if ((sides & Kit.UP) != 0) s = Shapes.or(s, Block.box(0, 15, 0, 16, 16, 16));
        if ((sides & Kit.NORTH) != 0) s = Shapes.or(s, Block.box(0, 0, 0, 16, 16, 1));
        if ((sides & Kit.SOUTH) != 0) s = Shapes.or(s, Block.box(0, 0, 15, 16, 16, 16));
        if ((sides & Kit.WEST) != 0) s = Shapes.or(s, Block.box(0, 0, 0, 1, 16, 16));
        if ((sides & Kit.EAST) != 0) s = Shapes.or(s, Block.box(15, 0, 0, 16, 16, 16));
        return PLATES[sides] = s;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) { return dark(state) ? level.getMaxLightLevel() : 0; }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return !dark(state); }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    // ------------------------------------------------------------------ with the world
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return moved(state, 1, 1, switch (rotation) { case NONE -> 0; case CLOCKWISE_90 -> 1; case CLOCKWISE_180 -> 2; case COUNTERCLOCKWISE_90 -> 3; });
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return moved(state, mirror == Mirror.FRONT_BACK ? -1 : 1, mirror == Mirror.LEFT_RIGHT ? -1 : 1, 0);
    }

    private BlockState moved(BlockState state, int x, int z, int quarters) {
        Kit.Layout l = layout(state);
        int part = l.moved(part(state), x, z, quarters);
        return part < 0 ? Blocks.AIR.defaultBlockState() : kept(state, state(Kit.turned(kind, l.turn(), x, z, quarters), part));
    }
}
