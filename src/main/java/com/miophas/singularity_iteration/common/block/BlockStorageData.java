package com.miophas.singularity_iteration.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import org.jspecify.annotations.Nullable;

/** Keeps existing machine save fields while adapting to registry-aware value I/O. */
public final class BlockStorageData {
    private BlockStorageData() {}

    public static CompoundTag saveWithId(BlockEntity entity, HolderLookup.Provider registries) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        entity.saveWithId(output);
        return output.buildResult();
    }

    public static void pack(ItemStack stack, CompoundTag tag) {
        Identifier id = Identifier.tryParse(tag.getStringOr("id", ""));
        if (id == null) return;
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(id);
        if (type != null) stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(type, tag));
    }

    public static CompoundTag copyTag(TypedEntityData<BlockEntityType<?>> data) {
        CompoundTag tag = data.copyTagWithoutId();
        var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(data.type());
        if (type != null) tag.putString("id", type.toString());
        return tag;
    }

    public static CompoundTag saveInventory(ValueIOSerializable inventory, HolderLookup.@Nullable Provider registries) {
        var output = output(registries);
        inventory.serialize(output);
        return output.buildResult();
    }

    public static void loadInventory(ValueIOSerializable inventory, HolderLookup.@Nullable Provider registries, CompoundTag tag) {
        inventory.deserialize(input(registries, tag));
    }

    public static CompoundTag saveAllItems(CompoundTag tag, NonNullList<ItemStack> items, HolderLookup.Provider registries) {
        var output = output(registries);
        ContainerHelper.saveAllItems(output, items);
        return tag.merge(output.buildResult());
    }

    public static void loadAllItems(CompoundTag tag, NonNullList<ItemStack> items, HolderLookup.Provider registries) {
        ContainerHelper.loadAllItems(input(registries, tag), items);
    }

    public static Tag blockPos(BlockPos pos) {
        return BlockPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).getOrThrow();
    }

    public static net.minecraft.world.level.storage.ValueInput input(HolderLookup.@Nullable Provider registries, CompoundTag tag) {
        return TagValueInput.create(ProblemReporter.DISCARDING, registries == null ? RegistryAccess.EMPTY : registries, tag);
    }

    private static TagValueOutput output(HolderLookup.@Nullable Provider registries) {
        return TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries == null ? RegistryAccess.EMPTY : registries);
    }
}
