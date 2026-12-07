package com.miophas.singularity_iteration.core.platform.neoforge;

import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Reads and writes the flat values used by existing SI save fields. */
public final class LegacyNbt {
    private LegacyNbt() {}

    public static boolean hasAnyNumeric(CompoundTag tag, String key) {
        return tag.get(key) instanceof NumericTag;
    }

    public static boolean hasByte(CompoundTag tag, String key) {
        return tag.get(key) instanceof ByteTag;
    }

    public static boolean hasInt(CompoundTag tag, String key) {
        return tag.get(key) instanceof IntTag;
    }

    public static boolean hasLong(CompoundTag tag, String key) {
        return tag.get(key) instanceof LongTag;
    }

    public static boolean hasDouble(CompoundTag tag, String key) {
        return tag.get(key) instanceof DoubleTag;
    }

    public static boolean hasString(CompoundTag tag, String key) {
        return tag.get(key) instanceof StringTag;
    }

    public static boolean hasList(CompoundTag tag, String key) {
        return tag.get(key) instanceof ListTag;
    }

    public static boolean hasCompound(CompoundTag tag, String key) {
        return tag.get(key) instanceof CompoundTag;
    }

    public static ListTag compounds(CompoundTag tag, String key) {
        ListTag list = tag.getListOrEmpty(key);
        for (Tag value : list) {
            if (!(value instanceof CompoundTag)) return new ListTag();
        }
        return list;
    }

    public static Optional<ItemStack> parseItemStack(HolderLookup.Provider registries, Tag tag) {
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result();
    }

    public static ItemStack parseOptionalItemStack(HolderLookup.Provider registries, Tag tag) {
        return parseItemStack(registries, tag).orElse(ItemStack.EMPTY);
    }

    public static Tag saveItemStack(HolderLookup.Provider registries, ItemStack stack) {
        return ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    @SuppressWarnings("removal")
    public static void writeTank(FluidTank tank, HolderLookup.Provider registries, CompoundTag tag) {
        if (!tank.isEmpty()) tag.put("Fluid", saveFluidStack(registries, tank.getFluid()));
    }

    @SuppressWarnings("removal")
    public static void readTank(FluidTank tank, HolderLookup.Provider registries, CompoundTag tag) {
        tank.setFluid(parseOptionalFluidStack(registries, tag.getCompoundOrEmpty("Fluid")));
    }

    public static FluidStack parseOptionalFluidStack(HolderLookup.Provider registries, Tag tag) {
        return FluidStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result().orElse(FluidStack.EMPTY);
    }

    public static Tag saveFluidStack(HolderLookup.Provider registries, FluidStack stack) {
        return FluidStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }
}
