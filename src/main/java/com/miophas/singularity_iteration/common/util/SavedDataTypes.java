package com.miophas.singularity_iteration.common.util;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Uses the existing NBT payload with the codec-based saved data storage. */
public final class SavedDataTypes {
    private SavedDataTypes() {
    }

    public static <T extends SavedData> SavedDataType<T> type(
        String path, Supplier<T> create, BiFunction<CompoundTag, HolderLookup.Provider, T> read, Writer<T> write
    ) {
        return new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path),
            ignored -> create.get(),
            level -> {
                HolderLookup.Provider registries = Objects.requireNonNull(level, "Saved data requires a level").registryAccess();
                return CompoundTag.CODEC.xmap(
                    tag -> read.apply(tag, registries),
                    value -> write.save(value, new CompoundTag(), registries)
                );
            }
        );
    }

    @FunctionalInterface
    public interface Writer<T> {
        CompoundTag save(T value, CompoundTag tag, HolderLookup.Provider registries);
    }
}
