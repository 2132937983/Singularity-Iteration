package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Keeps the flat NBT layout of SI block entities while using the value I/O lifecycle.
 * Existing machines and addons can continue to override the CompoundTag hooks.
 */
@SuppressWarnings("deprecation")
public abstract class PersistentBlockEntity extends BlockEntity {
    private static final MapCodec<CompoundTag> COMPOUND_FIELDS = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);
    private static final MapCodec<PersistentBlockEntity> SAVE_FIELDS = new MapCodec<>() {
        @Override
        public <T> RecordBuilder<T> encode(PersistentBlockEntity entity, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            HolderLookup.Provider registries;
            if (ops instanceof RegistryOps<?> registryOps
                && registryOps.lookupProvider instanceof RegistryOps.HolderLookupAdapter adapter) {
                registries = adapter.lookupProvider;
            } else {
                var level = entity.getLevel();
                registries = level == null ? RegistryAccess.EMPTY : level.registryAccess();
            }
            CompoundTag tag = new CompoundTag();
            entity.saveAdditional(tag, registries);
            return COMPOUND_FIELDS.encode(tag, ops, prefix);
        }

        @Override
        public <T> DataResult<PersistentBlockEntity> decode(DynamicOps<T> ops, MapLike<T> input) {
            return DataResult.error(() -> "Block entity persistence writes into an existing tag");
        }

        @Override
        public <T> Stream<T> keys(DynamicOps<T> ops) {
            return Stream.empty();
        }
    };

    protected PersistentBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        var level = getLevel();
        if (level != null && state.getBlock() instanceof BlockEntityRemoval removal) {
            removal.beforeBlockEntityRemoval(state, level, pos, level.getBlockState(pos), this);
        } else {
            super.preRemoveSideEffects(pos, state);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(SAVE_FIELDS, this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        loadAdditional(readTag(input), input.lookup());
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        handleUpdateTag(readTag(input), input.lookup());
    }

    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {}

    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {}

    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
    }

    public static CompoundTag readTag(ValueInput input) {
        return input.read(COMPOUND_FIELDS).orElseGet(CompoundTag::new);
    }
}
