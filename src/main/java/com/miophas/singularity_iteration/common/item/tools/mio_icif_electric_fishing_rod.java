package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.item.IFishingRodItem;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 电动鱼竿
 * 使用电力代替耐久度进行钓鱼
 */
@SuppressWarnings("null")
public class mio_icif_electric_fishing_rod extends mio_icif_tool_elc implements IFishingRodItem {

    private static final int MAX_ENERGY = 12000;
    private static final int TRANSFER_SPEED = 32;
    private static final int ENERGY_COST = 100;

    public mio_icif_electric_fishing_rod(Item.Properties properties) {
        super(properties, MAX_ENERGY, 0L, "item_electric_fishing_rod", TRANSFER_SPEED, ENERGY_COST, 1);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!hasEnoughEnergy(stack, ENERGY_COST)) {
            return InteractionResult.FAIL;
        }

        if (player.fishing != null) {
            // 收杆
            if (!level.isClientSide()) {
                // 0.1.11.194 (T1, I-09): debit first, through the shared atomic path (Energy Saving applied there)
                if (consumeEnergy(stack, ENERGY_COST)) player.fishing.retrieve(stack);
            }

            level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.FISHING_BOBBER_RETRIEVE,
                SoundSource.NEUTRAL,
                1.0F,
                0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F)
            );
            player.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ITEM_INTERACT_FINISH);
        } else {
            // 抛竿
            level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.FISHING_BOBBER_THROW,
                SoundSource.NEUTRAL,
                0.5F,
                0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F)
            );
            if (level instanceof ServerLevel serverlevel) {
                int j = (int)(EnchantmentHelper.getFishingTimeReduction(serverlevel, stack, player) * 20.0F);
                int k = EnchantmentHelper.getFishingLuckBonus(serverlevel, stack, player);
                level.addFreshEntity(new FishingHook(player, level, k, j));
            }

            player.awardStat(Stats.ITEM_USED.get(this));
            player.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ITEM_INTERACT_START);
        }

        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME).heldItemTransformedTo(stack);
    }

    @Override
    public boolean canPerformAction(net.minecraft.world.item.ItemInstance instance, net.neoforged.neoforge.common.ItemAbility itemAbility) {
        if (!(instance instanceof ItemStack stack)) return false;
        return net.neoforged.neoforge.common.ItemAbilities.DEFAULT_FISHING_ROD_ACTIONS.contains(itemAbility);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, tooltipFlag);
        tooltipOutput.accept(Component.translatable("tooltip.siteration.electric_fishing_rod.desc"));
    }
}
