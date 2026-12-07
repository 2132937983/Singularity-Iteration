package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.item.IEquipmentHudProvider;
import com.miophas.singularity_iteration.core.api.tool.ToggleableElectricTool;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/**
 * Nano saber: an IC2-style advanced electric weapon.
 * It extends the electric tool base class.
 *
 * Properties:
 * - Right-click turns the saber on or off.
 * - Attack damage is 20 when on and 4 when off (attribute modifiers: mobs and maids use them too).
 * - Cobwebs: it cuts them and gets the string (IC2: speed 50 on cobwebs and 4 on other blocks when on, 1 when off).
 * - Each attack uses 100 EU.
 * - When on, it does extra electric damage to nano and quantum armor.
 * - Maximum storage: 160000 EU. Transfer limit: 500 EU/t. Tier: 3 (HV).
 */
@SuppressWarnings("null")
public class mio_icif_nanosaber extends mio_icif_tool_elc implements com.miophas.singularity_iteration.core.api.tool.IToolModeProvider, IEquipmentHudProvider,
        com.miophas.singularity_iteration.core.api.item.IFeatureToolItem {

    // ---- equipment console traits
    /** The blade switches off when it leaves the hand (it no longer stays lit in the inventory). */
    public static final String FEATURE_AUTO_SHUTOFF = "auto_shutoff";
    /** No energy blade against pets, villagers and golems: base damage only and no energy spent. */
    public static final String FEATURE_PROTECT_ALLIES = "protect_allies";

    @Override
    public java.util.List<com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo> getFeatures(ItemStack stack) {
        return java.util.List.of(
            new com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo(net.minecraft.world.entity.EquipmentSlot.MAINHAND, FEATURE_AUTO_SHUTOFF, "tooltip.siteration.tool.feature_auto_shutoff"),
            new com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo(net.minecraft.world.entity.EquipmentSlot.MAINHAND, FEATURE_PROTECT_ALLIES, "tooltip.siteration.tool.feature_protect_allies"));
    }

    private static boolean feature(ItemStack stack, String key) {
        return com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures.isEnabled(stack, key);
    }

    /** Tamed animals, villagers and golems: what "protect allies" spares. */
    public static boolean isAlly(Entity target) {
        return target instanceof net.minecraft.world.entity.TamableAnimal tame && tame.isTame()
            || target instanceof net.minecraft.world.entity.npc.villager.AbstractVillager
            || target instanceof net.minecraft.world.entity.animal.golem.AbstractGolem;
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        boolean isSelected = equipmentSlot == net.minecraft.world.entity.EquipmentSlot.MAINHAND;
        super.inventoryTick(stack, level, entity, equipmentSlot);
        // a mob (a maid of a maid mod) holding it keeps it lit: isSelected is only true for a player's hotbar
        if (!level.isClientSide() && !isSelected && isActive(stack) && feature(stack, FEATURE_AUTO_SHUTOFF)
                && !(entity instanceof LivingEntity living && (living.getOffhandItem() == stack
                    || !(entity instanceof Player) && living.getMainHandItem() == stack))) {
            setActive(stack, false);
        }
    }

    // Nano saber maximum energy (IC2 original: 160000 EU)
    public static final int NANOSABER_MAX_ENERGY = 160000;
    // Nano saber transfer limit (IC2 original: 500 EU/t)
    public static final int NANOSABER_CHARGE_RATE = 500;
    // Nano saber tier (IC2 original: 3 - HV)
    public static final int NANOSABER_TIER = 3;
    // Nano saber energy cost for each use (IC2 original: 100 EU)
    public static final int NANOSABER_ENERGY_PER_USE = 100;

    // Nano saber attack cost (IC2 original: 400 EU)
    public static final int ATTACK_COST = 400;
    // Nano saber activation cost (IC2 original: 16 EU)
    public static final int ACTIVATE_COST = 16;

    // Nano saber damage when off (IC2 original: 4.0)
    public static final float DAMAGE_INACTIVE = 4.0F;
    // Nano saber damage when on (IC2 original: 20.0)
    public static final float DAMAGE_ACTIVE = 20.0F;

    private static final String TAG_ACTIVE = "NanoSaberActive";

    public mio_icif_nanosaber(Properties properties) {
        super(properties.enchantable(15), NANOSABER_MAX_ENERGY, 0L, "nanosaber", NANOSABER_CHARGE_RATE, NANOSABER_ENERGY_PER_USE, NANOSABER_TIER);
    }

    public static boolean isActive(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty()) {
            return customData.copyTag().getBooleanOr(TAG_ACTIVE, false);
        }
        return false;
    }

    public static void setActive(ItemStack stack, boolean active) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putBoolean(TAG_ACTIVE, active);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static Component getStatusName(ItemStack stack) {
        return isActive(stack)
            ? Component.translatable("hud.siteration.nanosaber.mode_active")
            : Component.translatable("hud.siteration.nanosaber.mode_inactive");
    }

    @Override
    public void toggleActive(ItemStack stack, Player player) {
        boolean currentActive = isActive(stack);
        if (currentActive) {
            setActive(stack, false);
            player.sendOverlayMessage(Component.translatable("message.siteration.nanosaber.deactivated"));
        } else {
            // 0.1.11.197 (T4, W-18): the activation fee is paid (it was only checked); messages on the action bar
            if (!player.level().isClientSide() && consumeEnergy(stack, ACTIVATE_COST)) {
                setActive(stack, true);
                player.sendOverlayMessage(Component.translatable("message.siteration.nanosaber.activated"));
            } else {
                player.sendOverlayMessage(Component.translatable("message.siteration.nanosaber.no_energy"));
            }
        }
    }

    private static final net.minecraft.world.item.component.ItemAttributeModifiers ACTIVE_DAMAGE = swordAttributes(DAMAGE_ACTIVE);
    private static final net.minecraft.world.item.component.ItemAttributeModifiers INACTIVE_DAMAGE = swordAttributes(DAMAGE_INACTIVE);

    /**
     * 0.1.11.197 (T4, D5): damage with a sword's attack speed (1.6 a second). The saber had no speed penalty, so it hit
     * 4 times a second (the hurt cooldown of a target still capped it at 2).
     */
    private static net.minecraft.world.item.component.ItemAttributeModifiers swordAttributes(double damage) {
        return net.minecraft.world.item.component.ItemAttributeModifiers.builder()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_ID, -2.4,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
            .build();
    }

    /** IC2 {@code getAttributeModifiers}: 20 when on, 4 when off, as an attack damage attribute. */
    @Override
    public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return isActive(stack) ? ACTIVE_DAMAGE : INACTIVE_DAMAGE;
    }

    /** Protect allies: against them a lit blade hits like an unlit one. */
    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource damageSource) {
        if (damageSource.getDirectEntity() instanceof LivingEntity living) {
            ItemStack held = living.getMainHandItem();
            if (isActive(held) && feature(held, FEATURE_PROTECT_ALLIES) && isAlly(target)) return DAMAGE_INACTIVE - DAMAGE_ACTIVE;
        }
        return 0.0F;
    }

    /** IC2 {@code getDestroySpeed}: on, 50 on cobwebs and 4 on everything else; off, 1. */
    @Override
    public float getDestroySpeed(ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        if (!isActive(stack)) return 1.0F;
        return state.is(net.minecraft.world.level.block.Blocks.COBWEB) ? 50.0F : 4.0F;
    }

    /** IC2 tool class Sword: cobwebs drop their string. */
    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.COBWEB) || super.isCorrectToolForDrops(stack, state);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide() && isActive(stack) && !(feature(stack, FEATURE_PROTECT_ALLIES) && isAlly(target))) {
            if (!consumeEnergy(stack, ATTACK_COST)) {
                setActive(stack, false);
            }
        }

    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        boolean active = isActive(stack);
        if (active) {
            tooltip.add(Component.translatable("tooltip.siteration.nanosaber.active"));
        } else {
            tooltip.add(Component.translatable("tooltip.siteration.nanosaber.inactive"));
        }
        com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureTooltip.appendAll(tooltip, stack, getFeatures(stack));
        tooltip.forEach(tooltipOutput);
    }

    @Override
    public Component getEquipmentHudText(ItemStack stack) {
        return Component.translatable("hud.siteration.nanosaber.display",
            getStatusName(stack), getEnergy(stack), getMaxEnergy());
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BLOCK;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || isActive(oldStack) != isActive(newStack);
    }

    // ---- equipment console (IToolModeProvider)
    @Override public java.util.List<net.minecraft.network.chat.Component> toolModes(ItemStack stack) {
        return java.util.List.of(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.off"), net.minecraft.network.chat.Component.translatable("tool_mode.siteration.on"));
    }
    @Override public int toolModeIndex(ItemStack stack) { return isActive(stack) ? 1 : 0; }
}
