package com.miophas.singularity_iteration.common.item.armor;

import com.miophas.singularity_iteration.common.registry.PortRegistryKeys;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.armor.hazmat.*;

import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Equipment item registration
 * Used to register all armor items
 */
@SuppressWarnings("null")
public class mio_icif_items_armors {

    // Item registry
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);

    // ==================== 青铜护甲 (Bronze Armor) ====================
    public static final DeferredItem<Item> ARMOR_BRONZE_HELMET = ITEMS.register("armor/item_armor_bronze_helmet", registryId -> new mio_icif_helmet_bronze(MioIcifArmorMaterials.BRONZE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.HELMET.getDurability(15))));
    public static final DeferredItem<Item> ARMOR_BRONZE_CHESTPLATE = ITEMS.register("armor/item_armor_bronze_chestplate", registryId -> new mio_icif_chestplate_bronze(MioIcifArmorMaterials.BRONZE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE.getDurability(15))));
    public static final DeferredItem<Item> ARMOR_BRONZE_LEGGINGS = ITEMS.register("armor/item_armor_bronze_leggings", registryId -> new mio_icif_leggings_bronze(MioIcifArmorMaterials.BRONZE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.LEGGINGS.getDurability(15))));
    public static final DeferredItem<Item> ARMOR_BRONZE_BOOTS = ITEMS.register("armor/item_armor_bronze_boots", registryId -> new mio_icif_boots_bronze(MioIcifArmorMaterials.BRONZE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.BOOTS.getDurability(15))));

    // ==================== 电力护甲注册位置 ====================

    //item_armor_jetpack_electric
    public static final DeferredItem<Item> ARMOR_JETPACK_ELECTRIC = ITEMS.register("armor/item_armor_jetpack_electric", registryId -> new mio_icif_chestplate_jetpack_elc(ArmorMaterials.IRON, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // Battery backpacks (IC2 原版电动护甲使用钻石材质)
    public static final DeferredItem<Item> ARMOR_BATPACK = ITEMS.register("armor/item_armor_batpack", registryId -> new mio_icif_chestplate_batpack(ArmorMaterials.DIAMOND, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_ADV_BATPACK = ITEMS.register("armor/item_armor_advbatpack", registryId -> new mio_icif_chestplate_advbatpack(ArmorMaterials.DIAMOND, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_ENERGYPACK = ITEMS.register("armor/item_armor_energypack", registryId -> new mio_icif_chestplate_energypack(ArmorMaterials.DIAMOND, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // IC2 原版 Lappack 稀有度为 UNCOMMON
    public static final DeferredItem<Item> ARMOR_LAPPACK = ITEMS.register("armor/item_armor_lappack", registryId -> new mio_icif_chestplate_lappack(ArmorMaterials.DIAMOND, new Item.Properties().setId(PortRegistryKeys.item(registryId)).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    // 纳米装甲 (NanoSuit)
    public static final DeferredItem<Item> ARMOR_NANO_HELMET = ITEMS.register("armor/item_armor_nano_helmet", registryId -> new mio_icif_helmet_nano(MioIcifArmorMaterials.NANO, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_NANO_CHESTPLATE = ITEMS.register("armor/item_armor_nano_chestplate", registryId -> new mio_icif_chestplate_nano(MioIcifArmorMaterials.NANO, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_NANO_LEGGINGS = ITEMS.register("armor/item_armor_nano_leggings", registryId -> new mio_icif_leggings_nano(MioIcifArmorMaterials.NANO, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_NANO_BOOTS = ITEMS.register("armor/item_armor_nano_boots", registryId -> new mio_icif_boots_nano(MioIcifArmorMaterials.NANO, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 量子装甲 (QuantumSuit)
    public static final DeferredItem<Item> ARMOR_QUANTUM_HELMET = ITEMS.register("armor/item_armor_quantum_helmet", registryId -> new mio_icif_helmet_quantum(MioIcifArmorMaterials.QUANTUM, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_QUANTUM_CHESTPLATE = ITEMS.register("armor/item_armor_quantum_chestplate", registryId -> new mio_icif_chestplate_quantum(MioIcifArmorMaterials.QUANTUM, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_QUANTUM_LEGGINGS = ITEMS.register("armor/item_armor_quantum_leggings", registryId -> new mio_icif_leggings_quantum(MioIcifArmorMaterials.QUANTUM, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ARMOR_QUANTUM_BOOTS = ITEMS.register("armor/item_armor_quantum_boots", registryId -> new mio_icif_boots_quantum(MioIcifArmorMaterials.QUANTUM, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // Nightvision Goggles
    public static final DeferredItem<Item> ARMOR_NIGHTVISION_GOGGLES = ITEMS.register("armor/item_armor_nightvision_goggles", registryId -> new mio_icif_nightvision_goggles(ArmorMaterials.IRON, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // ==================== METS 移植装备 ====================

    // Diving Mask
    public static final DeferredItem<Item> ARMOR_DIVING_MASK = ITEMS.register("armor/item_armor_diving_mask", registryId -> new mio_icif_diving_mask(ArmorMaterials.IRON, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // Advanced Electric Jetpack
    public static final DeferredItem<Item> ARMOR_ADVANCED_JETPACK = ITEMS.register("armor/item_armor_advanced_jetpack", registryId -> new mio_icif_chestplate_advanced_jetpack(ArmorMaterials.IRON, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 0.1.10.14: Soundproof Earmuffs (helmet slot or Curios head slot): mute machine noise for the wearer
    public static final DeferredItem<Item> SOUNDPROOF_EARMUFFS = ITEMS.register("armor/item_soundproof_earmuffs", registryId -> new mio_icif_soundproof_earmuffs(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 0.1.9.0: the heavy and advanced quantum chestplates and the solar helmets are retired. The ids
    // stay as hidden legacy shells that turn into the standard piece with a frame core (LegacyArmor).
    public static final DeferredItem<Item> ARMOR_HEAVY_QUANTUM_CHESTPLATE = ITEMS.register("armor/item_armor_heavy_quantum_chestplate",
        registryId -> new com.miophas.singularity_iteration.common.suit.core.LegacyArmor.Shell(MioIcifArmorMaterials.HEAVY_QUANTUM, ArmorType.CHESTPLATE, new Item.Properties().setId(PortRegistryKeys.item(registryId)),
            () -> com.miophas.singularity_iteration.common.suit.core.LegacyArmor.quantumChest(com.miophas.singularity_iteration.common.suit.core.FrameCore.GRAVITON)));
    public static final DeferredItem<Item> ARMOR_ADVANCED_QUANTUM_CHESTPLATE = ITEMS.register("armor/item_armor_advanced_quantum_chestplate",
        registryId -> new com.miophas.singularity_iteration.common.suit.core.LegacyArmor.Shell(MioIcifArmorMaterials.ADVANCED_QUANTUM, ArmorType.CHESTPLATE, new Item.Properties().setId(PortRegistryKeys.item(registryId)),
            () -> com.miophas.singularity_iteration.common.suit.core.LegacyArmor.quantumChest(com.miophas.singularity_iteration.common.suit.core.FrameCore.PROPULSION)));
    public static final DeferredItem<Item> ARMOR_ADVANCED_SOLAR_HELMET = ITEMS.register("armor/item_armor_advanced_solar_helmet",
        registryId -> new com.miophas.singularity_iteration.common.suit.core.LegacyArmor.Shell(MioIcifArmorMaterials.withAsset(ArmorMaterials.DIAMOND, "advanced_solar_helmet"), ArmorType.HELMET, new Item.Properties().setId(PortRegistryKeys.item(registryId)),
            () -> com.miophas.singularity_iteration.common.suit.core.LegacyArmor.nanoHelmet(com.miophas.singularity_iteration.common.suit.core.FrameCore.SOLAR_ARRAY_1)));
    public static final DeferredItem<Item> ARMOR_HYBRID_SOLAR_HELMET = ITEMS.register("armor/item_armor_hybrid_solar_helmet",
        registryId -> new com.miophas.singularity_iteration.common.suit.core.LegacyArmor.Shell(MioIcifArmorMaterials.withAsset(ArmorMaterials.DIAMOND, "hybrid_solar_helmet"), ArmorType.HELMET, new Item.Properties().setId(PortRegistryKeys.item(registryId)),
            () -> com.miophas.singularity_iteration.common.suit.core.LegacyArmor.quantumHelmet(com.miophas.singularity_iteration.common.suit.core.FrameCore.SOLAR_ARRAY_2)));
    public static final DeferredItem<Item> ARMOR_ULTIMATE_SOLAR_HELMET = ITEMS.register("armor/item_armor_ultimate_solar_helmet",
        registryId -> new com.miophas.singularity_iteration.common.suit.core.LegacyArmor.Shell(MioIcifArmorMaterials.withAsset(ArmorMaterials.NETHERITE, "ultimate_solar_helmet"), ArmorType.HELMET, new Item.Properties().setId(PortRegistryKeys.item(registryId)),
            () -> com.miophas.singularity_iteration.common.suit.core.LegacyArmor.quantumHelmet(com.miophas.singularity_iteration.common.suit.core.FrameCore.SOLAR_ARRAY_3)));

    // ==================== Hazmat Suit ====================

    public static final DeferredItem<Item> HAZMAT_HELMET = ITEMS.register("armor/item_armor_hazmat_helmet", registryId -> new mio_icif_hazmat_helmet(MioIcifArmorMaterials.HAZMAT, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.HELMET.getDurability(5))));
    public static final DeferredItem<Item> HAZMAT_CHESTPLATE = ITEMS.register("armor/item_armor_hazmat_chestplate", registryId -> new mio_icif_hazmat_chestplate(MioIcifArmorMaterials.HAZMAT, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE.getDurability(5))));
    public static final DeferredItem<Item> HAZMAT_LEGGINGS = ITEMS.register("armor/item_armor_hazmat_leggings", registryId -> new mio_icif_hazmat_leggings(MioIcifArmorMaterials.HAZMAT, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.LEGGINGS.getDurability(5))));
    public static final DeferredItem<Item> HAZMAT_BOOTS = ITEMS.register("armor/item_armor_hazmat_boots", registryId -> new mio_icif_hazmat_boots(MioIcifArmorMaterials.HAZMAT, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).durability(net.minecraft.world.item.equipment.ArmorType.BOOTS.getDurability(5))));

    // ==================== 注册方法 ====================
    /**
     * 注册所有护甲物品到事件总线
     * @param eventBus 事件总线
     */
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}