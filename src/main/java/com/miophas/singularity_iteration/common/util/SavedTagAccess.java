package com.miophas.singularity_iteration.common.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;

/** Type-aware checks for keys written by earlier versions of the mod. */
public final class SavedTagAccess {
    private SavedTagAccess() {
    }

    public static boolean contains(CompoundTag compound, String key, int type) {
        Tag value = compound.get(key);
        return value != null && (type == 99 ? value instanceof NumericTag : value.getId() == type);
    }
}
