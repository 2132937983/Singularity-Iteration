package com.miophas.singularity_iteration.common.block.wire;

import com.miophas.singularity_iteration.common.block.BlockStorageData;
import com.miophas.singularity_iteration.core.platform.neoforge.LegacyTransfer;

import com.miophas.singularity_iteration.core.api.energy.ICableBlock;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_foam;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.WaterEntityQueryCache;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import com.miophas.singularity_iteration.common.integration.ae2.AE2Compat;
import com.miophas.singularity_iteration.common.integration.mi.MICompat;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.phys.AABB;
import java.util.List;
import java.util.ArrayDeque;
import java.util.Queue;
import org.jetbrains.annotations.Nullable;

/**
 * Wire block.
 * It transfers energy in all directions.
 * It can be waterlogged.
 * A waterlogged wire gives electric shock damage to entities in contact with the water.
 * It supports different voltage tiers (LV, MV, HV, EV, IV).
 */
@SuppressWarnings("null")
public class mio_icif_block_wire extends mio_icif_entity_block implements SimpleWaterloggedBlock, ICableBlock {

    private static final Direction[] WATER_DIRECTIONS = Direction.values();

    // 导电范围（方块半径）

    /**
     * 电线连接调试日志开关，默认关闭。
     * 之前每次 neighborChanged 都会对 6 个方向各打一条 WARN，导致日志被同一坐标刷屏。
     * 需要排查时用 JVM 参数打开：-Dsingularity_iteration.wireConnectDebug=true
     */
    private static final boolean WIRE_CONNECT_DEBUG =
        Boolean.parseBoolean(System.getProperty("singularity_iteration.wireConnectDebug", "false"));

    /** 调试日志去重缓存（仅在开关打开时写入），避免同一个坐标+方向反复刷屏 */
    private static final java.util.Set<String> WIRE_CONNECT_DEBUG_ONCE =
        java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private static void logWireConnect(String reason, BlockPos pos, @Nullable Direction side,
                                       @Nullable BlockState state, @Nullable BlockEntity blockEntity) {
        if (!WIRE_CONNECT_DEBUG) return;
        String key = reason + "|" + pos + "|" + side;
        if (WIRE_CONNECT_DEBUG_ONCE.size() > 512) {
            WIRE_CONNECT_DEBUG_ONCE.clear();
        }
        if (!WIRE_CONNECT_DEBUG_ONCE.add(key)) return;
        Singularity_Iteration.LOGGER.warn(
            "[WireConnect-DEBUG] 电线连接受理 {} (side={}) | 原因: {} | 方块={} BE={}",
            pos, side, reason,
            state != null ? state.getBlock() : "null",
            blockEntity != null ? blockEntity.getClass().getName() : "null"
        );
    }

    /**
     * 获取电击伤害值，根据电缆等级递增
     * LV: 4点（2颗心）
     * MV: 8点（4颗心）
     * HV: 18点（9颗心）
     * EV: 40点（20颗心）
     * IV: 0点（无伤害）- IV电线是玻璃电缆，绝缘性好
     * LuV: 0点（无伤害）- 超导合金电缆，完全绝缘
     * @return 伤害值
     */
    public float getElectricDamage() {
        return cableTier.getElectricDamage();
    }
    
    public static final MapCodec<mio_icif_block_wire> CODEC = simpleCodec(mio_icif_block_wire::new);
    
    // Connection state properties
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    // Waterlogged property
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /**
     * 0.1.11.33 (cable audit W4): what surrounds the cable (scaffold, wet or set foam, disguise), one property in place of
     * the booleans foamlogged, foam_reinforced, foam_hardened and disguised. See {@link WireCasing}.
     */
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<WireCasing> CASING =
        net.minecraft.world.level.block.state.properties.EnumProperty.create("casing", WireCasing.class);

    public static WireCasing casing(BlockState state) { return state.getValue(CASING); }
    /** Foam (wet or set) fills the block. */
    public static boolean foamlogged(BlockState state) { return state.getValue(CASING).foamlogged; }
    /** The scaffold, reinforced foam or the construction wall. Without foam: a cable laid through an iron scaffold. */
    public static boolean foamReinforced(BlockState state) { return state.getValue(CASING).reinforced; }
    /** The foam around the cable has set into a CF wall or a construction wall, with the cable still inside and conducting. */
    public static boolean foamHardened(BlockState state) { return state.getValue(CASING).hardened; }
    public static boolean disguised(BlockState state) { return state.getValue(CASING).disguised; }
    public static BlockState withCasing(BlockState state, WireCasing casing) { return state.setValue(CASING, casing); }
    
