package com.miophas.singularity_iteration.common.armory;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.core.Direction;
import java.util.List;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.LivingEntity;

/**
 * Armor Showcase: since 0.1.11.292 a two-block glass display pod (was a lit pedestal) that shows a full suit on a turntable.
 *
 * <p>The {@link DoubleBlockHalf#LOWER} half (base, turntable) holds the {@link ArmorShowcaseBlockEntity} and drops; the
 * {@link DoubleBlockHalf#UPPER} half (glass and top cap with the launch iris) forwards every use and breaking to it. A
 * showcase from an older save grows its upper half when there is room above it.
 *
 * <ul>
 *   <li>use with a piece of armour / a weapon - puts it on the mannequin (swapping what was there)</li>
 *   <li>sneak-use with an empty hand - swaps the whole outfit with what you are wearing</li>
 *   <li>use with an empty hand - turns the mannequin by 45 degrees</li>
 *   <li>use a side of the base with an empty hand - switches between the hologram and the physical display (0.1.10.31)</li>
 *   <li>use with a bound Armory Remote - mirrors a suit stored in that Armory and becomes its launch pod (0.1.11.292,
 *       Armory within {@link ShowcasePodRules#POD_RANGE} blocks; use again to pick the next suit, sneak-use to unlink)</li>
 *   <li>a redstone signal makes the turntable spin</li>
 * </ul>
 */
@SuppressWarnings("null")
public class ArmorShowcaseBlock extends BaseEntityBlock {
    public static final MapCodec<ArmorShowcaseBlock> CODEC = simpleCodec(ArmorShowcaseBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Base (9 px) and the glass above it. */
    private static final VoxelShape LOWER_SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 9, 16), Block.box(0, 9, 0, 16, 16, 16));
    /** Glass and the top cap. */
    private static final VoxelShape UPPER_SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 14.4, 16), Block.box(0, 14.4, 0, 16, 16, 16));
    /** Height of the base in the lower half (blocks); a side use below it switches the display mode. */
    public static final double BASE_TOP = 9 / 16.0;

    public ArmorShowcaseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false)
            .setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, HALF);
    }

    /** Either half to the base (lower) position that owns the block entity. */
    public static BlockPos basePos(BlockState state, BlockPos pos) {
        return state.hasProperty(HALF) && state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (pos.getY() + 1 >= level.getMaxBuildHeight() || !level.getBlockState(pos.above()).canBeReplaced(context)) return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(POWERED, signal(level, pos)).setValue(HALF, DoubleBlockHalf.LOWER);
    }

    /** A redstone signal at either half. */
    private static boolean signal(Level level, BlockPos base) {
        return level.hasNeighborSignal(base) || level.hasNeighborSignal(base.above());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        BlockPos base = basePos(state, pos);
        BlockState lower = level.getBlockState(base);
        if (!lower.is(this)) return;
        boolean powered = signal(level, base);
        if (powered != lower.getValue(POWERED)) level.setBlock(base, lower.setValue(POWERED, powered), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER && direction == Direction.DOWN) {
            if (!neighbor.is(this) || neighbor.getValue(HALF) != DoubleBlockHalf.LOWER) return Blocks.AIR.defaultBlockState();
            return state.setValue(FACING, neighbor.getValue(FACING)).setValue(POWERED, neighbor.getValue(POWERED));
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? UPPER_SHAPE : LOWER_SHAPE;
    }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.empty(); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ArmorShowcaseBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(HALF) != DoubleBlockHalf.LOWER) return null;
        return createTickerHelper(type, ArmoryRegistry.SHOWCASE_ENTITY.get(), ArmorShowcaseBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(basePos(state, pos)) instanceof ArmorShowcaseBlockEntity showcase))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        showcase.claim(player);
        return showcase.useItem(player, hand, stack) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos base = basePos(state, pos);
        if (!(level.getBlockEntity(base) instanceof ArmorShowcaseBlockEntity showcase)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        showcase.claim(player);
        // 0.1.10.31 (A-3): a side of the base switches the display mode; elsewhere the use turns the mannequin
        double height = hit.getLocation().y - base.getY();
        if (sideSwitches(hit.getDirection(), player.isShiftKeyDown()) && height < BASE_TOP) showcase.toggleDisplay(player);
        else showcase.useEmptyHand(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity showcase) showcase.claim(player);
    }

    /** 0.1.10.31: an empty-hand use on a side face (not sneaking) switches the display mode (0.1.11.292: on the base only). */
    public static boolean sideSwitches(Direction face, boolean sneaking) {
        return !sneaking && face.getAxis().isHorizontal();
    }

    /** 0.1.11.292: an older one-block showcase grows its glass when the space above is free. */
    static boolean growUpper(Level level, BlockPos base, BlockState state) {
        if (!state.is(ArmoryRegistry.SHOWCASE.get()) || state.getValue(HALF) != DoubleBlockHalf.LOWER) return false;
        BlockPos above = base.above();
        if (above.getY() >= level.getMaxBuildHeight()) return false;
        BlockState up = level.getBlockState(above);
        if (up.is(state.getBlock())) return false;
        if (!up.isAir()) return false;
        level.setBlock(above, state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        return true;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos base = pos.below();
            BlockState lower = level.getBlockState(base);
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) level.destroyBlock(base, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) return List.of();
        return super.getDrops(state, params);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            if (level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity showcase) {
                showcase.releasePod();
                showcase.dropContents();
            }
            if (!level.isClientSide) {
                BlockPos above = pos.above();
                BlockState up = level.getBlockState(above);
                if (up.is(this) && up.getValue(HALF) == DoubleBlockHalf.UPPER) {
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
