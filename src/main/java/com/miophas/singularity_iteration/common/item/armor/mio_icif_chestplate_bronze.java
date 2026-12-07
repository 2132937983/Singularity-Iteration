// SCEX 2026-09-12: repaired malformed UTF-8 bytes in comments only.
package com.miophas.singularity_iteration.common.item.armor;

import com.miophas.singularity_iteration.core.api.armor.IMetalArmor;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Bronze chestplate.
 * Standard armor that is slightly stronger than chainmail armor.
 */
@SuppressWarnings("null")
public class mio_icif_chestplate_bronze extends Item implements IMetalArmor {

    private static final Identifier BRONZE_ARMOR_TEXTURE = 
        Identifier.fromNamespaceAndPath("siteration", "textures/armor/bronze_1.png");

    public mio_icif_chestplate_bronze(ArmorMaterial material, Properties properties) {
        super(properties.humanoidArmor(material, ArmorType.CHESTPLATE));
    }



    @Override
    public boolean isMetalArmor(ItemStack stack, Entity entity) {
        return true;
    }
}