    private static final int NORTH_SHAPE_BIT = 1;
    private static final int SOUTH_SHAPE_BIT = 1 << 1;
    private static final int EAST_SHAPE_BIT = 1 << 2;
    private static final int WEST_SHAPE_BIT = 1 << 3;
    private static final int UP_SHAPE_BIT = 1 << 4;
    private static final int DOWN_SHAPE_BIT = 1 << 5;
    private static final VoxelShape[] CONNECTION_SHAPES = createConnectionShapes(2);
    /**
     * 0.1.10.3: connection shapes by half width in pixels (2..6). The models draw a bare cable 4
     * pixels thick and every insulation layer adds 1 pixel on each side (6, 8, 10 pixels); before,
     * every cable used the bare 4-pixel shape, so the outline, the collision and the wrench sides
     * did not match an insulated cable.
     */
    private static final VoxelShape[][] SHAPES_BY_RADIUS = new VoxelShape[7][];
    static {
        for (int r = 2; r <= 6; r++) SHAPES_BY_RADIUS[r] = r == 2 ? CONNECTION_SHAPES : createConnectionShapes(r);
    }
    /** 0.1.11.152: shapes with a core wider than the arms (the EU detector, splitter and breaker cables), by arm * 8 + core. */
    private static final java.util.Map<Integer, VoxelShape[]> SHAPES_BY_ARM_AND_CORE = new java.util.concurrent.ConcurrentHashMap<>();
    
    // 电缆等级
    protected final CableTier cableTier;
    /** 是否为绝缘电线 */
    protected final boolean insulated;
    private final int insulationLayers;
    /** 0.1.10.3: half width of the cable in pixels, as its model draws it (see SHAPES_BY_RADIUS). */
    private final int shapeRadius;
    /** 0.1.11.152: half width of the core in pixels (its arms' half width unless the model draws a wider core). */
    private final int coreRadius;
    private static final java.util.Map<CableTier, java.util.Map<Integer, mio_icif_block_wire>> LAYERS = new java.util.HashMap<>();
    
    /**
     * Default constructor. It uses the LV tier.
     */
    public mio_icif_block_wire(Properties properties) {
        this(properties, CableTier.LV, false);
    }
    
    /**
     * Constructor with a cable tier.
     * @param properties the block properties
     * @param cableTier the cable tier
     */
    public mio_icif_block_wire(Properties properties, CableTier cableTier) {
        this(properties, cableTier, false);
    }

    /**
     * 带电压等级和绝缘标记的构造函数
     * @param properties 方块属性
     * @param cableTier 电缆等级
     * @param insulated 是否为绝缘电线（绝缘电线无触电伤害）
     */
    public mio_icif_block_wire(Properties properties, CableTier cableTier, boolean insulated) {
        this(properties, cableTier, insulated ? 1 : 0);
    }

    public mio_icif_block_wire(Properties properties, CableTier cableTier, int layers) {
        // the superconductor is flagged insulated (no shock) but its model stays bare-thin
        // 0.1.11.29: glass fibre and the superconductor are drawn 6 px thick (core and shell, 0.1.11.25): outline radius 3
        this(properties, cableTier, layers, cableTier == CableTier.UNLIMITED || cableTier == CableTier.IV && layers <= 0 ? 3
            : layers <= 0 ? 2 : Math.min(6, 2 + layers));
    }

    /**
     * 0.1.10.3: a cable whose model has its own thickness ({@code shapeRadius}, half width in pixels,
     * 2..6): the detector and splitter cables are insulated but drawn bare-thin.
     */
    protected mio_icif_block_wire(Properties properties, CableTier cableTier, int layers, int shapeRadius) {
        this(properties, cableTier, layers, shapeRadius, shapeRadius);
    }

