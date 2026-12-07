package com.miophas.singularity_iteration.common.item.armor.hazmat;

import com.miophas.singularity_iteration.core.api.armor.IHazmatLike;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 防化服头盔
 * 提供辐射防护功能
 */
@SuppressWarnings("null")
public class mio_icif_hazmat_helmet extends Item implements IHazmatLike {

    // Radiation protection level (0-4, 4 is full protection).
    private static final int RADIATION_PROTECTION_LEVEL = 4;

    // Hazmat armor texture path. The helmet and the chestplate use layer 1.
private static final Identifier HAZMAT_ARMOR_TEXTURE = 
        Identifier.fromNamespaceAndPath("siteration", "textures/armor/hazmat_1.png");

    public mio_icif_hazmat_helmet(ArmorMaterial material, Properties properties) {
        super(properties.humanoidArmor(material, ArmorType.HELMET));
    }



    /**
     * 物品在物品栏中的更新
     */
    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);
        
        // 只在服务端处理
    if (level.isClientSide() || !(entity instanceof LivingEntity livingEntity)) {
            return;
        }

        // 如果穿着整套防化服，提供完全辐射免疫
        if (isWearingFullHazmat(livingEntity)) {
            // A full hazmat suit gives full radiation immunity.
        return;
        }
    }

    /**
     * 检查是否穿着整套防化学
 */
    private boolean isWearingFullHazmat(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }

        ItemStack helmet = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        ItemStack chestplate = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        ItemStack leggings = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS);
        ItemStack boots = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET);

        return helmet.getItem() instanceof mio_icif_hazmat_helmet &&
               chestplate.getItem() instanceof mio_icif_hazmat_chestplate &&
               leggings.getItem() instanceof mio_icif_hazmat_leggings &&
               boots.getItem() instanceof mio_icif_hazmat_boots;
    }

    /**
     * 获取辐射防护等级
     */
    public static int getRadiationProtectionLevel() {
        return RADIATION_PROTECTION_LEVEL;
    }

    @Override
    public boolean providesHazmatProtection(LivingEntity entity, EquipmentSlot slot, ItemStack stack) {
        return true;
    }
}


