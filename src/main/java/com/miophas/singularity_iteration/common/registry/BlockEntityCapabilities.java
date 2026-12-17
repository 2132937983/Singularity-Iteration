// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractKineticBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractTankBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import java.util.Collections;

/**
 * 0.1.11.360 (structure review, group 3): the block capabilities of every block entity of the mod, registered once per type
 * from what the block entity is, not by hand per machine. A new machine gets its energy, item, fluid, heat and kinetic
 * capabilities by extending a core base class or by implementing one of the owner interfaces below; it no longer needs a
 * line in {@link mio_icif_capacities} (which keeps only the providers that are not the standard getter).
 *
 * <p>A special provider ({@link #special}) replaces the standard one for its capability and type: the standard provider is
 * not registered there, so a special provider that answers null on a face (the front of the grid-tie interface) closes it.
 * {@link #none} marks a capability a type has not got although its base class would give it (the steam reactor's EU). A
 * special or missing EU capability also takes the long EU capability with it, unless that one is special too.
 *
 * <p>{@code CapabilitySnapshotGameTests} checks every block's capabilities, side by side, against a recorded list.
 */
public final class BlockEntityCapabilities {
    private BlockEntityCapabilities() {}

    /** A block entity outside the energy base classes that gives an EU storage. */
    public interface EnergyOwner { @Nullable IEUEnergyStorage getEnergyStorageCapability(@Nullable Direction side); }

    /** A block entity outside the machine and generator base classes that gives an item handler. */
    public interface ItemOwner { @Nullable IItemHandler getItemHandlerCapability(@Nullable Direction side); }

    /** A block entity outside the machine and heat base classes that gives a fluid handler. */
    public interface FluidOwner { @Nullable IFluidHandler getFluidHandlerCapability(@Nullable Direction side); }

    /** A block entity that gives a heat storage by side. */
    public interface HeatOwner { IMioIcifCapabilities.@Nullable IHeatStorage getHeatStorageCapability(@Nullable Direction side); }

    /** A block entity that gives a kinetic storage by side. */
    public interface KineticOwner { IMioIcifCapabilities.@Nullable IKineticStorage getKineticStorageCapability(@Nullable Direction side); }

    public static @Nullable IEUEnergyStorage energy(BlockEntity be, @Nullable Direction side) {
        if (be instanceof AbstractEnergyBlockEntity e) return e.euPort(side);
        if (be instanceof EnergyOwner o) return o.getEnergyStorageCapability(side);
        return null;
    }

    public static @Nullable IItemHandler items(BlockEntity be, @Nullable Direction side) {
        if (be instanceof ItemOwner o) return o.getItemHandlerCapability(side);
        if (be instanceof AbstractProcessingMachineBlockEntity m) return m.getItemHandlerCapability(side);
        if (be instanceof AbstractGeneratorBlockEntity g) return g.getItemHandlerCapability(side);
        if (be instanceof AbstractHeatGeneratorBlockEntity g) return g.getItemHandlerCapability(side);
        return null;
    }

    public static @Nullable IFluidHandler fluids(BlockEntity be, @Nullable Direction side) {
        if (be instanceof FluidOwner o) return o.getFluidHandlerCapability(side);
        if (be instanceof AbstractProcessingMachineBlockEntity m) return m.fluidHandler(side);
        if (be instanceof AbstractHeatBlockEntity h) return h.fluidHandler(side);
        if (be instanceof AbstractTankBlockEntity<?> t) return t.getFluidHandlerCapability(side);
        return null;
    }

    public static IMioIcifCapabilities.@Nullable IHeatStorage heat(BlockEntity be, @Nullable Direction side) {
        if (be instanceof HeatOwner o) return o.getHeatStorageCapability(side);
        if (be instanceof AbstractHeatBlockEntity h) return h.getHeatStorageCapability(side);
        return null;
    }

    public static IMioIcifCapabilities.@Nullable IKineticStorage kinetic(BlockEntity be, @Nullable Direction side) {
        if (be instanceof KineticOwner o) return o.getKineticStorageCapability(side);
        if (be instanceof AbstractKineticBlockEntity k) return k.getKineticStorageCapability(side);
        return null;
    }

    /** Capability → the types whose provider for it is special or missing (filled by {@link #special} and {@link #none}). */
    private static final Map<BlockCapability<?, ?>, Set<BlockEntityType<?>>> HANDLED = new IdentityHashMap<>();

    private static void handled(BlockCapability<?, ?> cap, BlockEntityType<?> type) {
        HANDLED.computeIfAbsent(cap, c -> Collections.newSetFromMap(new IdentityHashMap<>())).add(type);
    }

    private static boolean isHandled(BlockCapability<?, ?> cap, BlockEntityType<?> type) {
        var types = HANDLED.get(cap);
        return types != null && types.contains(type);
    }

    /** Registers a provider that is not the standard getter; the standard provider is then left out for this pair. */
    public static <T, C, BE extends BlockEntity> void special(RegisterCapabilitiesEvent event, BlockCapability<T, C> cap,
            BlockEntityType<BE> type, ICapabilityProvider<? super BE, C, T> provider) {
        handled(cap, type);
        event.registerBlockEntity(cap, type, provider);
    }

    /** The type has not got this capability, whatever its base class gives. */
    public static void none(BlockCapability<?, ?> cap, BlockEntityType<?> type) {
        handled(cap, type);
    }

    private static <T> void standard(RegisterCapabilitiesEvent event, BlockCapability<T, @Nullable Direction> cap,
            BlockEntityType<?> type, ICapabilityProvider<BlockEntity, @Nullable Direction, T> provider) {
        if (isHandled(cap, type)) return;
        @SuppressWarnings("unchecked") var t = (BlockEntityType<BlockEntity>) type;
        event.registerBlockEntity(cap, t, provider);
    }

    /** The standard providers for every block entity type of the mod; call after all {@link #special} and {@link #none}. */
    static void register(RegisterCapabilitiesEvent event) {
        for (var type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
            var key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
            if (key == null || !key.getNamespace().equals("mio_icif")) continue;
            standard(event, EUApi.SIDED, type, BlockEntityCapabilities::energy);
            // 0.1.11.360: every block with the standard EU capability also gives the long EU one (25 gave EU only)
            if (!isHandled(EUApi.SIDED, type))
                standard(event, ILongEnergyStorage.BLOCK, type, (be, side) -> energy(be, side) instanceof ILongEnergyStorage l ? l : null);
            standard(event, Capabilities.EnergyStorage.BLOCK, type,
                (be, side) -> be instanceof AbstractEnergyBlockEntity e ? e.scexFeCapability(side) : null);
            standard(event, Capabilities.ItemHandler.BLOCK, type, BlockEntityCapabilities::items);
            standard(event, Capabilities.FluidHandler.BLOCK, type, BlockEntityCapabilities::fluids);
            standard(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, type, BlockEntityCapabilities::heat);
            standard(event, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, type, BlockEntityCapabilities::kinetic);
        }
        HANDLED.clear();
    }
}
