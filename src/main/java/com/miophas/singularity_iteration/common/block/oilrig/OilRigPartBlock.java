package com.miophas.singularity_iteration.common.block.oilrig;

import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.oilrig.OilRigCoreBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_output_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_input_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_dimension_oil_rig_core_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_core_entity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import com.mojang.serialization.MapCodec;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The two cores and the input and output modules of the oil rigs: six-way blocks without a screen (0.1.11.414: it was four copies). */
@SuppressWarnings("null")
public class OilRigPartBlock extends mio_icif_Block_OilRig_Multiblock_Base {
    public static final DirectionProperty FACING = DirectionalBlock.FACING;
    public static final int TANK_CAPACITY = 128_000;

    public enum Part {
        CORE, DIMENSION_CORE, INPUT, OUTPUT;

        public boolean isCore() { return this == CORE || this == DIMENSION_CORE; }
    }

    private final Part part;
    private final MapCodec<OilRigPartBlock> codec;

    public OilRigPartBlock(Part part, Properties properties) {
        super(properties);
        this.part = part;
        this.codec = simpleCodec(p -> new OilRigPartBlock(part, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Part part() { return part; }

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
        return switch (part) {
            case CORE -> new mio_icif_oil_rig_core_entity(pos, state);
            case DIMENSION_CORE -> new mio_icif_dimension_oil_rig_core_entity(pos, state);
            case INPUT -> new mio_icif_oil_rig_input_entity(pos, state);
            case OUTPUT -> new mio_icif_oil_rig_output_entity(pos, state);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return switch (part) {
            case CORE -> createTickerHelper(type, mio_icif_block_entities.OIL_RIG_CORE.get(), OilRigCoreBlockEntity::tick);
            case DIMENSION_CORE -> createTickerHelper(type, mio_icif_block_entities.DIMENSION_OIL_RIG_CORE.get(), OilRigCoreBlockEntity::tick);
            case INPUT -> createTickerHelper(type, mio_icif_block_entities.OIL_RIG_INPUT.get(), mio_icif_oil_rig_input_entity::tick);
            case OUTPUT -> createTickerHelper(type, mio_icif_block_entities.OIL_RIG_OUTPUT.get(), mio_icif_oil_rig_output_entity::tick);
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("gui.mio_icif.oil_rig.use_panel").withStyle(ChatFormatting.YELLOW), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void addBlockTooltip(ItemStack stack, List<Component> tooltip) {
        switch (part) {
            case CORE -> core(tooltip, "core", mio_icif_oil_rig_core_entity.NUMBERS);
            case DIMENSION_CORE -> core(tooltip, "dimension_core", mio_icif_dimension_oil_rig_core_entity.NUMBERS);
            case INPUT -> {
                line(tooltip, "input_module", ChatFormatting.AQUA);
                line(tooltip, "input_rate", ChatFormatting.GRAY, CableTier.HV.powerRating);
                line(tooltip, "capacity", ChatFormatting.GRAY, 50_000L);
            }
            case OUTPUT -> {
                line(tooltip, "output_module", ChatFormatting.RED);
                line(tooltip, "tank_capacity", ChatFormatting.GRAY, TANK_CAPACITY / 1000);
            }
        }
    }

    private static void core(List<Component> tooltip, String name, OilRigCoreBlockEntity.Numbers numbers) {
        line(tooltip, name, ChatFormatting.LIGHT_PURPLE);
        line(tooltip, "multiblock_hint", ChatFormatting.YELLOW);
        line(tooltip, "capacity", ChatFormatting.GRAY, numbers.capacity());
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.translatable("tooltip.mio_icif.oil_rig." + key, args).withStyle(colour));
    }
}
