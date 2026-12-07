package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyTransfer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import org.jspecify.annotations.Nullable;

public final class TransferCapabilities {
    private TransferCapabilities() {
    }

    public static <T extends BlockEntity> void registerItemBlockEntity(
        RegisterCapabilitiesEvent event,
        BlockEntityType<T> type,
        ICapabilityProvider<? super T, @Nullable Direction, IItemHandler> provider
    ) {
        event.registerBlockEntity(
            Capabilities.Item.BLOCK, type,
            (entity, direction) -> LegacyTransfer.item(provider.getCapability(entity, direction))
        );
    }

    public static <T extends BlockEntity> void registerFluidBlockEntity(
        RegisterCapabilitiesEvent event,
        BlockEntityType<T> type,
        ICapabilityProvider<? super T, @Nullable Direction, IFluidHandler> provider
    ) {
        event.registerBlockEntity(
            Capabilities.Fluid.BLOCK, type,
            (entity, direction) -> LegacyTransfer.fluid(provider.getCapability(entity, direction))
        );
    }

    public static <T extends BlockEntity> void registerEnergyBlockEntity(
        RegisterCapabilitiesEvent event,
        BlockEntityType<T> type,
        ICapabilityProvider<? super T, @Nullable Direction, IEnergyStorage> provider
    ) {
        event.registerBlockEntity(
            Capabilities.Energy.BLOCK, type,
            (entity, direction) -> LegacyTransfer.energy(provider.getCapability(entity, direction))
        );
    }

    public static void registerEnergyItem(
        RegisterCapabilitiesEvent event, ICapabilityProvider<ItemStack, @Nullable Void, IEnergyStorage> provider, ItemLike... items
    ) {
        event.registerItem(
            Capabilities.Energy.ITEM,
            (stack, access) -> LegacyTransfer.energyItem(access, value -> provider.getCapability(value, null)),
            items
        );
    }

    public static void registerFluidItem(
        RegisterCapabilitiesEvent event, ICapabilityProvider<ItemStack, @Nullable Void, IFluidHandlerItem> provider, ItemLike... items
    ) {
        event.registerItem(
            Capabilities.Fluid.ITEM,
            (stack, access) -> LegacyTransfer.fluidItem(access, value -> provider.getCapability(value, null)),
            items
        );
    }
}
