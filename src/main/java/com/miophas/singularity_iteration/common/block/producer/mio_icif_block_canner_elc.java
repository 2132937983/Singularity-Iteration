package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_canner_elc;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Block class for the canner.
 * A machine block that fills fluid into containers or drains fluid from containers.
 */
@SuppressWarnings("null")
public class mio_icif_block_canner_elc extends mio_icif_entity_block {

    // 运行状态属性，用于控制方块的光照和纹理变化
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final BooleanProperty HAS_FLUID = BooleanProperty.create("has_fluid");

    // 方块编码器，用于数据生成和序列化
    public static final MapCodec<mio_icif_block_canner_elc> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(propertiesCodec()).apply(instance, mio_icif_block_canner_elc::new));

    public mio_icif_block_canner_elc(Properties properties) {
        super(properties);
        // Register the default state: not lit.
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(LIT, false)
            .setValue(HAS_FLUID, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        // Add the LIT and HAS_FLUID properties to the block state definition.
        builder.add(LIT, HAS_FLUID);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // 使用模型渲染
        return RenderShape.MODEL;
    }

    /** Left/right are viewed from the machine front; the exact centre selects output. */
    public static boolean isLeftSide(Direction facing, BlockPos pos, BlockHitResult hit) {
        Direction left = facing.getClockWise();
        if (hit.getDirection() == left) return true;
        if (hit.getDirection() == left.getOpposite()) return false;
        Vec3 offset = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        return offset.x * left.getStepX() + offset.z * left.getStepZ() > 0.0D;
    }

    /**
     * 检查物品是否是空容器（空单元、或其他空流体容器）
     */
    private boolean isEmptyContainer(ItemStack stack) {
        if (mio_icif_cells.isEmptyCell(stack)) {
            return true;
        }

        var containedOpt = FluidUtil.getFluidContained(stack);
        if (containedOpt.isEmpty() || containedOpt.get().isEmpty()) {
            return FluidUtil.getFluidHandler(stack).isPresent();
        }

        return false;
    }

    /**
     * 玩家手持物品右键点击方块时的处理
     * 蹲下 + 点击机器左侧 → 操作输入流体槽
     * 蹲下 + 点击机器右侧 → 操作输出流体槽
     * 不蹲下 → 打开 GUI
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof mio_icif_canner_elc canner)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        // 蹲下 + 手持流体容器(含单元) → 根据命中位置判断左右侧，执行舀出或灌入
        if (player.isShiftKeyDown() && !stack.isEmpty()) {
            // 左右侧面直接选槽，其余面按命中的左右半边选槽，与玩家站位无关。
            boolean leftSide = isLeftSide(state.getValue(FACING), pos, hitResult);
            FluidTank targetTank = leftSide ? canner.getInputFluidTank() : canner.getOutputFluidTank();
            // ========== 舀出逻辑：手持空容器 → 从水槽舀出液体 ==========
            if (isEmptyContainer(stack) && targetTank.getFluidAmount() >= 1000) {
                FluidStack fluidInTank = targetTank.getFluid();
                if (!fluidInTank.isEmpty()) {
                    // 特殊处理：空单元 → 替换为对应填充单元
                    if (mio_icif_cells.isEmptyCell(stack)) {
                        Fluid fluidType = fluidInTank.getFluid();
                        ItemStack filledCell = mio_icif_cells.getFilledCellForFluidStack(fluidType);
                        if (!filledCell.isEmpty()) {
                            int cellsToFill = Math.min(Math.min(stack.getCount(), filledCell.getMaxStackSize()), targetTank.getFluidAmount() / 1000);
                            if (cellsToFill > 0) {
                                targetTank.drain(cellsToFill * 1000, IFluidHandler.FluidAction.EXECUTE);
                                canner.setChanged();

                                if (!player.getAbilities().instabuild) {
                                    if (stack.getCount() == 1) {
                                        player.setItemInHand(hand, filledCell);
                                    } else {
                                        stack.shrink(cellsToFill);
                                        ItemStack filledCells = filledCell.copyWithCount(cellsToFill);
                                        if (!player.getInventory().add(filledCells)) {
                                            player.drop(filledCells, false);
                                        }
                                    }
                                }
                                level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                                return InteractionResult.SUCCESS;
                            }
                        }
                    }

                    // 其他流体容器 → 通过 FluidUtil 填充
                    {
                        var handlerOpt = FluidUtil.getFluidHandler(stack.copyWithCount(1));
                        if (handlerOpt.isPresent()) {
                            var handler = handlerOpt.get();
                            if (ContainerToTank.fillCopiedContainer(targetTank, handler, 1000)) {
                                canner.setChanged();

                                if (!player.getAbilities().instabuild) {
                                    if (stack.getCount() == 1) {
                                        player.setItemInHand(hand, handler.getContainer());
                                    } else {
                                        stack.shrink(1);
                                        if (!player.getInventory().add(handler.getContainer())) {
                                            player.drop(handler.getContainer(), false);
                                        }
                                    }
                                }
                                level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                                return InteractionResult.SUCCESS;
                            }
                        }
                    }
                }
            }

            // Prepare a detached single container; never mutate the player's live stack on failure.
            ItemStack containerAfterFill;
            boolean transferred;
            if (mio_icif_cells.isFluidCell(stack)) {
                FluidStack content = mio_icif_cells.getCellFluid(stack);
                if (content.isEmpty()) return InteractionResult.FAIL;
                containerAfterFill = mio_icif_cells.getEmptyCellForStack(stack);
                transferred = !containerAfterFill.isEmpty() && ContainerToTank.fillOwnedTank(targetTank, content);
            } else {
                var handlerOpt = FluidUtil.getFluidHandler(stack.copyWithCount(1));
                if (handlerOpt.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
                var handler = handlerOpt.get();
                transferred = ContainerToTank.emptyCopiedContainer(targetTank, handler);
                containerAfterFill = handler.getContainer();
            }
            if (!transferred) return InteractionResult.FAIL;
            canner.setChanged();
            if (!player.getAbilities().instabuild) {
                if (stack.getCount() == 1) {
                    player.setItemInHand(hand, containerAfterFill);
                } else {
                    stack.shrink(1);
                    if (!containerAfterFill.isEmpty() && !player.getInventory().add(containerAfterFill)) {
                        player.drop(containerAfterFill, false);
                    }
                }
            }
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }

        // 其他情况打开GUI
        MenuProvider menuProvider = new SimpleMenuProvider(
            (containerId, playerInventory, playerEntity) -> new com.miophas.singularity_iteration.common.menu.producer.CannerElcMenu(containerId, playerInventory, canner),
            Component.translatable("container.siteration.canner_elc")
        );
        player.openMenu(menuProvider);
        return InteractionResult.SUCCESS;
    }

    /**
     * 玩家右键点击方块时的处理
     * 打开 GUI 界面
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof mio_icif_canner_elc canner) {
                MenuProvider menuProvider = new SimpleMenuProvider(
                    (containerId, playerInventory, playerEntity) -> new com.miophas.singularity_iteration.common.menu.producer.CannerElcMenu(containerId, playerInventory, canner),
                    Component.translatable("container.siteration.canner_elc")
                );
                player.openMenu(menuProvider);
            } else {
                player.sendSystemMessage(Component.literal("This block does not have a GUI!"));
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    /**
     * Handles the removal of the block.
     * Drops the items that are in the block entity.
     */
    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, net.minecraft.world.level.block.entity.BlockEntity removedEntity) {
        if (level.isClientSide()) {
            super.beforeBlockEntityRemoval(state, level, pos, newState, removedEntity);
            return;
        }
        if (state.getBlock() != newState.getBlock()) {
            BlockEntity blockEntity = removedEntity;
            if (blockEntity instanceof mio_icif_canner_elc canner) {
                // Drop all items in the inventory.
                for (int i = 0; i < canner.getItemHandler().getSlots(); i++) {
                    ItemStack stack = canner.getItemHandler().getStackInSlot(i);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                    }
                }
            }
            super.beforeBlockEntityRemoval(state, level, pos, newState, removedEntity);
        }
    }

    /**
     * 是否有模拟输出信号（用于红石比较器）
     */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /**
     * 获取模拟输出信号强度（用于红石比较器）
     * 根据机器的工作进度输出信号强度
     */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof mio_icif_canner_elc canner) {
            // 根据流体槽的填充程度输出信号
            int inputAmount = canner.getInputFluidAmount();
            int outputAmount = canner.getOutputFluidAmount();
            int totalFluid = inputAmount + outputAmount;
            int maxFluid = canner.getInputFluidCapacity() + canner.getOutputFluidCapacity();
            return Math.min(15, (totalFluid * 15) / Math.max(1, maxFluid));
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return mio_icif_block_entities.CANNER_ELC_ENTITY_TYPE.get().create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, mio_icif_block_entities.CANNER_ELC_ENTITY_TYPE.get(),
            (world, pos, state1, blockEntity) -> mio_icif_canner_elc.tick(world, pos, state1, blockEntity));
    }
}
