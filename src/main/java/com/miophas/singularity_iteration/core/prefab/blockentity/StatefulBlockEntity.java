package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;

/**
 * <b>EN:</b> A block entity that names its fields once, in {@link #state} (0.1.11.389). Saving, loading, sending to the clients and the
 * data on a picked-up item follow from it.
 * <p><b>ZH:</b> 在 {@link #state} 里把字段只写一遍的方块实体；保存、读取、发给客户端和拆下后写进物品的数据都由它得出。
 * <p><b>JA:</b> フィールドを {@link #state} に一度だけ書くブロックエンティティ。保存、読み込み、クライアントへの送信、外した
 * アイテムのデータはすべてここから決まる。
 */
public abstract class StatefulBlockEntity extends BlockEntity {
    private boolean receiving;

    protected StatefulBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Names every field; call {@code super.state(s)} first. See {@link StateIO}.
     * <p><b>ZH:</b> 列出全部字段，先调用 {@code super.state(s)}。
     * <p><b>JA:</b> すべてのフィールドを書く。最初に {@code super.state(s)} を呼ぶ。
     */
    protected void state(StateIO s) {}

    /** Takes off {@code tag} what must not travel with the item; {@code pickedUp}: it comes from a machine in the world. */
    @ApiStatus.Internal
    public final void cleanItem(CompoundTag tag, HolderLookup.Provider registries, boolean pickedUp) {
        state(new StateIO(pickedUp ? StateIO.Pass.PICK_UP : StateIO.Pass.CLEAN_ITEM, tag, registries));
    }

    /** Takes out what was saved in any inventory of this block entity and has no slot now; it falls out with the block. */
    @ApiStatus.Internal
    public final List<ItemStack> takeOverflow(HolderLookup.Provider registries) {
        StateIO pass = new StateIO(StateIO.Pass.LIST_ITEMS, new CompoundTag(), registries);
        state(pass);
        List<ItemStack> items = new ArrayList<>();
        for (StoredItems inventory : pass.inventories()) items.addAll(inventory.takeOverflow(registries));
        return items;
    }

    /** Drops {@link #takeOverflow} at this block; a block that spills its own slots calls it when it is removed. */
    @ApiStatus.Internal
    public final void dropOverflow() {
        if (level == null || level.isClientSide()) return;
        for (ItemStack stack : takeOverflow(level.registryAccess())) Block.popResource(level, worldPosition, stack);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        state(new StateIO(StateIO.Pass.SAVE, tag, registries));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state(new StateIO(receiving ? StateIO.Pass.RECEIVE : StateIO.Pass.LOAD, tag, registries));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        state(new StateIO(StateIO.Pass.SEND, tag, registries));
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        receiving = true;
        try {
            super.handleUpdateTag(tag, registries);   // NeoForge: loadAdditional
        } finally {
            receiving = false;
        }
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        receiving = true;
        try {
            super.onDataPacket(net, packet, registries);
        } finally {
            receiving = false;
        }
    }
}
