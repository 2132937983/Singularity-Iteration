package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.settings.SideSettings;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.item.IItemDistributor;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.menu.producer.ItemDistributorElcMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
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
        Direction facing = getFacing();
        List<Direction> next = new ArrayList<>(5);
        for (Direction side : priorities) if (side != facing && !next.contains(side)) next.add(side);
        if (next.equals(priority)) return;
        priority.clear();
        priority.addAll(next);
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

    /** It uses no energy. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.slots", BUFFER_SLOT_COUNT, SpecSheet.Unit.COUNT);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        SideSettings.order(out, priority, this::setPriority);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (priority.isEmpty()) {
            out.add(MachineProblem.of(MachineProblem.Cause.SETTING).about(Explain.about("output_sides")));
            return;
        }
        List<IItemHandler> targets = new ArrayList<>();
        for (Direction side : priority) {
            IItemHandler target = getAdjacentItemHandler(worldPosition.relative(side), side.getOpposite());
            if (target != null) targets.add(target);
        }
        for (int i = 0; i < BUFFER_SLOT_COUNT; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            if (targets.isEmpty()) {
                out.add(MachineProblem.of(MachineProblem.Cause.NO_TAKER).about(Explain.about("inventory_beside")).at(i));
                return;
            }
            boolean taken = false;
            for (IItemHandler target : targets)
                taken |= ItemHandlerHelper.insertItemStacked(target, stack.copy(), true).getCount() < stack.getCount();
            if (!taken) {
                out.add(Explain.item(MachineProblem.Cause.OUTPUT_FULL, itemHandler, i));
                return;
            }
        }
    }

    /** 0.1.11.457: what it passed on last, and when; not saved. */
    private @Nullable Item moved;
    private long movedAt = Long.MIN_VALUE / 2;

    /** 0.1.11.457: on its belt lies what waits in it, or what it has just passed on. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        boolean moving = level != null && level.getGameTime() - movedAt <= 20;
        out.running(moving);
        ItemStack waits = ItemStack.EMPTY;
        int used = 0;
        for (int i = 0; i < BUFFER_SLOT_COUNT; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty() && used++ == 0) waits = stack;
        }
        if (waits.isEmpty() && moving) waits = new ItemStack(moved);
        if (waits.isEmpty()) return;
        out.level((double) used / BUFFER_SLOT_COUNT);
        out.work(waits, ItemStack.EMPTY, 0, 0, true);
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

                Item what = stack.getItem();
                if (ItemMoves.push(blockEntity, blockEntity.itemHandler, i, target, stack.getCount()) > 0) {   // 对齐 IC2：能塞多少塞多少
                    hasChanged = true;
                    blockEntity.moved = what;
                    blockEntity.movedAt = level.getGameTime();
                }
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

