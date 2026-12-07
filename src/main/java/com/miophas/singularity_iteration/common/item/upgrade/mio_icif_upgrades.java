package com.miophas.singularity_iteration.common.item.upgrade;

import com.miophas.singularity_iteration.common.registry.PortRegistryKeys;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry for IC2 upgrade modules.
 */
@SuppressWarnings("null")
public class mio_icif_upgrades {

    public static final DeferredRegister.Items UPGRADES = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);

    // 超频升级
    public static final DeferredItem<mio_icif_upgrade> OVERCLOCKER_UPGRADE = UPGRADES.register("upgrade/overclocker_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.OVERCLOCKER));

    // 能量储存升级
    public static final DeferredItem<mio_icif_upgrade> ENERGY_STORAGE_UPGRADE = UPGRADES.register("upgrade/energy_storage_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.ENERGY_STORAGE));

    // 变压器升级
public static final DeferredItem<mio_icif_upgrade> TRANSFORMER_UPGRADE = UPGRADES.register("upgrade/transformer_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.TRANSFORMER));

    // 弹出升级
    public static final DeferredItem<mio_icif_upgrade> EJECTOR_UPGRADE = UPGRADES.register("upgrade/ejector_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.EJECTOR));

    // 抽取升级
    public static final DeferredItem<mio_icif_upgrade> PULLING_UPGRADE = UPGRADES.register("upgrade/pulling_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.PULLING));

    // Fluid ejector upgrade (mcmod item/5409)
public static final DeferredItem<mio_icif_upgrade> FLUID_EJECTOR_UPGRADE = UPGRADES.register("upgrade/fluid_ejector_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.FLUID_EJECTOR));

    // 红石信号反转升级
    public static final DeferredItem<mio_icif_upgrade> REDSTONE_INVERTER_UPGRADE = UPGRADES.register("upgrade/redstone_inv_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.REDSTONE_INVERTER));

    // Fluid pulling upgrade (mcmod item/37497, new addition)
    public static final DeferredItem<mio_icif_upgrade> FLUID_PULLING_UPGRADE = UPGRADES.register("upgrade/fluid_pulling_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.FLUID_PULLING));

    // 0.1.9.1: Thermal Retention Unit (induction furnace)
    public static final DeferredItem<mio_icif_upgrade> THERMAL_RETENTION_UPGRADE = UPGRADES.register("upgrade/thermal_retention_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.THERMAL_RETENTION));

    // 0.1.11.158: TESU wireless upgrade (filled every tick inside a TESU wireless field)
    public static final DeferredItem<mio_icif_upgrade> WIRELESS_UPGRADE = UPGRADES.register("upgrade/wireless_upgrade",
        registryId -> new mio_icif_upgrade(new net.minecraft.world.item.Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_upgrade.UpgradeType.WIRELESS));

    public static void register(IEventBus eventBus) {
        UPGRADES.register(eventBus);
    }
}


