package com.miophas.singularity_iteration.common.blockentity.build;

import com.miophas.singularity_iteration.core.prefab.blockentity.PersistentBlockEntity;

import com.miophas.singularity_iteration.common.block.build.mio_icif_block_scaffold;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 建筑泡沫方块实体
 * 存储遮蔽器复制的方块和强化泡沫内的脚手架种类。
 */
@SuppressWarnings("null")
public class mio_icif_block_foam_entity extends PersistentBlockEntity {

    private static final String TAG_DISGUISED_BLOCK = "DisguisedBlockId";
    private static final String TAG_SOURCE_SCAFFOLD = "SourceScaffold";

    private Identifier disguisedBlockId = null;
    @Nullable
    private mio_icif_block_scaffold sourceScaffold;

    public mio_icif_block_foam_entity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.FOAM_ENTITY_TYPE.get(), pos, state);
    }

    @Nullable
    public mio_icif_block_scaffold getSourceScaffold() {
        return sourceScaffold;
    }

    public void setSourceScaffold(mio_icif_block_scaffold scaffold) {
        sourceScaffold = scaffold;
        setChanged();
    }

    public Identifier getDisguisedBlockId() {
        return disguisedBlockId;
    }

    public void setDisguisedBlockId(Identifier blockId) {
        this.disguisedBlockId = blockId;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void clearDisguise() {
        this.disguisedBlockId = null;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean hasDisguise() {
        return disguisedBlockId != null;
    }

    public Block getDisguisedBlock() {
        if (disguisedBlockId == null) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.getValue(disguisedBlockId);
        if (block == Blocks.AIR) {
            return null;
        }
        return block;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (disguisedBlockId != null) {
            tag.putString(TAG_DISGUISED_BLOCK, disguisedBlockId.toString());
        }
        if (sourceScaffold != null) {
            tag.putString(TAG_SOURCE_SCAFFOLD, BuiltInRegistries.BLOCK.getKey(sourceScaffold).toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        var previous = disguisedBlockId;
        loadDisguise(tag, registries);
        Identifier scaffoldId = Identifier.tryParse(tag.getStringOr(TAG_SOURCE_SCAFFOLD, ""));
        sourceScaffold = scaffoldId != null && BuiltInRegistries.BLOCK.getValue(scaffoldId) instanceof mio_icif_block_scaffold scaffold
                && scaffold.getStrength() >= 3 ? scaffold : null;
        // 0.1.11.24: the chunk mesh draws the disguise (DisguiseModels): a new disguise on the client re-meshes the section
        if (level != null && level.isClientSide() && !java.util.Objects.equals(previous, disguisedBlockId)) refreshClientModel();
    }

    private void refreshClientModel() {
        requestModelDataUpdate();
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_IMMEDIATE);
    }

    private void loadDisguise(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(TAG_DISGUISED_BLOCK)) {
            String idStr = tag.getStringOr(TAG_DISGUISED_BLOCK, "");
            Identifier id = Identifier.tryParse(idStr);
            if (id != null) {
                this.disguisedBlockId = id;
            } else {
                this.disguisedBlockId = null;
            }
        } else {
            this.disguisedBlockId = null;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (disguisedBlockId != null) {
            tag.putString(TAG_DISGUISED_BLOCK, disguisedBlockId.toString());
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        var previous = disguisedBlockId;
        super.handleUpdateTag(tag, registries);
        if (tag.contains(TAG_DISGUISED_BLOCK)) {
            String idStr = tag.getStringOr(TAG_DISGUISED_BLOCK, "");
            Identifier id = Identifier.tryParse(idStr);
            if (id != null) {
                this.disguisedBlockId = id;
            } else {
                this.disguisedBlockId = null;
            }
        } else {
            this.disguisedBlockId = null;
        }
        if (level != null && level.isClientSide() && !java.util.Objects.equals(previous, disguisedBlockId)) refreshClientModel();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

