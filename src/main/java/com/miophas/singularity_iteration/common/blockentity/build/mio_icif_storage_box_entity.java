package com.miophas.singularity_iteration.common.blockentity.build;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.item.IStorageBlock;

import com.miophas.singularity_iteration.common.block.build.mio_icif_storage_box;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.menu.storage.StorageBoxMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.item.LargeStackContainer;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;

@SuppressWarnings("null")
public class mio_icif_storage_box_entity extends StatefulBlockEntity implements Container, MenuProvider, IStorageBlock,
        LargeStackContainer {

    private final String storageType;
    private int slotCount;
    private MachineItemHandler itemHandler;

    /** The material and the size come from the block. */
    public mio_icif_storage_box_entity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.STORAGE_BOX_ENTITY_TYPE.get(), pos, state);
        var block = (mio_icif_storage_box) state.getBlock();
        this.storageType = block.getStorageType();
        this.slotCount = block.getSlotCount();
        this.itemHandler = newHandler(slotCount);
    }

    private MachineItemHandler newHandler(int size) {
        return new MachineItemHandler(SlotLayout.builder().extra(size).build()) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return acceptsStack(stack) && super.isItemValid(slot, stack);
            }
        };
    }

    @Override
    public int getContainerSize() {
        return slotCount;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot >= 0 && slot < itemHandler.getSlots()) {
            return itemHandler.getStackInSlot(slot);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int toRemove = Math.min(amount, stack.getCount());
        ItemStack result = stack.copyWithCount(toRemove);
        stack.shrink(toRemove);
        if (stack.isEmpty()) {
            itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        }
        setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < itemHandler.getSlots()) {
            itemHandler.setStackInSlot(slot, stack);
            // 0.1.10.16: the per-stack limit (an SI coin keeps up to 9,999, see LargeStackContainer). The
            // plain limit is 99 now that the global container mixin is gone and would cut a coin stack.
            int limit = getMaxStackSize(stack);
            if (stack.getCount() > limit) {
                stack.setCount(limit);
            }
            setChanged();
        }
    }

    @Override
    public void setChanged() {
        super.setChanged();
        // 0.1.10.10 (D4): throttled (was: one block update for every change, e.g. each item moved)
        if (level != null && !level.isClientSide) ClientSyncThrottle.request(this);
    }

    @Override
    public boolean stillValid(Player player) {
        if (level == null) return false;
        if (level.getBlockEntity(worldPosition) != this) return false;
        return player.canInteractWithBlock(worldPosition, 4.0);
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            itemHandler.setStackInSlot(i, ItemStack.EMPTY);
        }
        setChanged();
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.io("StorageType", storageType);   // for older versions; the block knows it
        int count = s.io("SlotCount", slotCount);
        if (count != slotCount) {
            slotCount = count;
            itemHandler = newHandler(count);
        }
        s.items("Items", itemHandler);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.storage_box." + this.storageType);
    }

    public String getStorageType() {
        return this.storageType;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new StorageBoxMenu(containerId, playerInventory, this);
    }

    public MachineItemHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * A filled storage box (its contents travel in the item) cannot go into another one: boxes
     * nested in boxes grew the item data without bound and could exceed the network packet limit.
     * 0.1.11.411: nor by way of a shulker box or another item that holds filled boxes.
     */
    public static boolean acceptsStack(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof mio_icif_storage_box) return !stack.has(DataComponents.BLOCK_ENTITY_DATA);
        var inside = stack.get(DataComponents.CONTAINER);
        return inside == null || inside.nonEmptyStream().allMatch(mio_icif_storage_box_entity::acceptsStack);
    }
}