    /**
     * 0.1.11.152: a cable whose model draws a core wider than its arms ({@code coreRadius} > {@code shapeRadius}, half widths in
     * pixels): the EU detector, splitter and breaker cables (an 8 px core, 6 px arms). Outline, collision and the wrench's core
     * all follow it.
     */
    protected mio_icif_block_wire(Properties properties, CableTier cableTier, int layers, int shapeRadius, int coreRadius) {
        super(properties);
        this.cableTier = cableTier;
        this.insulated = layers > 0;
        this.insulationLayers = layers;
        this.shapeRadius = Math.clamp(shapeRadius, 2, 6);
        this.coreRadius = Math.clamp(Math.max(coreRadius, this.shapeRadius), 2, 7);
        // 0.1.11.29: only plain cables take part in "one layer more / less": the special cables (IV, 1 layer) took the
        // place of insulated glass fibre, so rubber on glass fibre made a splitter cable
        if (getClass() == mio_icif_block_wire.class)
            LAYERS.computeIfAbsent(cableTier, ignored -> new java.util.HashMap<>()).put(layers, this);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(NORTH, false)
            .setValue(SOUTH, false)
            .setValue(EAST, false)
            .setValue(WEST, false)
            .setValue(UP, false)
            .setValue(DOWN, false)
            .setValue(WATERLOGGED, false)
            .setValue(CASING, WireCasing.NONE));
    }

    /**
     * 获取电缆等级
     */
    public CableTier getCableTier() {
        return cableTier;
    }

    /**
     * 是否为绝缘电线
     */
    public boolean isInsulated() {
        return insulated;
    }
    public int getInsulationLayers() { return insulationLayers; }
    /** 0.1.10.3: half width of the cable in pixels (2 bare, +1 per insulation layer). */
    public int getShapeRadius() { return shapeRadius; }
    /** 0.1.11.152: half width of the core in pixels (as {@link #getShapeRadius} unless the model's core is wider). */
    public int getCoreRadius() { return coreRadius; }

    public mio_icif_block_wire getBareCounterpart() {
        if (!insulated || getClass() != mio_icif_block_wire.class) return null;   // 0.1.11.29: the special cables have none
        return LAYERS.getOrDefault(cableTier, java.util.Map.of()).getOrDefault(insulationLayers - 1, null);
    }

    public mio_icif_block_wire getInsulatedCounterpart() {
        if (getClass() != mio_icif_block_wire.class) return null;
        return LAYERS.getOrDefault(cableTier, java.util.Map.of()).getOrDefault(insulationLayers + 1, null);
    }
    
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN, WATERLOGGED, CASING);
    }
    
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // foam, set foam and the scaffold around the cable fill the block
        if (foamlogged(state) || foamReinforced(state)) return Shapes.block();
        return getCombinedShape(state);
    }
    
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // wet foam has no collision (IC2); set foam and the scaffold are solid
        if (foamHardened(state) || (foamReinforced(state) && !foamlogged(state))) return Shapes.block();
        return getCombinedShape(state);
    }

    /** Iron-class scaffold (IC2: sprays into reinforced foam): a cable may be laid through it. */
    public static boolean isFoamScaffold(BlockState state) {
        return state.getBlock() instanceof com.miophas.singularity_iteration.common.block.build.mio_icif_block_scaffold scaffold
            && scaffold.getStrength() >= 3;
    }

    /** A cable is embedded in a set wall (reinforced stone or CF wall). */
    public static boolean isEmbedded(BlockState state) {
        return state.getBlock() instanceof mio_icif_block_wire && casing(state).embedded();
    }

    private static BlockState wallOf(BlockState state) {
        return foamReinforced(state)
            ? com.miophas.singularity_iteration.common.registry.mio_icif_blocks.CONSTRUCTION_WALL.get().defaultBlockState()
            : com.miophas.singularity_iteration.common.registry.mio_icif_blocks.CONSTRUCTION_FOAM_WALL.get().defaultBlockState();
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        if (isEmbedded(state)) return wallOf(state).getBlock().getExplosionResistance();
        return super.getExplosionResistance(state, level, pos, explosion);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        // an embedded cable is mined like the wall around it
        if (isEmbedded(state)) return wallOf(state).getDestroyProgress(player, level, pos);
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return foamlogged(state) && !foamHardened(state);
    }

    /** Foam around a cable sets like a free foam block (IC2 harden time and light formula). */
    @Override
    protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!foamlogged(state) || foamHardened(state)) return;
        int tickSpeed = level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
        if (tickSpeed <= 0) return;
        int hardenTime = foamReinforced(state) ? mio_icif_block_foam.HARDEN_TIME_REINFORCED : mio_icif_block_foam.HARDEN_TIME_NORMAL;
        float chance = mio_icif_block_foam.getHardenChance(level, pos, state, hardenTime) * 4096.0F / tickSpeed;
        if (random.nextFloat() < chance) hardenFoam(level, pos, state);
    }

    public static void hardenFoam(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof mio_icif_block_wire) || !casing(state).wetFoam()) return;
        level.setBlockAndUpdate(pos, state.setValue(CASING, casing(state).hardenedForm()));
        level.playSound(null, pos, SoundEvents.SAND_HIT, SoundSource.BLOCKS, 0.5F, 0.5F);
    }
    
    private VoxelShape getCombinedShape(BlockState state) {
        int connectionMask = 0;
        if (state.getValue(NORTH)) connectionMask |= NORTH_SHAPE_BIT;
        if (state.getValue(SOUTH)) connectionMask |= SOUTH_SHAPE_BIT;
        if (state.getValue(EAST)) connectionMask |= EAST_SHAPE_BIT;
        if (state.getValue(WEST)) connectionMask |= WEST_SHAPE_BIT;
        if (state.getValue(UP)) connectionMask |= UP_SHAPE_BIT;
        if (state.getValue(DOWN)) connectionMask |= DOWN_SHAPE_BIT;
        if (coreRadius != shapeRadius)
            return SHAPES_BY_ARM_AND_CORE.computeIfAbsent(shapeRadius * 8 + coreRadius, k -> createConnectionShapes(shapeRadius, coreRadius))[connectionMask];
        return SHAPES_BY_RADIUS[shapeRadius][connectionMask];
    }

    /** All 64 connection shapes of a cable {@code r} pixels in half width (core plus arms to the block faces). */
    private static VoxelShape[] createConnectionShapes(int r) {
        return createConnectionShapes(r, r);
    }

    /** 0.1.11.152: arms of half width {@code r} from the block's faces to a core of half width {@code c} (c >= r). */
    private static VoxelShape[] createConnectionShapes(int r, int c) {
        double lo = 8 - r, hi = 8 + r, clo = 8 - c, chi = 8 + c;
        VoxelShape center = Block.box(clo, clo, clo, chi, chi, chi);
        VoxelShape north = Block.box(lo, lo, 0, hi, hi, clo), south = Block.box(lo, lo, chi, hi, hi, 16);
        VoxelShape east = Block.box(chi, lo, lo, 16, hi, hi), west = Block.box(0, lo, lo, clo, hi, hi);
        VoxelShape up = Block.box(lo, chi, lo, hi, 16, hi), down = Block.box(lo, 0, lo, hi, clo, hi);
        VoxelShape[] shapes = new VoxelShape[1 << 6];
        for (int connectionMask = 0; connectionMask < shapes.length; connectionMask++) {
            VoxelShape shape = center;
            if ((connectionMask & NORTH_SHAPE_BIT) != 0) shape = Shapes.or(shape, north);
            if ((connectionMask & SOUTH_SHAPE_BIT) != 0) shape = Shapes.or(shape, south);
            if ((connectionMask & EAST_SHAPE_BIT) != 0) shape = Shapes.or(shape, east);
            if ((connectionMask & WEST_SHAPE_BIT) != 0) shape = Shapes.or(shape, west);
            if ((connectionMask & UP_SHAPE_BIT) != 0) shape = Shapes.or(shape, up);
            if ((connectionMask & DOWN_SHAPE_BIT) != 0) shape = Shapes.or(shape, down);
            shapes[connectionMask] = shape.optimize();
        }
        return shapes;
    }
    
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        FluidState fluidState = level.getFluidState(pos);
        boolean waterlogged = fluidState.getType() == Fluids.WATER;

        BlockState replacedState = level.getBlockState(pos);
        boolean foamlogged = false;
        boolean foamReinforced = false;
        if (replacedState.getBlock() instanceof mio_icif_block_foam) {
            foamlogged = true;
            foamReinforced = replacedState.getValue(mio_icif_block_foam.REINFORCED);
        } else if (isFoamScaffold(replacedState)) {
            foamReinforced = true;             // laid through an iron scaffold: sprays into reinforced foam
        }
        
        return this.defaultBlockState()
            .setValue(NORTH, canConnectTo(level, pos.north(), pos))
            .setValue(SOUTH, canConnectTo(level, pos.south(), pos))
            .setValue(EAST, canConnectTo(level, pos.east(), pos))
            .setValue(WEST, canConnectTo(level, pos.west(), pos))
            .setValue(UP, canConnectTo(level, pos.above(), pos))
            .setValue(DOWN, canConnectTo(level, pos.below(), pos))
            .setValue(WATERLOGGED, waterlogged)
            .setValue(CASING, foamlogged ? WireCasing.foamed(foamReinforced) : foamReinforced ? WireCasing.SCAFFOLD : WireCasing.NONE);
    }
    
    @Override
    public BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, net.minecraft.util.RandomSource random) {
        if (state.getValue(WATERLOGGED)) {   // 0.1.11.29: on every side, as vanilla (it was only below)
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof mio_icif_wire wire && wire.isDirectionBlocked(direction)) {
            return switch (direction) {
                case NORTH -> state.setValue(NORTH, false);
                case SOUTH -> state.setValue(SOUTH, false);
                case EAST -> state.setValue(EAST, false);
                case WEST -> state.setValue(WEST, false);
                case UP -> state.setValue(UP, false);
                case DOWN -> state.setValue(DOWN, false);
            };
        }

        boolean canConnect = canConnectTo(level, neighborPos, pos);
        return switch (direction) {
            case NORTH -> state.setValue(NORTH, canConnect);
            case SOUTH -> state.setValue(SOUTH, canConnect);
            case EAST -> state.setValue(EAST, canConnect);
            case WEST -> state.setValue(WEST, canConnect);
            case UP -> state.setValue(UP, canConnect);
            case DOWN -> state.setValue(DOWN, canConnect);
        };
    }
    
    @SuppressWarnings("unused")
    private boolean canConnectTo(BlockGetter level, BlockPos pos) {
        return canConnectTo(level, pos, null);
    }

    /**
     * Checks if the wire can connect to the block at the given position.
     * @param level the block getter
     * @param pos the target position
     * @param fromPos the position of this wire (used to calculate the direction)
     * @return true if the wire can connect
     */
    private boolean canConnectTo(BlockGetter level, BlockPos pos, @Nullable BlockPos fromPos) {
        if (fromPos != null) {
            Direction side = Direction.getNearest(pos.getX() - fromPos.getX(), pos.getY() - fromPos.getY(), pos.getZ() - fromPos.getZ(), null);
            if (side != null && !com.miophas.singularity_iteration.core.api.energy.IColoredEnergyTile.connects(
                    level.getBlockEntity(fromPos), level.getBlockEntity(pos), side)) return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof mio_icif_block_wire) {
            if (fromPos != null) {
                Direction dirToTarget = Direction.getNearest(
                    pos.getX() - fromPos.getX(),
                    pos.getY() - fromPos.getY(),
                    pos.getZ() - fromPos.getZ()
                , null);
                if (dirToTarget != null) {
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be instanceof mio_icif_wire targetWire && targetWire.isDirectionBlocked(dirToTarget.getOpposite())) {
                        return false;
                    }
                }
            }
            return true;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        // Independent transformers participate directly in the native grid and
        // deliberately expose no legacy EU capability; they still connect visually.
        if (blockEntity instanceof com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity) {
            return true;
        }
        if (blockEntity instanceof AbstractEnergyBlockEntity || blockEntity instanceof mio_icif_wire) {
            return true;
        }
        if (blockEntity instanceof IEnergyTile) {
            return true;
        }
        if (blockEntity instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity) {
            return true;
        }

        if (level instanceof net.minecraft.world.level.Level realLevel) {
            try {
                Direction side = null;
                if (fromPos != null) {
                    side = Direction.getNearest(
                        fromPos.getX() - pos.getX(),
                        fromPos.getY() - pos.getY(),
                        fromPos.getZ() - pos.getZ()
                    , null);
                }

                IEUEnergyStorage euSided = side != null ? realLevel.getCapability(EUApi.SIDED, pos, side) : null;
                IEUEnergyStorage euNull = realLevel.getCapability(EUApi.SIDED, pos, null);

                if (euSided != null || euNull != null) {
                    logWireConnect("EUApi.SIDED 非空", pos, side, state, blockEntity);
                    return true;
                }

                if (MICompat.isMILoaded()) {
                    if (side != null && MICompat.getMIStorage(realLevel, pos, side) != null) {
                        logWireConnect("MI能力 非空", pos, side, state, blockEntity);
                        return true;
                    }
                    if (MICompat.getMIStorage(realLevel, pos, null) != null) {
                        logWireConnect("MI能力(null) 非空", pos, null, state, blockEntity);
                        return true;
                    }
                }

                if (side != null && com.miophas.singularity_iteration.common.integration.gt.GTCompat.findSink(realLevel, pos, side) != null) {
                    logWireConnect("GT能力 非空", pos, side, state, blockEntity);
                    return true;
                }

                // 检查 NeoForge 原生 FE 能力
                net.neoforged.neoforge.energy.IEnergyStorage feSided = side != null
                    ? LegacyTransfer.legacyEnergy(realLevel.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, pos, side)) : null;
                net.neoforged.neoforge.energy.IEnergyStorage feNull = LegacyTransfer.legacyEnergy(realLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, pos, null));

                // 0.1.10.39: universal cables: any FE block (machines that take FE, generators that push or give it), but no
                // cable of another mod (ForeignEnergyCables)
                if ((feSided != null || feNull != null)
                        && !com.miophas.singularity_iteration.core.runtime.energy.ForeignEnergyCables.is(realLevel, pos)) {
                    return true;
                }

                if (AE2Compat.isAE2Loaded() && AE2Compat.isAe2NetworkBlock(realLevel, pos)) {
                    return true;
                }

            } catch (Exception e) {
                if (WIRE_CONNECT_DEBUG) {
                    Singularity_Iteration.LOGGER.error("[WireConnect-DEBUG] 电线连接检查异常 at {}: {}", pos, e.getMessage());
                }
                com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures.report(
                    "wire-connect", "Cable connection check against " + pos, e);
                return false;
            }
        }

        return false;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, net.minecraft.world.level.redstone.Orientation fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide()) {
            BlockEntity be = level.getBlockEntity(pos);
            boolean northBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.NORTH);
            boolean southBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.SOUTH);
            boolean eastBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.EAST);
            boolean westBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.WEST);
            boolean upBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.UP);
            boolean downBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.DOWN);

            BlockState newState = state
                .setValue(NORTH, !northBlocked && canConnectTo(level, pos.north(), pos))
                .setValue(SOUTH, !southBlocked && canConnectTo(level, pos.south(), pos))
                .setValue(EAST, !eastBlocked && canConnectTo(level, pos.east(), pos))
                .setValue(WEST, !westBlocked && canConnectTo(level, pos.west(), pos))
                .setValue(UP, !upBlocked && canConnectTo(level, pos.above(), pos))
                .setValue(DOWN, !downBlocked && canConnectTo(level, pos.below(), pos));
            if (newState != state) {
                level.setBlock(pos, newState, 3);
            }
        }
    }


    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        if (stack.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock() instanceof mio_icif_block_foam) {
                return !foamlogged(state);
            }
        }
        return super.canBeReplaced(state, context);
    }

    @Override
    protected net.minecraft.world.InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.is(net.minecraft.world.item.Items.SAND) && foamlogged(state) && !foamHardened(state)) {
            if (!level.isClientSide()) {
                hardenFoam(level, pos, state);               // IC2: sand sets foam at once
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME);
        }
        // 0.1.8.0: the cutter strips with or without Shift (the cutter item now bypasses the
        // vanilla sneak rule). The stripped rubber goes to the player, or drops when the inventory is full.
        // 0.1.11.29: not through foam or a set wall (the cable inside cannot be reached)
        if (stack.getItem() instanceof com.miophas.singularity_iteration.core.api.item.ICutterItem && !foamlogged(state)
                && getBareCounterpart() != null && level.getBlockEntity(pos) instanceof mio_icif_wire wire) {
            if (!level.isClientSide()) {
                wire.changeInsulation(getBareCounterpart());
                level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 1.3F);
                if (!player.getAbilities().instabuild) {
                    stack.hurtAndBreak(1, player, (hand == InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND));
                    ItemStack rubber = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                        net.minecraft.resources.Identifier.parse("siteration:resource/item_rubber")));
                    if (!player.getInventory().add(rubber)) Block.popResource(level, pos, rubber);
                }
            }
            return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME);
        }
        var dye = stack.get(net.minecraft.core.component.DataComponents.DYE);
        if (dye != null
                && level.getBlockEntity(pos) instanceof mio_icif_wire wire && wire.canColor(dye)) {
            if (!level.isClientSide()) {
                wire.setCableColor(dye);
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME);
        }
        // 0.1.11.29: any rubber of the c:rubber tag (as the crafting recipes), and not through foam or a wall
        if ((stack.is(RUBBER) || net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("siteration:resource/item_rubber"))
                && !foamlogged(state) && getInsulatedCounterpart() != null && level.getBlockEntity(pos) instanceof mio_icif_wire wire) {
            if (!level.isClientSide()) {
                wire.changeInsulation(getInsulatedCounterpart());
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME);
        }
        if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof mio_icif_block_foam foamBlock) {
            if (foamlogged(state)) {
                return net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (!level.isClientSide()) {
                boolean reinforced = foamBlock.defaultBlockState().getValue(mio_icif_block_foam.REINFORCED)
                    || foamReinforced(state);       // a scaffolded cable stays reinforced
                BlockState newState = state
                    .setValue(CASING, WireCasing.foamed(reinforced))
                    .setValue(WATERLOGGED, false);   // 0.1.11.29: foam drives the water out (the wall was a water source)
                level.setBlockAndUpdate(pos, newState);
                level.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
            return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME);
        }
        return net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    // 对齐 IC2：破坏被建筑泡沫包裹的线缆时，泡沫会被破坏且不可回收，
    // 线缆本体按战利品表正常掉落。此处无需掉落泡沫物品。

    /**
     * 0.1.11.30 (cable audit W1): what the cable does, on its item. The rating is the largest packet, not a flow limit;
     * the line loss follows the configured model (none by default); a bare or partly insulated cable shocks living things
     * within 1.5 blocks when a packet is above its insulation's absorption.
     */
    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> consumer, net.minecraft.world.item.TooltipFlag flag) {
        List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, display, consumer, flag);
        var grey = net.minecraft.ChatFormatting.GRAY;
        if (cableTier == CableTier.UNLIMITED)
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.any_packet").withStyle(grey));
        else
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.packet",
                String.format(java.util.Locale.ROOT, "%,d", cableTier.getPowerRating()), cableTier.getDisplayName()).withStyle(grey));
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this);
        Long milli = com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry.conductorLoss(id);
        boolean lossless = milli == null || milli <= 0 || com.miophas.singularity_iteration.common.energy.GridRulesPacket.shownLineLoss()
            == com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.LineLoss.LOSSLESS;
        tooltip.add(lossless
            ? net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.lossless").withStyle(grey)
            : net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.loss",
                String.format(java.util.Locale.ROOT, "%.3f", milli / 1000.0).replaceAll("0+$", "").replaceAll("\\.$", "")).withStyle(grey));
        int full = com.miophas.singularity_iteration.core.api.energy.CableInsulation.maximumLayers(cableTier);
        if (full == 0 || getClass() != mio_icif_block_wire.class)
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.no_shock").withStyle(grey));
        else if (insulationLayers >= full)
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.insulated_full", insulationLayers).withStyle(grey));
        else
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.siteration.cable.shock",
                (long) com.miophas.singularity_iteration.core.api.energy.CableInsulation.absorption(cableTier, insulationLayers), full)
                .withStyle(net.minecraft.ChatFormatting.GOLD));
        tooltip.forEach(consumer);
    }

    /** 0.1.11.31 (cable audit M-7): a melted cable leaves the scaffold or the set wall it was laid in (wet foam is lost, as when broken). */
    @Override
    public List<ItemStack> meltDrops(BlockState state) {
        if (foamHardened(state) && foamlogged(state)) return List.of(new ItemStack(wallOf(state).getBlock().asItem()));
        if (foamReinforced(state))
            return List.of(new ItemStack(com.miophas.singularity_iteration.common.registry.mio_icif_blocks.SCAFFOLD_IRON.get().asItem()));
        return List.of();
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder context) {
        var drops = new java.util.ArrayList<>(super.getDrops(state, context));
        // the cable's surroundings: the iron scaffold it was laid through (also under wet reinforced
        // foam, as a foam block drops it), or the set wall it is embedded in
        if (foamHardened(state) && foamlogged(state)) drops.add(new ItemStack(wallOf(state).getBlock().asItem()));
        else if (foamReinforced(state))
            drops.add(new ItemStack(com.miophas.singularity_iteration.common.registry.mio_icif_blocks.SCAFFOLD_IRON.get().asItem()));
        if (context.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)
                instanceof mio_icif_wire wire && wire.getCableColor() != net.minecraft.world.item.DyeColor.BLACK) {
            var data = new net.minecraft.nbt.CompoundTag();
            data.putString("id", net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(wire.getType()).toString());
            data.putInt("CableColor", wire.getCableColor().getId());
            for (var drop : drops) if (drop.is(asItem()))
                BlockStorageData.pack(drop, data);
        }
        return drops;
    }

    /** 0.1.11.29: rubber of any mod, as in the insulation recipes. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> RUBBER =
        net.minecraft.tags.ItemTags.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "rubber"));

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;   // 0.1.11.24: a disguise is drawn by the chunk mesh too (DisguiseModels)
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.controls(state)) {
            super.stepOn(level, pos, state, entity); return;
        }
        if (!level.isClientSide() && entity instanceof LivingEntity livingEntity) {
            if (insulated) return;
            if (level.getBlockEntity(pos) instanceof mio_icif_wire wireEntity && wireEntity.isPowered()) {
                float damage = getElectricDamage();
                if (damage > 0) {
                    Holder<DamageType> electricDamageType = level.registryAccess()
                            .lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                            .getOrThrow(DamageTypes.LIGHTNING_BOLT);
                    DamageSource electricSource = new DamageSource(electricDamageType);
                    livingEntity.hurt(electricSource, damage);
                }
            }
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean precise) {
        if (com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.controls(state)) {
            super.entityInside(state, level, pos, entity, effects, precise); return;
        }
        if (!level.isClientSide() && entity instanceof LivingEntity livingEntity) {
            if (insulated) return;
            if (level.getBlockEntity(pos) instanceof mio_icif_wire wireEntity && wireEntity.isPowered()) {
                float damage = getElectricDamage();
                if (damage > 0) {
                    Holder<DamageType> electricDamageType = level.registryAccess()
                            .lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                            .getOrThrow(DamageTypes.LIGHTNING_BOLT);
                    DamageSource electricSource = new DamageSource(electricDamageType);
                    if (state.getValue(WATERLOGGED)) {
                        // 含水电线：对连接该水体的所有生物造成伤害
                        damageEntitiesInConnectedWater(level, pos, electricSource);
                    } else {
                        livingEntity.hurt(electricSource, damage);
                    }
                }
            }
        }
        super.entityInside(state, level, pos, entity, effects, precise);
    }

    /**
     * 对连接该水体的所有生物造成触电伤害
     * 使用洪水填充算法找到所有连接的水方块，然后对这些水体中的生物造成伤害
     * @param level 世界
     * @param pos 电线位置
     * @param electricSource the electric damage source
     */
    private void damageEntitiesInConnectedWater(Level level, BlockPos pos, DamageSource electricSource) {
        if (!(level.getBlockEntity(pos) instanceof mio_icif_wire wire)
                || !wire.claimWaterDamageTick(level.getGameTime())) {
            return;
        }

        // 仅在同一 Tick 内复用水体拓扑快照，下一 Tick 重新查询，
        // 避免同 Tick 的 entityInside 回调重复遍历最多 1000 个方块。
        java.util.Set<BlockPos> connectedWaterBlocks = wire.getWaterConnectivityCache(level.getGameTime());
        if (connectedWaterBlocks == null) {
            connectedWaterBlocks = findConnectedWaterBlocks(level, pos);
            wire.cacheWaterConnectivity(level.getGameTime(), connectedWaterBlocks);
        }
        
        // Get all entities within a radius of 16 blocks.
        AABB rangeBox = new AABB(
            pos.getX() - 16, pos.getY() - 16, pos.getZ() - 16,
            pos.getX() + 16, pos.getY() + 16, pos.getZ() + 16
        );
        List<LivingEntity> entitiesInRange = WaterEntityQueryCache.query(level, rangeBox);
        
        float damage = getElectricDamage();
        for (LivingEntity targetLiving : entitiesInRange) {
            // Check if the entity is in the same body of water as the wire.
            if (isEntityInConnectedWater(targetLiving, connectedWaterBlocks)) {
                targetLiving.hurt(electricSource, damage);
            }
        }
    }

    /**
     * 使用洪水填充算法找到所有与电线连接的水方块
     * The search stays within a radius of 16 blocks to limit the performance cost.
     * @param level 世界
     * @param startPos 起始位置（电线位置）
     * @return 连接的水方块集合
     */
    private java.util.Set<BlockPos> findConnectedWaterBlocks(Level level, BlockPos startPos) {
        java.util.Set<BlockPos> visited = new java.util.HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);
        
        int maxSearchRange = 16;
        int maxBlocks = 1000; // 限制最大搜索方块数，避免性能问题
        
        while (!queue.isEmpty() && visited.size() < maxBlocks) {
            BlockPos current = queue.poll();
            
            // 检查六个方向的相邻方块
            for (Direction direction : WATER_DIRECTIONS) {
                BlockPos neighbor = current.relative(direction);
                
                // Check that the neighbor is in the search range.
                if (Math.abs(neighbor.getX() - startPos.getX()) > maxSearchRange ||
                    Math.abs(neighbor.getY() - startPos.getY()) > maxSearchRange ||
                    Math.abs(neighbor.getZ() - startPos.getZ()) > maxSearchRange) {
                    continue;
                }
                
                // Skip positions that the search already visited.
                if (visited.contains(neighbor)) {
                    continue;
                }
                
                // Check if the block is water.
                if (isWaterBlock(level, neighbor)) {
                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }
        }
        
        return visited;
    }

    /**
     * Checks if the block at the given position is water.
     * This includes water sources, flowing water and waterlogged blocks.
     * @param level the level
     * @param pos the position
     * @return true if the block is water
     */
    private boolean isWaterBlock(Level level, BlockPos pos) {
        FluidState fluidState = level.getFluidState(pos);
        if (fluidState.getType() == Fluids.WATER) {
            return true;
        }
        
        BlockState blockState = level.getBlockState(pos);
        if (blockState.getBlock() instanceof SimpleWaterloggedBlock) {
            return blockState.getValue(BlockStateProperties.WATERLOGGED);
        }
        
        return false;
    }

    /**
     * Checks if the entity is in water that connects to the wire.
     * It checks the entity position and the positions around it against the connected water blocks.
     * @param entity the entity
     * @param connectedWaterBlocks the set of connected water blocks
     * @return true if the entity is in the connected water
     */
    private boolean isEntityInConnectedWater(LivingEntity entity, java.util.Set<BlockPos> connectedWaterBlocks) {
        // Get the position of the entity.
        BlockPos entityPos = entity.blockPosition();
        
        // Check if the entity position or a position near it is a connected water block.
        // An entity can occupy more than one block. Thus, check a range of positions.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos checkPos = entityPos.offset(dx, dy, dz);
                    if (connectedWaterBlocks.contains(checkPos)) {
                        return true;
                    }
                }
            }
        }
        
        return false;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

@Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new mio_icif_wire(pos, state, cableTier, insulated);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // 0.1.10.7: a wire that the independent energy network controls does nothing in its tick but
        // count its powered state down, which is now a time comparison (AbstractWireBlockEntity):
        // it gets no ticker. Thousands of cables no longer tick every game tick.
        if (level.isClientSide() || com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.controls(state)) return null;
        return
            (l, p, s, blockEntity) -> {
                if (blockEntity instanceof mio_icif_wire wire) {
                    mio_icif_wire.tick(l, p, s, wire);
                }
            };
    }
    public void refreshConnections(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof mio_icif_block_wire)) return;

        BlockEntity be = level.getBlockEntity(pos);
        boolean northBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.NORTH);
        boolean southBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.SOUTH);
        boolean eastBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.EAST);
        boolean westBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.WEST);
        boolean upBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.UP);
        boolean downBlocked = be instanceof mio_icif_wire w && w.isDirectionBlocked(Direction.DOWN);

        BlockState newState = state
            .setValue(NORTH, !northBlocked && canConnectTo(level, pos.north(), pos))
            .setValue(SOUTH, !southBlocked && canConnectTo(level, pos.south(), pos))
            .setValue(EAST, !eastBlocked && canConnectTo(level, pos.east(), pos))
            .setValue(WEST, !westBlocked && canConnectTo(level, pos.west(), pos))
            .setValue(UP, !upBlocked && canConnectTo(level, pos.above(), pos))
            .setValue(DOWN, !downBlocked && canConnectTo(level, pos.below(), pos));
        if (newState != state) {
            level.setBlock(pos, newState, 3);
        }

        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            level.updateNeighborsAt(neighborPos, this);
        }
    }

    /** The arm of the cable hit at {@code hitVec}, or null for the core. 0.1.10.3: the core size follows the cable thickness. */
    public static Direction getHitDirection(net.minecraft.world.phys.Vec3 hitVec, BlockPos pos, BlockState state) {
        double r = coreHalf(state), lo = 0.5 - r, hi = 0.5 + r;
        double lx = hitVec.x - pos.getX();
        double ly = hitVec.y - pos.getY();
        double lz = hitVec.z - pos.getZ();

        boolean inCenterX = lx >= lo && lx <= hi;
        boolean inCenterY = ly >= lo && ly <= hi;
        boolean inCenterZ = lz >= lo && lz <= hi;

        if (inCenterX && inCenterY && inCenterZ) {
            return null;
        }

        if (inCenterX && inCenterY) {
            if (lz < lo && state.getValue(NORTH)) return Direction.NORTH;
            if (lz > hi && state.getValue(SOUTH)) return Direction.SOUTH;
        }
        if (inCenterY && inCenterZ) {
            if (lx < lo && state.getValue(WEST)) return Direction.WEST;
            if (lx > hi && state.getValue(EAST)) return Direction.EAST;
        }
        if (inCenterX && inCenterZ) {
            if (ly < lo && state.getValue(DOWN)) return Direction.DOWN;
            if (ly > hi && state.getValue(UP)) return Direction.UP;
        }

        if (lz < lo) return Direction.NORTH;
        if (lz > hi) return Direction.SOUTH;
        if (lx < lo) return Direction.WEST;
        if (lx > hi) return Direction.EAST;
        if (ly < lo) return Direction.DOWN;
        if (ly > hi) return Direction.UP;

        return null;
    }

    /** True when {@code hitVec} lies on the core of a bare (4-pixel) cable. */
    public static boolean isHitInCenter(net.minecraft.world.phys.Vec3 hitVec, BlockPos pos) {
        return inCore(hitVec, pos, 2 / 16.0);
    }

    /** 0.1.10.3: true when {@code hitVec} lies on the core of the cable in {@code state} (its own thickness). */
    public static boolean isHitInCenter(net.minecraft.world.phys.Vec3 hitVec, BlockPos pos, BlockState state) {
        return inCore(hitVec, pos, coreHalf(state));
    }

    private static boolean inCore(net.minecraft.world.phys.Vec3 hitVec, BlockPos pos, double r) {
        double lx = hitVec.x - pos.getX(), ly = hitVec.y - pos.getY(), lz = hitVec.z - pos.getZ();
        double lo = 0.5 - r - 1.0E-4, hi = 0.5 + r + 1.0E-4;
        return lx >= lo && lx <= hi && ly >= lo && ly <= hi && lz >= lo && lz <= hi;
    }

    /** Half width of the core in blocks for a cable state (bare size for any other block). */
    private static double coreHalf(BlockState state) {
        return (state.getBlock() instanceof mio_icif_block_wire wire ? wire.coreRadius : 2) / 16.0;   // 0.1.11.152: the core's
    }
}
