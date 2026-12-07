package com.miophas.singularity_iteration.common.item.armor;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

public final class MioIcifArmorMaterials {
    public static final ArmorMaterial BRONZE = withAsset(ArmorMaterials.IRON, "bronze");
    public static final ArmorMaterial HAZMAT = withAsset(ArmorMaterials.LEATHER, "hazmat");
    public static final ArmorMaterial NANO = withAsset(ArmorMaterials.DIAMOND, "nano");
    public static final ArmorMaterial QUANTUM = new ArmorMaterial(
        37, defense(3, 8, 6, 2), 25, SoundEvents.ARMOR_EQUIP_NETHERITE, 3.0F, 0.1F,
        ItemTags.REPAIRS_NETHERITE_ARMOR, asset("quantum")
    );
    public static final ArmorMaterial HEAVY_QUANTUM = new ArmorMaterial(
        37, defense(0, 9, 0, 0), 25, SoundEvents.ARMOR_EQUIP_NETHERITE, 3.0F, 0.1F,
        ItemTags.REPAIRS_NETHERITE_ARMOR, asset("heavy_quantum")
    );
    public static final ArmorMaterial ADVANCED_QUANTUM = withAsset(HEAVY_QUANTUM, "advanced_quantum");
    public static final ArmorMaterial UTILITY = new ArmorMaterial(
        5, defense(0, 0, 0, 0), 10, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F,
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "no_armor_repair")),
        asset("utility")
    );

    private MioIcifArmorMaterials() {
    }

    public static ArmorMaterial withAsset(ArmorMaterial material, String path) {
        return new ArmorMaterial(
            material.durability(), material.defense(), material.enchantmentValue(), material.equipSound(),
            material.toughness(), material.knockbackResistance(), material.repairIngredient(), asset(path)
        );
    }

    private static ResourceKey<EquipmentAsset> asset(String path) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path));
    }

    private static Map<ArmorType, Integer> defense(int head, int chest, int legs, int feet) {
        return Map.of(
            ArmorType.HELMET, head, ArmorType.CHESTPLATE, chest,
            ArmorType.LEGGINGS, legs, ArmorType.BOOTS, feet
        );
    }
}
