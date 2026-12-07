package com.miophas.singularity_iteration.common.util;

import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Reads and writes stacks in the existing flat mod-owned NBT payloads. */
public final class StackNbt {
    public static final com.mojang.serialization.Codec<ItemStack> SINGLE_STACK_CODEC = ItemStack.CODEC.validate(
        stack -> stack.getCount() == 1 ? com.mojang.serialization.DataResult.success(stack)
            : com.mojang.serialization.DataResult.error(() -> "Expected one item")
    );
    private StackNbt() {
    }

    public static Optional<ItemStack> parse(HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null) return Optional.empty();
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result();
    }

    public static ItemStack parseOptional(HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null) return ItemStack.EMPTY;
        return ItemStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
            .result().orElse(ItemStack.EMPTY);
    }

    public static Tag save(ItemStack stack, HolderLookup.Provider registries) {
        return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    public static Tag saveOptional(ItemStack stack, HolderLookup.Provider registries) {
        return ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }
}
