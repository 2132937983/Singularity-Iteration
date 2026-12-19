// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.storage;

import com.miophas.singularity_iteration.common.block.ConnectedFaces;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** An energy storage box of the {@link StorageTier} table: its front, which gives the energy, turns six ways (0.1.11.414). */
public class StorageBoxBlock extends mio_icif_entity_block {
    private final StorageTier tier;
    private final Supplier<BlockEntityType<StorageBoxBlockEntity>> type;
    private final MapCodec<StorageBoxBlock> codec;

    public StorageBoxBlock(StorageTier tier, Supplier<BlockEntityType<StorageBoxBlockEntity>> type, Properties properties) {
        this(tier, type, properties, (t, p) -> new StorageBoxBlock(t, type, p));
    }

    protected StorageBoxBlock(StorageTier tier, Supplier<BlockEntityType<StorageBoxBlockEntity>> type, Properties properties,
                              BiFunction<StorageTier, Properties, StorageBoxBlock> copy) {
        super(properties);
        this.tier = tier;
        this.type = type;
        this.codec = simpleCodec(p -> copy.apply(tier, p));
        registerDefaultState(ConnectedFaces.none(stateDefinition.any().setValue(facing(), Direction.NORTH)));
    }

    public StorageTier tier() { return tier; }

    /** The property of the front (read while the block is being built: a constant). */
    protected DirectionProperty facing() { return DirectionalBlock.FACING; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ConnectedFaces.add(builder);   // 0.1.11.269
        builder.add(facing());
    }

    /** The front faces the player, as a vanilla dispenser; the faces link to the blocks around (0.1.11.269). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return ConnectedFaces.of(defaultBlockState().setValue(facing(), front(context)), context.getLevel(), context.getClickedPos());
    }

    protected Direction front(BlockPlaceContext context) { return context.getNearestLookingDirection().getOpposite(); }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return ConnectedFaces.update(super.updateShape(state, direction, neighborState, level, pos, neighborPos), direction, neighborState);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    public StorageBoxBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageBoxBlockEntity(type.get(), tier, pos, state);
    }

    /** The storage of the box in {@code state}: the factory of every box's and pad's block entity type. */
    public static StorageBoxBlockEntity create(BlockPos pos, BlockState state) {
        return ((StorageBoxBlock) state.getBlock()).newBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, type.get(), ticker());
    }

    protected BlockEntityTicker<StorageBoxBlockEntity> ticker() { return AbstractEnergyStorageBlockEntity::tick; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MenuProvider menu) player.openMenu(menu);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void addBlockTooltip(ItemStack stack, List<Component> tooltip) {
        long stored = getStoredEnergyFromStack(stack);
        if (stored >= 0) tooltip.add(Component.translatable("tooltip.mio_icif.energy_container.stored", stored, tier.capacity).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.mio_icif.energy_container.capacity", tier.capacity).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mio_icif.energy_container.io_rate", tier.rate()).withStyle(ChatFormatting.GRAY));
    }

    // ---- redstone: the box's redstone mode decides -------------------------------------------------------------------

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof AbstractEnergyStorageBlockEntity box ? box.getRedstoneSignalStrength() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }
}
