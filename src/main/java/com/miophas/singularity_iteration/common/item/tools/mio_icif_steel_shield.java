package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.item.IShieldItem;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

@SuppressWarnings("null")
public class mio_icif_steel_shield extends mio_icif_tool_elc implements IShieldItem {
    public static final int STEEL_SHIELD_MAX_ENERGY = 50000;
    public static final int STEEL_SHIELD_CHARGE_RATE = 128;
    public static final int STEEL_SHIELD_TIER = 2;
    public static final int STEEL_SHIELD_ENERGY_PER_USE = 100;
    /** EU needed to raise the shield. */
    public static final int BLOCK_COST = 100;
    /** 0.1.11.197 (T4, D5): EU per point of damage the shield stops; it used to block without limit. */
    public static final int EU_PER_BLOCKED_DAMAGE = 50;
    /** 0.1.11.197 (T4, D5): a flat shield cannot be raised for this long, as a shield struck by an axe. */
    public static final int FLAT_COOLDOWN = 100;

    public mio_icif_steel_shield(Properties properties) {
        super(properties.equippableUnswappable(EquipmentSlot.OFFHAND)
                .delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(
                    0.25F, 1.0F,
                    List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)),
                    new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F),
                    Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                    Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK))),
            STEEL_SHIELD_MAX_ENERGY, 0L, "steel_shield", STEEL_SHIELD_CHARGE_RATE, STEEL_SHIELD_ENERGY_PER_USE, STEEL_SHIELD_TIER);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!hasEnoughEnergy(stack, BLOCK_COST)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.siteration.steel_shield.no_energy"));
            }
            return InteractionResult.PASS;
        }
        player.startUsingItem(hand);
        return InteractionResult.SUCCESS.heldItemTransformedTo(stack);
    }

    /**
     * 0.1.11.197 (T4, D5): a blocked hit costs {@link #EU_PER_BLOCKED_DAMAGE} EU a point. The shield used to charge 100 EU
     * only when it was lowered, so it blocked without limit. A shield that cannot pay lets the hit through and cannot be
     * raised for {@link #FLAT_COOLDOWN} ticks. Called from {@code LivingShieldBlockEvent}.
     */
    public static void onShieldBlock(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        LivingEntity blocker = event.getEntity();
        if (!event.getBlocked() || blocker.level().isClientSide()) return;
        ItemStack stack = blocker.getUseItem();
        if (!(stack.getItem() instanceof mio_icif_steel_shield shield)) return;
        long cost = (long) Math.ceil(event.getBlockedDamage()) * EU_PER_BLOCKED_DAMAGE;
        event.setShieldDamage(0);
        if (cost <= 0 || shield.consumeEnergy(stack, cost)) return;
        event.setBlocked(false);
        blocker.stopUsingItem();
        if (blocker instanceof Player player) {
            player.getCooldowns().addCooldown(stack, FLAT_COOLDOWN);
            player.sendOverlayMessage(Component.translatable("message.siteration.steel_shield.no_energy"));
        }
        blocker.level().playSound(null, blocker.getX(), blocker.getY(), blocker.getZ(),
            net.minecraft.sounds.SoundEvents.SHIELD_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BLOCK;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        tooltip.add(Component.translatable("tooltip.siteration.steel_shield.energy", getEnergy(stack), STEEL_SHIELD_MAX_ENERGY));
        tooltip.forEach(tooltipOutput);
    }


    public boolean isShield(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return true;
    }


    @Override
    public boolean canPerformAction(net.minecraft.world.item.ItemInstance instance, net.neoforged.neoforge.common.ItemAbility itemAbility) {
        if (!(instance instanceof ItemStack stack)) return false;
        return itemAbility == net.neoforged.neoforge.common.ItemAbility.get("shield_block");
    }
}
