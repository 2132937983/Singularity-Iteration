// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.normal;

import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.IdCardData;
import com.miophas.singularity_iteration.common.exchange.IdCardRules;
import com.miophas.singularity_iteration.common.exchange.IdCards;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.10.28 (X4): the ID card of the exchange ({@link IdCards}). Blank: using it makes it the user's personal card. Personal
 * card: using it opens the holder's account from anywhere (orders, auction orders, mailbox, issued cards). Delegate card
 * (written at a Trade Terminal): carried by its holder, it gives the card's level at the issuer's terminals; using it shows
 * whether it is valid. A card works only for its holder.
 */
public class IdCardItem extends Item {
    /** Client hook (installed by the client setup): opens the account screen of a personal card. */
    @Nullable public static volatile Runnable OPEN_ACCOUNT;

    public IdCardItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        IdCardData c = stack.get(mio_icif_data_components.ID_CARD.get());
        if (c == null) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                ItemStack card = IdCards.writePersonal(sp);
                stack.shrink(1);
                if (stack.isEmpty()) player.setItemInHand(hand, card);
                else if (!player.getInventory().add(card)) player.drop(card, false);
                sp.sendOverlayMessage(Component.translatable("message.siteration.card.personal"));
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME).heldItemTransformedTo(player.getItemInHand(hand));
        }
        if (!c.holder().equals(player.getUUID())) {
            if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.siteration.card.not_yours", c.holderName()));
            return InteractionResult.FAIL;
        }
        if (c.personal()) {
            if (level.isClientSide()) {
                Runnable open = OPEN_ACCOUNT;
                if (open != null) open.run();
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME).heldItemTransformedTo(stack);
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            IdCardRules.Check check = IdCards.check(sp.level().getServer(), c, sp.getUUID());
            sp.sendSystemMessage(Component.translatable("message.siteration.card.status." + check.name().toLowerCase(java.util.Locale.ROOT),
                c.issuerName(), Component.translatable("gui.siteration.terminal.level." + c.level()), c.expiry() - ExchangeService.today(sp.level().getServer()) + 1));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME).heldItemTransformedTo(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        IdCardData c = stack.get(mio_icif_data_components.ID_CARD.get());
        if (c == null) {
            tooltipOutput.accept(Component.translatable("item.siteration.normal.item_id_card.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltipOutput.accept(Component.translatable("item.siteration.normal.item_id_card.holder", c.holderName()).withStyle(ChatFormatting.AQUA));
        if (c.personal()) {
            tooltipOutput.accept(Component.translatable("item.siteration.normal.item_id_card.personal").withStyle(ChatFormatting.GRAY));
        } else {
            tooltipOutput.accept(Component.translatable("item.siteration.normal.item_id_card.delegate", c.issuerName(),
                Component.translatable("gui.siteration.terminal.level." + Math.max(0, Math.min(4, c.level())))).withStyle(ChatFormatting.GRAY));
            tooltipOutput.accept(Component.translatable("item.siteration.normal.item_id_card.expiry", c.expiry() + 1).withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltipOutput.accept(Component.translatable("item.siteration.normal.item_id_card.serial", c.serial()).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        IdCardData c = stack.get(mio_icif_data_components.ID_CARD.get());
        return c != null && c.personal();
    }
}
