package com.miophas.singularity_iteration.common.blockentity.build;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_scaffold;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 建筑泡沫方块实体
 * 存储遮蔽器复制的方块和强化泡沫内的脚手架种类。
 */
@SuppressWarnings("null")
public class mio_icif_block_foam_entity extends com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity {

    private static final String TAG_DISGUISED_BLOCK = "DisguisedBlockId";
    private static final String TAG_SOURCE_SCAFFOLD = "SourceScaffold";

    private ResourceLocation disguisedBlockId = null;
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

    public ResourceLocation getDisguisedBlockId() {
        return disguisedBlockId;
    }

    public void setDisguisedBlockId(ResourceLocation blockId) {
        this.disguisedBlockId = blockId;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void clearDisguise() {
        this.disguisedBlockId = null;
        setChanged();
        if (level != null && !level.isClientSide) {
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
        Block block = BuiltInRegistries.BLOCK.get(disguisedBlockId);
        if (block == Blocks.AIR) {
            return null;
        }
        return block;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        var previous = disguisedBlockId;
        disguisedBlockId = s.opt(TAG_DISGUISED_BLOCK, disguisedBlockId, StateIO.SYNC);
        var scaffold = s.opt(TAG_SOURCE_SCAFFOLD, sourceScaffold == null ? null : BuiltInRegistries.BLOCK.getKey(sourceScaffold));
        if (!s.loading()) return;
        sourceScaffold = scaffold != null && BuiltInRegistries.BLOCK.get(scaffold) instanceof mio_icif_block_scaffold block
                && block.getStrength() >= 3 ? block : null;
        if (level != null && level.isClientSide && !java.util.Objects.equals(previous, disguisedBlockId)) refreshClientModel();
    }

    private void refreshClientModel() {
        requestModelDataUpdate();
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_IMMEDIATE);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

