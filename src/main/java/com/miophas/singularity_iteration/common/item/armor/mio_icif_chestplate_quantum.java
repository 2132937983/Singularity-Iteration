// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.armor;

import net.minecraft.world.item.equipment.ArmorType;

import com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo;
import com.miophas.singularity_iteration.core.api.item.IJetpackItem;
import com.miophas.singularity_iteration.core.prefab.flight.JetpackFlightController;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Retains the SI-declared quantum flight feature using the independently tested controller. */
@SuppressWarnings("deprecation")
public class mio_icif_chestplate_quantum extends mio_icif_armor_elc implements IJetpackItem {
    public static final int MAX_ENERGY = 10_000_000;
    public static final long FLIGHT_COST = 8;
    public static final long HOVER_COST = 7;
    private static final String MODE_KEY = "JetpackMode";

    public mio_icif_chestplate_quantum(ArmorMaterial material, Properties properties) {
        super(material, ArmorType.CHESTPLATE, properties, MAX_ENERGY, 0, "quantum", 12_000, 0, 6);
    }

    @Override public long getEnergyPerDamage() { return 20_000; }
    @Override public float getDamageAbsorptionRatio(EquipmentSlot slot) {
        return slot == EquipmentSlot.CHEST ? 0.40F : 0.0F;
    }
    @Override public List<ArmorFeatureInfo> getFeatures(ItemStack stack) {
        return List.of(new ArmorFeatureInfo(EquipmentSlot.CHEST, "flight", "tooltip.siteration.armor.feature_flight"),
                new ArmorFeatureInfo(EquipmentSlot.CHEST, "fire_resistance", "tooltip.siteration.armor.feature_fire_resistance"),
                new ArmorFeatureInfo(EquipmentSlot.CHEST, IJetpackItem.FEATURE_MODE_KEY,
                        "tooltip.siteration.armor.feature_jetpack_mode", modeName(stack)),
                new ArmorFeatureInfo(EquipmentSlot.CHEST, com.miophas.singularity_iteration.common.suit.ManeuverMode.FEATURE,
                        "tooltip.siteration.armor.feature_special_maneuver"));
    }

    /** 当前模式名称（供装备特性 Tooltip / GUI 显示）。 */
    private Component modeName(ItemStack stack) {
        return switch (getMode(stack)) {
            case HOVER -> Component.translatable("hud.siteration.jetpack.mode_hover");
            case OFF -> Component.translatable("tooltip.siteration.armor.feature_off");
            default -> Component.translatable("hud.siteration.jetpack.mode_jetpack");
        };
    }
    @Override public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);
        if (!(entity instanceof Player player)
                || player.getItemBySlot(EquipmentSlot.CHEST) != stack) return;
        if (!level.isClientSide() && !isEmpty(stack) && ArmorFeatureToggle.isEnabled(stack, "fire_resistance")) {
            mio_icif_armor_elc.renewEffect(player, MobEffects.FIRE_RESISTANCE, 40, 0, 20, false, false, false);
        }
        if (ArmorFeatureToggle.isEnabled(stack, "flight") && getMode(stack) != JetpackMode.OFF) {
            JetpackFlightController.tick(player, stack, this, HOVER_COST, 0.8D, 0.6D, -0.6D, true);
        }
    }
    @Override public float getThrust() { return 1.0F; }
    @Override public long getEnergyPerTickFlying() { return FLIGHT_COST; }
    /** EN: No ceiling: IC2's quantum divisor (0.9) put it above the world top (0.1.10.14). ZH: 无高度上限：IC2 量子胸甲的除数 0.9 使上限高于世界顶部（0.1.10.14）。JA: 上限なし：IC2 の除数 0.9 で上限は世界の上端より上（0.1.10.14）。 */
    @Override public boolean hasHeightLimit() { return false; }
    /** EN: Deep ion hum (0.1.8.1). ZH: 低沉离子嗡鸣（0.1.8.1）。JA: 低いイオン音（0.1.8.1）。 */
    /** 0.1.11.129 (armour and flight overhaul E6): the electromagnetic drive's field hum (was the ion hum). */
    @Override public String getThrusterSound() { return THRUSTER_ELECTROMAGNETIC; }
    @SuppressWarnings("deprecation")
    @Override public JetpackMode getMode(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        int mode = data == null ? 0 : data.copyTag().getIntOr(MODE_KEY, 0);
        return mode == 1 ? JetpackMode.HOVER : mode == 2 ? JetpackMode.OFF : JetpackMode.FLIGHT;
    }
    @Override public void setMode(ItemStack stack, JetpackMode mode) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putInt(MODE_KEY, mode == JetpackMode.HOVER ? 1 : mode == JetpackMode.OFF ? 2 : 0);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
}