package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.item.IItemDistributor;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.menu.producer.ItemDistributorElcMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

@SuppressWarnings("null")
public class mio_icif_item_distributor_elc extends StatefulBlockEntity implements MenuProvider, IItemDistributor, BlockEntityCapabilities.ItemOwner, PriorityDistributor {

    public static final int BUFFER_SLOT_COUNT = 9;

    private final StoredItems itemHandler = new StoredItems(BUFFER_SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };


    private List<Direction> priority = new ArrayList<>(5);

    public mio_icif_item_distributor_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.ITEM_DISTRIBUTOR_ELC.get());
    }

    public mio_icif_item_distributor_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(type, pos, state);
    }

    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return new DistributorSidedItemHandler(side);
    }


    public List<Direction> getPriority() {
        return priority;
    }

    public Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(mio_icif_entity_block.FACING)) {
            return state.getValue(mio_icif_entity_block.FACING);
        }
        return Direction.NORTH;
    }

    public void setPriority(List<Direction> priorities) {
        this.priority.clear();
        Direction facing = getFacing();
        for (Direction side : priorities) if (side != facing && !priority.contains(side)) priority.add(side);
        setChanged();
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("inventory", itemHandler);
        s.order("priority", priority, StateIO.SYNC);
        if (s.loading()) priority.remove(getFacing());
    }

    @Override
    public void setChanged() {
        super.setChanged();
        // 0.1.10.10 (D4): throttled (was: one block update for every change, e.g. each item moved)
        if (level != null && !level.isClientSide) ClientSyncThrottle.request(this);
    }

    @Nullable
    protected IItemHandler getAdjacentItemHandler(BlockPos pos, @Nullable Direction side) {
        if (level == null) return null;
        return NeighbourCaps.at(this, Capabilities.ItemHandler.BLOCK, pos, side);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_item_distributor_elc blockEntity) {
        if (level.isClientSide()) return;

        if (blockEntity.priority.isEmpty()) return;

        boolean hasItems = false;
        for (int i = 0; i < BUFFER_SLOT_COUNT; i++) {
            if (!blockEntity.itemHandler.getStackInSlot(i).isEmpty()) {
                hasItems = true;
                break;
            }
        }
        if (!hasItems) return;

        boolean hasChangedOuter = false;

        for (Direction dir : blockEntity.priority) {
            IItemHandler target = blockEntity.getAdjacentItemHandler(pos.relative(dir), dir.getOpposite());
            if (target == null) continue;

            boolean hasChanged = false;
            boolean allEmpty = true;

            for (int i = 0; i < BUFFER_SLOT_COUNT; i++) {
                ItemStack stack = blockEntity.itemHandler.getStackInSlot(i);
                if (stack.isEmpty()) continue;

                if (ItemMoves.push(blockEntity, blockEntity.itemHandler, i, target, stack.getCount()) > 0) hasChanged = true;   // 对齐 IC2：能塞多少塞多少
                if (!blockEntity.itemHandler.getStackInSlot(i).isEmpty()) {
                    allEmpty = false;
                }
            }

            hasChangedOuter |= hasChanged;

            if (hasChanged && allEmpty) break;
        }

        if (hasChangedOuter) blockEntity.setChanged();
    }
    

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.item_distributor_elc");
    }

    @org.jetbrains.annotations.Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ItemDistributorElcMenu(containerId, playerInventory, this);
    }

    private class DistributorSidedItemHandler implements IItemHandlerModifiable {
        @Nullable
        private final Direction side;

        DistributorSidedItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            itemHandler.setStackInSlot(slot, stack);
        }

        @Override
        public int getSlots() {
            return itemHandler.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return itemHandler.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return itemHandler.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return itemHandler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return itemHandler.isItemValid(slot, stack);
        }
    }
}

