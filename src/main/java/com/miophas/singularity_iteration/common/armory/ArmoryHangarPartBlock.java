package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.293: a hangar deck (a full block of the floor) or a hangar post (a slim post on a corner). 0.1.11.306 (AR2 b): the post
 * is 5 px wide like its model; posts are {@link ArmoryHangarPostBlock}.
 *
 * <p>0.1.11.445: in a full-size hangar ({@link HangarHall}) a part knows which cell of the plan it is ({@link #cell}, 0: none)
 * and which way that hangar opens ({@link #FACING}). The pad writes both, and from both a part finds its pad again. So one item
 * becomes every tile of the floor or every piece of the frame, and a part that lost its pad falls back to its plain form.
 */
public class ArmoryHangarPartBlock extends Block {
    public static final IntegerProperty TILE = IntegerProperty.create("cell", 0, HangarHall.TILES);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape POST = Block.box(5.5, 0, 5.5, 10.5, 16, 10.5);
    private final boolean post;

    public ArmoryHangarPartBlock(Properties properties, boolean post) {
        super(properties);
        this.post = post;
        registerDefaultState(stateDefinition.any().setValue(cell(), 0).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(cell(), FACING);
    }

    public boolean post() { return post; }

    /** The property that holds the number of a part in its list; 0: a loose part. */
    protected IntegerProperty cell() { return TILE; }

    /** The list its numbers count in. */
    protected List<HangarHall.Cell> plan() { return HangarHall.DECK; }

    /** The state of this part as {@code cell} of a hangar that opens to {@code facing}. */
    BlockState placed(BlockState state, HangarHall.Cell cell, Direction facing) {
        return state.setValue(cell(), cell.number()).setValue(FACING, facing);
    }

    BlockState loose(BlockState state) {
        return state.setValue(cell(), 0).setValue(FACING, Direction.NORTH);
    }

    /** The cell this part is, or null while it is loose. */
    @Nullable
    protected HangarHall.Cell cellOf(BlockState state) {
        int n = state.getValue(cell());
        return n == 0 ? null : plan().get(n - 1);
    }

    /** Where the pad of this part is, or null while it is loose. */
    @Nullable
    BlockPos padOf(BlockState state, BlockPos pos) {
        HangarHall.Cell c = cellOf(state);
        return c == null ? null : HangarRules.padOf(pos, c, state.getValue(FACING));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return post ? POST : Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return post;
    }

    /** Two tiles side by side do not draw the faces between them. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
        return !post && neighbour.is(this) && side.getAxis().isHorizontal() || super.skipRendering(state, neighbour, side);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        BlockPos pad = padOf(state, pos);
        if (pad == null || !(stack.getItem() instanceof ArmoryRemoteItem) || !(level.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hangar))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        hangar.useRemote(player, stack);
        return ItemInteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------ parts that lost their pad (it went while they were unloaded)
    @Override
    protected boolean isRandomlyTicking(BlockState state) { return state.getValue(cell()) != 0; }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos pad = padOf(state, pos);
        if (pad != null && level.isLoaded(pad) && !(level.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hangar && hangar.hall()))
            level.setBlock(pos, loose(state), UPDATE_CLIENTS);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }

    /** A mirrored hangar has other cells; the pad numbers them again. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return mirror == Mirror.NONE ? state : loose(state); }
}
