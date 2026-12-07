package com.miophas.singularity_iteration.common.item.armor;

import net.minecraft.world.item.equipment.ArmorType;

import com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo;
import com.miophas.singularity_iteration.core.api.item.IDivingMaskItem;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 潜水面具 (Diving Mask)
 * 基于METS DivingMask重构
 * - 最大电量: 100,000 EU (Tier 2)
 * - 充电速率: 128 EU/t
 * - 水下时消耗能量恢复氧气
 */
@SuppressWarnings("null")
public class mio_icif_diving_mask extends mio_icif_armor_elc implements IDivingMaskItem {

    public static final int MAX_ENERGY = 100000;
    public static final int CHARGE_RATE = 128;
    public static final int ENERGY_PER_TICK = 15;
    public static final int ARMOR_TIER = 2;

    public mio_icif_diving_mask(ArmorMaterial material, Properties properties) {
        super(material, ArmorType.HELMET, properties, MAX_ENERGY, 0, "diving_mask", CHARGE_RATE, ENERGY_PER_TICK, ARMOR_TIER);
    }

    @Override
    public List<ArmorFeatureInfo> getFeatures(ItemStack stack) {
        return List.of(
            new ArmorFeatureInfo(EquipmentSlot.HEAD, "oxygen_restore", "tooltip.siteration.armor.feature_oxygen_restore")
        );
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);

        if (level.isClientSide() || !(entity instanceof Player player)) {
            return;
        }

        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet != stack || isEmpty(stack)) {
            return;
        }

        // 在水中且氧气不足时消耗能量恢复氧气
        if (player.isUnderWater() && ArmorFeatureToggle.isEnabled(stack, "oxygen_restore")) {
            int airSupply = player.getAirSupply();
            int maxAir = player.getMaxAirSupply();

            if (airSupply < maxAir && consumeEnergy(stack, ENERGY_PER_TICK)) {
                player.setAirSupply(Math.min(maxAir, airSupply + 1));
            }
        }
    }
}