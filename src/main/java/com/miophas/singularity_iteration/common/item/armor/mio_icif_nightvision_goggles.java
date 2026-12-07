package com.miophas.singularity_iteration.common.item.armor;

import net.minecraft.world.item.equipment.ArmorType;

import com.miophas.singularity_iteration.core.api.item.INightVisionItem;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Nightvision Goggles.
 * Based on the original IC2 nightvision goggles.
 * - Maximum energy: 400,000 EU (Tier 1). 0.1.8.0: the same capacity as the advanced RE-battery
 *   in the recipe. The old value (200,000 EU) lost half of the battery energy at crafting time.
 * - Charge rate: 200 EU/t.
 * - With power, the goggles give night vision automatically (like the nano helmet).
 * - Night vision uses 1 EU each tick.
 * - When the energy is empty, the goggles remove the night vision effect.
 */
@SuppressWarnings("null")
public class mio_icif_nightvision_goggles extends mio_icif_armor_elc implements INightVisionItem {

    // IC2原版参数
    public static final int MAX_ENERGY = 400000;
    public static final int CHARGE_RATE = 200;
    public static final int ENERGY_PER_TICK = 1;
    public static final int ARMOR_TIER = 1;

    // Night vision effect duration in ticks (20 seconds). The long duration prevents screen flicker.
    public static final int EFFECT_DURATION = 400;

    public mio_icif_nightvision_goggles(ArmorMaterial material, Properties properties) {
        super(material, ArmorType.HELMET, properties, MAX_ENERGY, 0, "nightvision", CHARGE_RATE, ENERGY_PER_TICK, ARMOR_TIER);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);

        if (level.isClientSide() || !(entity instanceof Player player)) {
            return;
        }

        // Apply the effect only when the player wears the goggles in the helmet slot.
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet != stack || isEmpty(stack)) {
            // IC2原版行为：取下头盔时，不移除夜视效果，让效果自然过期
            return;
        }

        // 有电时消耗能量并提供夜视效果
        if (consumeEnergy(stack)) {
            mio_icif_armor_elc.renewEffect(player, MobEffects.NIGHT_VISION, EFFECT_DURATION, 0, 240, false, false, false);
        }
        // IC2原版行为：能量不足时，不移除夜视效果，让效果自然过期
    }
}