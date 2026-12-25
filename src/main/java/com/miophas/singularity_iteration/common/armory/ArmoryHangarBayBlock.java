package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.445: a bay of the full-size hangar ({@link HangarHall}): one item, three blocks high, the place of one suit. In the wall
 * of a hangar the pad gives it the number of its suit; anywhere else it is an empty stand. The bay holds no items: the suit that
 * stands in it stays in the Armory. Use it (with no block in the hand) to put that suit on, sneak-use it to open the Armory at it.
 */
@SuppressWarnings("null")
public class ArmoryHangarBayBlock extends Block {
    public enum Part implements StringRepresentable {
        LOW("low"), MIDDLE("middle"), HIGH("high");

        private final String key;

        Part(String key) { this.key = key; }

        @Override public String getSerializedName() { return key; }
    }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** The suit it carries, 1..6; 0: not in the wall of a hangar. */
    public static final IntegerProperty NUMBER = IntegerProperty.create("number", 0, HangarHall.BAYS);
    /** The lamp in the crown burns. */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    /** A suit stands in it: nobody walks through. */
    public static final BooleanProperty HELD = BooleanProperty.create("held");

    /** What stops a body, by part, held and quarter turn: the wall behind; the base or the crown; the suit. */
    private static final VoxelShape[][][] BODY = new VoxelShape[3][2][4];

    static {
        for (int t = 0; t < 4; t++) {
            VoxelShape wall = ArmoryHangarPostBlock.box(0, 0, 9, 16, 16, 16, t), suit = ArmoryHangarPostBlock.box(3, 0, 0, 13, 16, 9, t);
            for (Part p : Part.values()) {
                VoxelShape s = switch (p) {
                    case LOW -> Shapes.or(wall, Block.box(0, 0, 0, 16, 3, 16));
                    case MIDDLE -> wall;
                    case HIGH -> Shapes.or(wall, ArmoryHangarPostBlock.box(0, 11, 3, 16, 15, 16, t));
                };
                BODY[p.ordinal()][0][t] = s;
                BODY[p.ordinal()][1][t] = p == Part.HIGH ? s : Shapes.or(s, suit);
            }
        }
    }

    public ArmoryHangarBayBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.LOW).setValue(NUMBER, 0)
            .setValue(LIT, false).setValue(HELD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, NUMBER, LIT, HELD);
    }

    /** The lowest block of the bay. */
    public static BlockPos basePos(BlockState state, BlockPos pos) { return pos.below(state.getValue(PART).ordinal()); }

    /** Where the pad of this bay is, or null while it stands alone. */
    @Nullable
    static BlockPos padOf(BlockState state, BlockPos pos) {
        int n = state.getValue(NUMBER);
        if (n == 0) return null;
        HangarHall.Bay bay = HangarHall.bay(n - 1);
        HangarHall.Cell cell = HangarHall.BAY_CELLS.get((n - 1) * 3 + state.getValue(PART).ordinal());
        return HangarRules.padOf(pos, cell, HangarRules.facing(HangarRules.turn(state.getValue(FACING)) - bay.turn()));
    }

    /** Whether {@code state} is part {@code part} of a bay, whatever its number. */
    static boolean is(BlockState state, int part) {
        return state.getBlock() instanceof ArmoryHangarBayBlock && state.getValue(PART).ordinal() == part;
    }

    /** Whether {@code state} is a part of a bay that costs and drops nothing: its lowest part stands for the item. */
    public static boolean free(BlockState state) { return state.getBlock() instanceof ArmoryHangarBayBlock && state.getValue(PART) != Part.LOW; }

    static BlockState loose(BlockState state) { return state.setValue(NUMBER, 0).setValue(LIT, false).setValue(HELD, false); }

    // ------------------------------------------------------------------ three blocks, one item
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (pos.getY() + 2 >= level.getMaxBuildHeight()) return null;
        for (int i = 1; i < 3; i++) if (!level.getBlockState(pos.above(i)).canBeReplaced(context)) return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        level.setBlock(pos.above(), state.setValue(PART, Part.MIDDLE), UPDATE_ALL);
        level.setBlock(pos.above(2), state.setValue(PART, Part.HIGH), UPDATE_ALL);
    }

    /** A part whose neighbour of the same bay is gone goes too, by hand, by explosion or by piston. The lowest part drops the item. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        int part = state.getValue(PART).ordinal(), other = part + direction.getStepY();
        if (direction.getAxis() == Direction.Axis.Y && other >= 0 && other < 3 && !is(neighbour, other)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    /** Broken by a player at any part: the lowest part drops the item once (not in creative mode), the rest follows. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(PART) != Part.LOW) {
            BlockPos base = basePos(state, pos);
            if (is(level.getBlockState(base), 0)) level.destroyBlock(base, !player.isCreative() && player.hasCorrectToolForDrops(state), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.LOW ? super.getDrops(state, params) : List.of();
    }

    // ------------------------------------------------------------------ use
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        BlockPos pad = padOf(state, pos);
        if (pad == null || stack.isEmpty() || !(level.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hangar))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.getItem() instanceof ArmoryRemoteItem) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            hangar.useRemote(player, stack);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos pad = padOf(state, pos);
        if (pad == null || !(level.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hangar)) return InteractionResult.PASS;
        if (!player.isShiftKeyDown() && player.getMainHandItem().getItem() instanceof BlockItem) return InteractionResult.PASS;      // who builds here does not change clothes
        if (level.isClientSide) return InteractionResult.SUCCESS;
        hangar.useBay(player, state.getValue(NUMBER) - 1);
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------ shape
    /** The whole cell can be aimed at, so that a click on the suit reaches its bay. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.block(); }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BODY[state.getValue(PART).ordinal()][state.getValue(HELD) ? 1 : 0][HangarRules.turn(state.getValue(FACING))];
    }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.empty(); }
    @Override protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }
    @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1.0F; }

    // ------------------------------------------------------------------ a bay that lost its pad while it was unloaded
    @Override
    protected boolean isRandomlyTicking(BlockState state) { return state.getValue(NUMBER) != 0; }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos pad = padOf(state, pos);
        if (pad != null && level.isLoaded(pad) && !(level.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hangar && hangar.hall()))
            level.setBlock(pos, loose(state), UPDATE_CLIENTS);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : loose(rotate(state, mirror.getRotation(state.getValue(FACING))));
    }
}
