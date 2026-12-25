// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.block.energycontainer;

import com.miophas.singularity_iteration.common.blockentity.batbox.GesuInputPort;
import com.miophas.singularity_iteration.common.blockentity.batbox.GesuOutputPort;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.machine.IEnergyContainerBlock;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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

/** The energy modules of the GESU: the input and the two outputs (0.1.11.414: one block class with a {@link Port}, it was three copies). */
public class GesuPortBlock extends mio_icif_Block_GESU_Multiblock_Base {
    public static final DirectionProperty FACING = DirectionalBlock.FACING;

    /** The three modules and their voltage. */
    public enum Port {
        INPUT_IV(CableTier.IV), OUTPUT_IV(CableTier.IV), OUTPUT_LUV(CableTier.LuV);

        public final CableTier voltage;

        Port(CableTier voltage) { this.voltage = voltage; }
    }

    private final Port port;
    private final MapCodec<GesuPortBlock> codec;

    public GesuPortBlock(Port port, Properties properties) {
        super(properties);
        this.port = port;
        this.codec = simpleCodec(p -> new GesuPortBlock(port, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Port port() { return port; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (port) {
            case INPUT_IV -> new GesuInputPort(pos, state);
            case OUTPUT_IV -> GesuOutputPort.iv(pos, state);
            case OUTPUT_LUV -> GesuOutputPort.luv(pos, state);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return switch (port) {
            case INPUT_IV -> createTickerHelper(type, mio_icif_block_entities.GESU_INPUT_IV.get(), GesuInputPort::tick);
            case OUTPUT_IV -> createTickerHelper(type, mio_icif_block_entities.GESU_OUTPUT_IV.get(), GesuOutputPort::tick);
            case OUTPUT_LUV -> createTickerHelper(type, mio_icif_block_entities.GESU_OUTPUT_LUV.get(), GesuOutputPort::tick);
        };
    }

    /** Opens the core's screen while the GESU is formed, else the module's own. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide) {
            BlockEntity own = level.getBlockEntity(pos);
            if (own instanceof MultiblockEnergyPart part && part.isStructureCompleted() && part.getCorePosition() != null
                && level.getBlockEntity(part.getCorePosition()) instanceof MenuProvider core) player.openMenu(core);
            else if (own instanceof MenuProvider menu) player.openMenu(menu);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof IEnergyContainerBlock container ? container.getRedstoneSignalStrength() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }
}
