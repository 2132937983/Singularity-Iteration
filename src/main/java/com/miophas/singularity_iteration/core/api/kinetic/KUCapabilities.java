package com.miophas.singularity_iteration.core.api.kinetic;


import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Deprecated in 0.1.11.365. SI never registers or reads these capabilities. SI kinetic machines use the {@code IMioIcifCapabilities} kinetic capability.
 * <p><b>ZH:</b> 0.1.11.365 起废弃。奇点迭代从不注册也从不读取这些能力。奇点迭代的动能机器用 {@code IMioIcifCapabilities} 里的动能能力。
 * <p><b>JA:</b> 0.1.11.365 で非推奨。奇点迭代はこれらの能力を登録も参照もしない。奇点迭代の運動エネルギー機械は {@code IMioIcifCapabilities} の運動エネルギー能力を使う。
 *
 * KU (Kinetic Units) kinetic energy capability registration.
 * It gives an API like the FE capability system and the HU heat system, but it is fully independent.
 * 
 * Properties of the kinetic energy system:
 * - Only specific power sources produce it (for example steam turbines, water turbines and wind generators).
 * - Only specific machines consume it (for example macerators, compressors and centrifuges).
 * - It cannot travel long distances like electricity. It needs mechanical transmission.
 * - It needs rotating parts to transmit it.
 *
 * @deprecated SI never registers or reads this capability, so a block that only exposes it is invisible to SI kinetic machines. Use {@link com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities#KINETIC_STORAGE_BLOCK} (ID {@code mio_icif:api_kinetic_storage}). It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.365", forRemoval = true)
@SuppressWarnings("null")
public final class KUCapabilities {
    
    /**
     * Kinetic energy storage capabilities.
     */
    public static final class KineticStorage {
        /**
         * Block kinetic energy storage capability. It supports directions.
         * For shafts, gearboxes, kinetic machines and similar blocks.
         */
        public static final BlockCapability<IKineticStorage, @Nullable Direction> BLOCK = 
            BlockCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "kinetic_storage"), 
                IKineticStorage.class
            );
        
        /**
         * Entity kinetic energy storage capability.
         * For entities that can carry kinetic energy.
         */
        public static final EntityCapability<IKineticStorage, @Nullable Direction> ENTITY = 
            EntityCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "kinetic_storage"), 
                IKineticStorage.class
            );
        
        /**
         * Item kinetic energy storage capability.
         * For items that can store kinetic energy, for example kinetic batteries and flywheels.
         */
        public static final ItemCapability<IKineticStorage, @Nullable Void> ITEM = 
            ItemCapability.createVoid(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "kinetic_storage"), 
                IKineticStorage.class
            );
        
        private KineticStorage() {}
    }
    
    /**
     * Kinetic power source capabilities.
     * For blocks and items that can produce kinetic energy (for example steam turbines and water turbines).
     */
    public static final class KineticSource {
        /**
         * Block kinetic power source capability.
         */
        public static final BlockCapability<IKineticSource, @Nullable Direction> BLOCK = 
            BlockCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "kinetic_source"), 
                IKineticSource.class
            );
        
        /**
         * Item kinetic power source capability.
         */
        public static final ItemCapability<IKineticSource, @Nullable Void> ITEM = 
            ItemCapability.createVoid(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "kinetic_source"), 
                IKineticSource.class
            );
        
        private KineticSource() {}
    }
    
    /**
     * Kinetic conductor capabilities.
     * For blocks that can conduct kinetic energy (for example shafts and gearboxes).
     */
    public static final class KineticConductor {
        /**
         * Block kinetic conductor capability.
         */
        public static final BlockCapability<IKineticConductor, @Nullable Direction> BLOCK = 
            BlockCapability.createSided(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "kinetic_conductor"), 
                IKineticConductor.class
            );
        
        private KineticConductor() {}
    }
    
    private KUCapabilities() {}
}

