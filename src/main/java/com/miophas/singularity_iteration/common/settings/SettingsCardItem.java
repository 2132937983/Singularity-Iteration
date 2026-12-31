package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.common.util.AnswerSound;
import com.miophas.singularity_iteration.common.util.WorldSounds;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.446: the machine settings card. Sneaking use on a machine copies its settings, use on a machine writes the chosen record
 * there (with a reach: to all machines of that kind round it, after a second click), use in the air opens the card
 * ({@code common.client.settings.SettingsCardScreen}). What is written is only what a machine names in its {@code SettingSheet}.
 */
public class SettingsCardItem extends Item {
    public SettingsCardItem(Properties properties) { super(properties.stacksTo(1)); }

    public static SettingsCard read(ItemStack stack) { return stack.getOrDefault(mio_icif_data_components.SETTINGS_CARD.get(), SettingsCard.BLANK); }

    public static void write(ItemStack stack, SettingsCard card) {
        if (card.equals(SettingsCard.BLANK)) stack.remove(mio_icif_data_components.SETTINGS_CARD.get());
        else stack.set(mio_icif_data_components.SETTINGS_CARD.get(), card);
    }

    /** Before the block's own use, else the window of the machine opens. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        StatefulBlockEntity machine = SettingsService.machine(context.getLevel(), context.getClickedPos());
        if (player == null || machine == null) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server)) return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        if (!PacketRateLimit.allow(server, PacketRateLimit.SETTINGS)) return InteractionResult.CONSUME;
        SettingsService.Said said = player.isSecondaryUseActive() ? SettingsService.copyTo(server, machine, stack, card -> write(stack, card))
            : SettingsService.pasteFrom(server, machine, stack);
        player.displayClientMessage(said.text(), true);
        if (said.good()) WorldSounds.at(context.getLevel(), context.getClickedPos(), mio_icif_sounds.SERVICE_CALIBRATE);   // 0.1.11.451
        else AnswerSound.play(player, mio_icif_sounds.DATA_FAILED);
        return InteractionResult.CONSUME;
    }

    /** The client opens the card. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        SettingsCard card = read(stack);
        String k = "tooltip.mio_icif.settings_card.";
        for (int i = 0; i < card.records().size(); i++) {
            SettingsRecord record = card.records().get(i);
            tooltip.add(Component.literal(i == card.chosen() ? "▶ " : "   ").append(record.title())
                .append(" · ").append(Component.translatable(k + "count", record.used())).withStyle(i == card.chosen() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
        if (card.factory()) tooltip.add(Component.literal("▶ ").append(Component.translatable("gui.mio_icif.settings.factory")).withStyle(ChatFormatting.GOLD));
        if (card.blocks() > 0) tooltip.add(Component.translatable("gui.mio_icif.settings.reach", Component.translatable("gui.mio_icif.settings.reach.blocks", card.blocks())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(k + "copy").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(k + "paste").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(k + "open").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(k + "never").withStyle(ChatFormatting.DARK_GRAY));
    }
}
