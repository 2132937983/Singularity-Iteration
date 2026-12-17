package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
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
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.371: one block class for machines described by a {@link MachineDefinition}: horizontal facing and a lit
 * state, opens the machine's menu, an optional comparator signal by filled slots, and the block entity and server
 * ticker from the definition. Replaces the per-machine block classes that were copies of each other.
 */
@SuppressWarnings("null")
public class StandardMachineBlock extends mio_icif_entity_block {
    /** Shown while the machine works (block state {@code lit}, unchanged from the old block classes). */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    private final MachineDefinition<?> definition;
    private final MapCodec<StandardMachineBlock> codec;

    public StandardMachineBlock(MachineDefinition<?> definition, Properties properties) {
        super(properties);
        this.definition = definition;
        this.codec = simpleCodec(p -> new StandardMachineBlock(definition, p));
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    public MachineDefinition<?> definition() {
        return definition;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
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
        if (definition.menu() == null) return super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide()) {
            MenuProvider menu = definition.menuOf(level.getBlockEntity(pos));
            if (menu == null) player.sendSystemMessage(Component.literal("This block does not have a GUI!"));
            else if (definition.sendsPos()) player.openMenu(menu, buf -> buf.writeBlockPos(pos));
            else player.openMenu(menu);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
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
        return definition.factory().create(pos, state);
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
