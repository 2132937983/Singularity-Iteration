package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.306 (AR2 b): a hangar post. The top of a stack of posts shows the capital that the beams rest on ({@link #TOP}); a
 * post with another post on it shows the plain shaft. 0.1.11.445: in a full-size hangar it is a rib, a strut or a piece of the ring.
 */
public class ArmoryHangarPostBlock extends ArmoryHangarPartBlock {
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final IntegerProperty BEAM = IntegerProperty.create("cell", 0, HangarHall.FRAMES);
    /** Shape by cell number and quarter turn of the hangar; [0]: not used. */
    private static final VoxelShape[][] SHAPES = new VoxelShape[HangarHall.FRAMES + 1][];

    static {
        for (HangarHall.Cell c : HangarHall.FRAME) {
            SHAPES[c.number()] = new VoxelShape[4];
            for (int t = 0; t < 4; t++) SHAPES[c.number()][t] = shape(c.part(), c.turn() + t, c.slant());
        }
    }

    public ArmoryHangarPostBlock(Properties properties) {
        super(properties, true);
        registerDefaultState(defaultBlockState().setValue(TOP, true));
    }

    @Override protected IntegerProperty cell() { return BEAM; }
    @Override protected List<HangarHall.Cell> plan() { return HangarHall.FRAME; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TOP);
    }

    /** What to bump into: a rib as a column, a strut as two steps towards the hall, the ring as a beam. */
    private static VoxelShape shape(String part, int turn, boolean slant) {
        if (slant) return part.startsWith("rib") ? Block.box(2.5, 0, 2.5, 13.5, 16, 13.5) : Block.box(1, 0, 1, 15, 16, 15);
        return switch (part) {
            case "rib_foot", "rib_shaft", "rib_head" -> box(3.5, 0, 1, 12.5, 16, 15, turn);
            case "strut", "strut_back" -> Shapes.or(box(3.5, 0, 3, 12.5, 8, 13, turn), box(3.5, 8, 0, 12.5, 16, 8, turn));
            case "strut_end" -> box(3.5, 2.5, 0, 12.5, 12, 12, turn);
            case "ring_side" -> box(0, 2.5, 3.5, 16, 13.5, 13.5, turn);
            case "ring_left" -> Shapes.or(box(0, 2.5, 3.5, 8, 13.5, 13.5, turn), box(6, 2.5, 0, 14, 13.5, 9, turn));
            default -> Shapes.or(box(8, 2.5, 3.5, 16, 13.5, 13.5, turn), box(2, 2.5, 0, 10, 13.5, 9, turn));
        };
    }

    /** A box given for a part that looks north, turned clockwise by quarter turns. */
    static VoxelShape box(double x0, double y0, double z0, double x1, double y1, double z1, int turn) {
        return switch (turn & 3) {
            case 1 -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case 2 -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case 3 -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int n = state.getValue(BEAM);
        return n == 0 ? super.getShape(state, level, pos, context) : SHAPES[n][HangarRules.turn(state.getValue(FACING))];
    }

    /** The state a post at {@code pos} should have. */
    public BlockState shaped(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(TOP, !level.getBlockState(pos.above()).is(this));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return shaped(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos,
                                     BlockPos neighbourPos) {
        return direction == Direction.UP ? state.setValue(TOP, !neighbour.is(this)) : state;
    }
}
