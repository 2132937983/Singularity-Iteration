package com.miophas.singularity_iteration.core.api.heat;


import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Deprecated in 0.1.11.365. SI never registers or reads these capabilities. SI heat machines use the {@code IMioIcifCapabilities} heat capability.
 * <p><b>ZH:</b> 0.1.11.365 起废弃。奇点迭代从不注册也从不读取这些能力。奇点迭代的热能机器用 {@code IMioIcifCapabilities} 里的热能能力。
 * <p><b>JA:</b> 0.1.11.365 で非推奨。奇点迭代はこれらの能力を登録も参照もしない。奇点迭代の熱機械は {@code IMioIcifCapabilities} の熱能力を使う。
 *
 * Registers the HU (heat units) capabilities.
 * The API is similar to the FE capability system, but it is fully independent.
 * 
 * Properties of the heat system:
 * - Only specific heat sources produce heat.
 * - Only specific machines consume heat.
 * - Heat cannot travel long distances like electricity.
 * - Heat needs a transfer medium, such as heat conductors or steam.
 *
 * @deprecated SI never registers or reads this capability, so a block that only exposes it is invisible to SI heat machines. Use {@link com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities#HEAT_STORAGE_BLOCK} (ID {@code mio_icif:api_heat_storage}). It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.365", forRemoval = true)
@SuppressWarnings("null")
public final class HUCapabilities {
    
    /**
     * Heat storage capabilities.
     */
    public static final class HeatStorage {
        /**
         * Block heat storage capability (sided).
         * For heat exchangers, nuclear reactors, geothermal generators and similar blocks.
         */
        public static final BlockCapability<IHeatStorage, @Nullable Direction> BLOCK = 
            BlockCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "heat_storage"), 
                IHeatStorage.class
            );
        
        /**
         * Entity heat storage capability.
         * For entities that can carry heat.
         */
        public static final EntityCapability<IHeatStorage, @Nullable Direction> ENTITY = 
            EntityCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "heat_storage"), 
                IHeatStorage.class
            );
        
        /**
         * Item heat storage capability.
         * For heat batteries, fuel rods and other items that can store heat.
         */
        public static final ItemCapability<IHeatStorage, @Nullable Void> ITEM = 
            ItemCapability.createVoid(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "heat_storage"), 
                IHeatStorage.class
            );
        
        private HeatStorage() {}
    }
    
    /**
     * Heat source capabilities.
     * For blocks and items that can make heat (for example, nuclear fuel and combustion chambers).
     */
    public static final class HeatSource {
        /**
         * Block heat source capability.
         */
        public static final BlockCapability<IHeatSource, @Nullable Direction> BLOCK = 
            BlockCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "heat_source"), 
                IHeatSource.class
            );
        
        /**
         * Item heat source capability.
         * For fuel rods and similar items.
         */
        public static final ItemCapability<IHeatSource, @Nullable Void> ITEM = 
            ItemCapability.createVoid(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "heat_source"), 
                IHeatSource.class
            );
        
        private HeatSource() {}
    }
    
    /**
     * Heat conductor capabilities.
     * For blocks that can conduct heat (for example, heat pipes).
     */
    public static final class HeatConductor {
        /**
         * Block heat conductor capability.
         */
        public static final BlockCapability<IHeatConductor, @Nullable Direction> BLOCK = 
            BlockCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "heat_conductor"), 
                IHeatConductor.class
            );
        
        private HeatConductor() {}
    }
    
    private HUCapabilities() {}
}

