package com.miophas.singularity_iteration.common.machine;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Inventory;
import com.miophas.singularity_iteration.core.prefab.blockentity.MachineMenuBlock;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.371: one block class for machines described by a {@link MachineDefinition}: facing (horizontal, or since
 * 0.1.11.379 six ways: read it with the definition's {@code facing()}, {@link #FACING} is only the horizontal one) and a lit
 * state, opens the machine's menu, an optional comparator signal by filled slots, and the block entity and server
 * ticker from the definition. Replaces the per-machine block classes that were copies of each other.
 */
@SuppressWarnings("null")
public class StandardMachineBlock extends mio_icif_entity_block implements MachineMenuBlock {
    /** Shown while the machine works (block state {@code lit}, unchanged from the old block classes). */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    /**
     * 0.1.11.377: the other on/off states machines use, one instance per name. A machine's states come from its
     * definition ({@link MachineDefinition#states}); the block entity sets them through these constants.
     */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty WORKING = BooleanProperty.create("working");
    public static final BooleanProperty CHARGING = BooleanProperty.create("charging");
    public static final BooleanProperty DISCHARGING = BooleanProperty.create("discharging");

    /** The definition of the block being built: the block states are made in the super constructor, before fields are set. */
    private static final ThreadLocal<MachineDefinition<?>> BUILDING = new ThreadLocal<>();

    private final MachineDefinition<?> definition;
    private final MapCodec<StandardMachineBlock> codec;

    public StandardMachineBlock(MachineDefinition<?> definition, Properties properties) {
        super(building(definition, properties));
        BUILDING.remove();
        this.definition = definition;
        this.codec = simpleCodec(p -> new StandardMachineBlock(definition, p));
        BlockState state = stateDefinition.any().setValue(definition.facing(), Direction.NORTH);
        for (BooleanProperty on : definition.states()) state = state.setValue(on, false);
        registerDefaultState(state);
    }

    private static Properties building(MachineDefinition<?> definition, Properties properties) {
        BUILDING.set(definition);
        return properties;
    }

    public MachineDefinition<?> definition() {
        return definition;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        // not super: it adds the horizontal facing, and a six-way machine has another property of the same name
        MachineDefinition<?> building = BUILDING.get();
        if (building == null) throw new IllegalStateException("a StandardMachineBlock is built only from its definition");
        builder.add(building.facing());
        builder.add(building.states().toArray(new BooleanProperty[0]));
    }

    /** 0.1.11.379: a six-way machine's front is toward the player, also up and down; others as the base block. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (definition.facing() == FACING) return super.getStateForPlacement(context);
        return defaultBlockState().setValue(definition.facing(), context.getNearestLookingDirection().getOpposite());
    }

    @Nullable
    @Override
    protected IItemHandler spilledInventory(BlockEntity blockEntity) {
        IItemHandler named = definition.spillsOf(blockEntity);
        return named == null ? super.spilledInventory(blockEntity) : named;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Opens the definition's menu (0.1.11.376: a machine with no menu ignores the click, as its old block did). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!definition.opens()) return super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide()) {
            MenuProvider menu = definition.menuOf(level.getBlockEntity(pos));
            if (menu == null) player.sendSystemMessage(Component.translatable("message.mio_icif.no_screen"));
            else if (definition.sendsPos()) player.openMenu(menu, buf -> buf.writeBlockPos(pos));
            else player.openMenu(menu);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public @Nullable Component machineTitle(BlockEntity machine) {
        return definition.title();
    }

    @Override
    public @Nullable AbstractContainerMenu machineMenu(int id, Inventory inventory, BlockEntity machine) {
        return definition.create(id, inventory, machine);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return definition.comparator() != null || super.hasAnalogOutputSignal(state);
    }

    /** The definition's comparator formula. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (definition.comparator() == null) return super.getAnalogOutputSignal(state, level, pos);
        return definition.signalOf(level.getBlockEntity(pos));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return definition.type().get().create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : ticker(type, definition);
    }

    private static <T extends BlockEntity, E extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(
            BlockEntityType<T> type, MachineDefinition<E> definition) {
        return createTickerHelper(type, definition.type().get(), definition.ticker());
    }

    /** True when {@code state} is a block of {@code definition} (the menus' still-valid check). */
    public static boolean is(BlockState state, MachineDefinition<?> definition) {
        return state.getBlock() instanceof StandardMachineBlock block && block.definition == definition;
    }
}
