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
import net.neoforged.neoforge.items.IItemHandler;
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

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof MenuProvider menu) player.openMenu(menu);
            else player.sendSystemMessage(Component.literal("This block does not have a GUI!"));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return definition.comparatorByFill() || super.hasAnalogOutputSignal(state);
    }

    /** The share of non-empty slots, 0..15 (as the old basic machine blocks). */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!definition.comparatorByFill()) return super.getAnalogOutputSignal(state, level, pos);
        if (!(level.getBlockEntity(pos) instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity machine))
            return 0;
        IItemHandler handler = machine.getItemHandler();
        int slots = handler.getSlots(), filled = 0;
        for (int i = 0; i < slots; i++) if (!handler.getStackInSlot(i).isEmpty()) filled++;
        return slots == 0 ? 0 : filled * 15 / slots;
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
