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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemUseAnimation;

import java.util.List;

@SuppressWarnings("null")
public class mio_icif_quantum_sword extends mio_icif_tool_elc implements com.miophas.singularity_iteration.core.api.tool.IToolModeProvider, IEquipmentHudProvider {
    public static final int SWORD_MAX_ENERGY = 10000000;
    public static final int SWORD_CHARGE_RATE = 2048;
    public static final int SWORD_TIER = 4;
    public static final int ENERGY_PER_USE = 100;

    /** 0.1.11.197 (T4, D5): a hyper-mode hit costs 1,500 EU (it was 800); a normal hit costs {@link #NORMAL_ATTACK_COST}. */
    public static final int ATTACK_COST = 1500;
    /** 0.1.11.197 (T4, D5): a normal hit costs 400 EU (it was free); with less, the sword hits for {@link #DAMAGE_FLAT}. */
    public static final int NORMAL_ATTACK_COST = 400;
    public static final float DAMAGE_FLAT = 5.0F;
    public static final int ACTIVATE_COST = 100;
    public static final float DAMAGE_NORMAL = 25.0F;
    public static final float DAMAGE_HYPER = 37.5F;

    private static final String TAG_HYPER = "QuantumSwordHyper";

    public mio_icif_quantum_sword(Properties properties) {
        super(properties.enchantable(15), SWORD_MAX_ENERGY, 0L, "quantum_sword", SWORD_CHARGE_RATE, ENERGY_PER_USE, SWORD_TIER);
    }

    /**
     * Base damage and speed as real attribute modifiers, so the tooltip shows "Attack Damage" /
     * "Attack Speed" like a sword (player base 1 + 24 = 25). Hyper mode adds its extra on hit.
     * Sweeping ratio gives the quantum blade a strong sweep (50% of the hit).
     */
    private static final net.minecraft.world.item.component.ItemAttributeModifiers CHARGED = attributes(DAMAGE_NORMAL);
    private static final net.minecraft.world.item.component.ItemAttributeModifiers FLAT = attributes(DAMAGE_FLAT);

    /** 0.1.11.197 (T4, D5): the full blade while a normal hit can be paid. */
    @Override
    public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return hasEnoughEnergy(stack, NORMAL_ATTACK_COST) ? CHARGED : FLAT;
    }

    private static net.minecraft.world.item.component.ItemAttributeModifiers attributes(float damage) {
        return net.minecraft.world.item.component.ItemAttributeModifiers.builder()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage - 1.0,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_ID, -2.4,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.SWEEPING_DAMAGE_RATIO,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("siteration", "quantum_sweep"), 0.5,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
            .build();
    }

    /** Vanilla sword abilities: sweeping attack (and sword digging of cobwebs etc.). */
    @Override
    public boolean canPerformAction(net.minecraft.world.item.ItemInstance instance, net.neoforged.neoforge.common.ItemAbility ability) {
        if (!(instance instanceof ItemStack stack)) return false;
        return ability == net.neoforged.neoforge.common.ItemAbilities.SWORD_SWEEP
            || ability == net.neoforged.neoforge.common.ItemAbility.get("sword_dig")
            || super.canPerformAction(stack, ability);
    }

    public static boolean isHyperState(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty()) {
            return customData.copyTag().getBooleanOr(TAG_HYPER, false);
        }
        return false;
    }

    public static void setHyperState(ItemStack stack, boolean active) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putBoolean(TAG_HYPER, active);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public void toggleActive(ItemStack stack, Player player) {
        boolean current = isHyperState(stack);
        if (current) {
            setHyperState(stack, false);
            player.sendOverlayMessage(Component.translatable("message.siteration.quantum_sword.deactivated"));
        } else {
            // 0.1.11.197 (T4, W-18): the activation fee is paid (it was only checked); messages on the action bar
            if (!player.level().isClientSide() && consumeEnergy(stack, ACTIVATE_COST)) {
                setHyperState(stack, true);
                player.sendOverlayMessage(Component.translatable("message.siteration.quantum_sword.activated"));
            } else {
                player.sendOverlayMessage(Component.translatable("message.siteration.quantum_sword.no_energy"));
            }
        }
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource damageSource) {
        Entity directEntity = damageSource.getDirectEntity();
        if (directEntity instanceof LivingEntity living) {
            ItemStack mainHand = living.getMainHandItem();
            if (!mainHand.isEmpty() && mainHand.getItem() == this) {
                // the base 25 comes from the attribute modifier; only hyper mode adds on top
                return isHyperState(mainHand) ? DAMAGE_HYPER - DAMAGE_NORMAL : 0F;
            }
        }
        return 0F;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide()) {
            if (isHyperState(stack)) {
                if (!consumeEnergy(stack, ATTACK_COST)) setHyperState(stack, false);
            } else {
                consumeEnergy(stack, NORMAL_ATTACK_COST);   // 0.1.11.197 (T4, D5): a normal hit is no longer free
            }
        }

    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        if (isHyperState(stack)) {
            tooltip.add(Component.translatable("tooltip.siteration.quantum_sword.hyper"));
        }
        tooltip.forEach(tooltipOutput);
    }

    @Override
    public Component getEquipmentHudText(ItemStack stack) {
        return Component.translatable("hud.siteration.quantum_sword.display",
            isHyperState(stack)
                ? Component.translatable("hud.siteration.quantum_sword.mode_hyper")
                : Component.translatable("hud.siteration.quantum_sword.mode_normal"),
            getEnergy(stack), getMaxEnergy());
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BLOCK;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || isHyperState(oldStack) != isHyperState(newStack);
    }

    // ---- equipment console (IToolModeProvider)
    @Override public java.util.List<net.minecraft.network.chat.Component> toolModes(ItemStack stack) {
        return java.util.List.of(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.off"), net.minecraft.network.chat.Component.translatable("tool_mode.siteration.hyper"));
    }
    @Override public int toolModeIndex(ItemStack stack) { return isHyperState(stack) ? 1 : 0; }
}
