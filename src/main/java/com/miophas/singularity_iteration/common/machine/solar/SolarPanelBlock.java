// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.solar;

import com.miophas.singularity_iteration.common.block.ConnectedFaces;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A solar panel of the {@link SolarPanel} table (0.1.11.414). */
public class SolarPanelBlock extends mio_icif_entity_block {
    /** The panel being built: the block states are made in the super constructor, before fields are set. */
    private static final ThreadLocal<SolarPanel> BUILDING = new ThreadLocal<>();

    private final SolarPanel panel;
    private final MapCodec<SolarPanelBlock> codec;

    public SolarPanelBlock(SolarPanel panel, Properties properties) {
        super(building(panel, properties));
        BUILDING.remove();
        this.panel = panel;
        this.codec = simpleCodec(p -> new SolarPanelBlock(panel, p));
        registerDefaultState(ConnectedFaces.none(defaultBlockState()));   // 0.1.11.269
    }

    private static Properties building(SolarPanel panel, Properties properties) {
        BUILDING.set(panel);
        return properties;
    }

    public SolarPanel panel() { return panel; }

    /** A panel that ties to its neighbours shows it (0.1.11.269); one that does not has no such states. */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SolarPanel building = BUILDING.get();
        if (building.tie != SolarFootprint.Tie.NONE) ConnectedFaces.add(builder);
        builder.add(building.lamp);
        super.createBlockStateDefinition(builder);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    /** 0.1.11.154: the models (SCXSYGL) reach into the cells around them and hide no neighbour's face. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.empty(); }

    /** 0.1.11.154: not where the cells its model reaches into are taken ({@link SolarFootprint}). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context).setValue(panel.lamp, false);
        return ConnectedFaces.of(SolarFootprint.place(context, state), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return ConnectedFaces.update(super.updateShape(state, direction, neighborState, level, pos, neighborPos), direction, neighborState);
    }

    @Override
    public SolarPanelBlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SolarPanelBlockEntity(panel, pos, state); }

    /** The panel in {@code state}: the factory of every panel's block entity type. */
    public static SolarPanelBlockEntity create(BlockPos pos, BlockState state) {
        return ((SolarPanelBlock) state.getBlock()).newBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, panel.type.get(), SolarPanelBlockEntity::tick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MenuProvider menu) player.openMenu(menu);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
