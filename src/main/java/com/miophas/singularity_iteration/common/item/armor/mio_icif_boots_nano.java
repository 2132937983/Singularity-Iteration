package com.miophas.singularity_iteration.common.item.armor;

import net.minecraft.world.item.equipment.ArmorType;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

@SuppressWarnings({"null", "deprecation"})
public class mio_icif_boots_nano extends mio_icif_armor_elc {

    public static final int MAX_ENERGY = 1000000;

    public static final int FREE_FALL_DISTANCE = 4;
    public static final int FULL_ABSORB_FALL_DISTANCE = 12;
    public static final int FALL_ENERGY_PER_BLOCK = 5000;

    public mio_icif_boots_nano(ArmorMaterial material, Properties properties) {
        super(material, ArmorType.BOOTS, properties, MAX_ENERGY, 0, "nano", MAX_ENERGY, 0, 5);
    }

    /** 0.1.11.341 (nano audit N-15): with working gecko setae the boots walk on powder snow (the unit promised it). */
    @Override
    public boolean canWalkOnPowderedSnow(ItemStack stack, net.minecraft.world.entity.LivingEntity wearer) {
        return wearer instanceof net.minecraft.world.entity.player.Player p
            && com.miophas.singularity_iteration.common.suit.nano.NanoSuit.level(p, com.miophas.singularity_iteration.common.suit.SuitModuleType.GECKO_SETAE) > 0;
    }

    @Override
    public long getEnergyPerDamage() {
        return 5000;
    }

    @Override
    public float getDamageAbsorptionRatio(EquipmentSlot slot) {
        return slot == EquipmentSlot.FEET ? 0.15F : 0.0F;
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
    }


}
