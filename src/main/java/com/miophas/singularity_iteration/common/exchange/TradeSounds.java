package com.miophas.singularity_iteration.common.exchange;

import com.miophas.singularity_iteration.common.exchange.ExchangeService.Result;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.AnswerSound;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.451: what became of an action at the exchange, as a sound for the player who asked: goods changed hands, an order rests in
 * a book, a bid went to the auction, or nothing came of it. The keys of the trade screens are silent, this answers for them.
 */
final class TradeSounds {
    private TradeSounds() {}

    private static final String PREFIX = "message.mio_icif.exchange.";

    /** {@code result}: null when the action did not run (no energy for the fee, the data plan is not paid). */
    static void tell(ServerPlayer player, @Nullable Result result) {
        AnswerSound.play(player, result == null || !result.ok() ? mio_icif_sounds.TRADE_FAILED : of(result.key().replace(PREFIX, "")));
    }

    static DeferredHolder<SoundEvent, SoundEvent> of(String key) {
        return switch (key) {
            case "sold", "bought", "box_sold", "box_sold_scrap", "shop_traded", "delivered", "bounty_completed", "bounty_delivered_left" -> mio_icif_sounds.TRADE_SOLD;
            case "order_rested", "posted", "shop_posted", "future_opened", "future_added", "bond_bought", "fund_subscribed", "fund_redeem_booked",
                "terminal.order_saved" -> mio_icif_sounds.TRADE_ORDER;
            case "auction_submitted" -> mio_icif_sounds.TRADE_BID;
            case "cancelled", "auction_cancelled", "withdrawn", "shop_withdrawn", "fund_cancelled", "bounty_abandoned", "terminal.order_removed",
                "card.revoked" -> mio_icif_sounds.UI_CANCEL;
            case "bank_mode_on", "bank_mode_off", "commission_notice_on", "commission_notice_off", "ranking_hidden", "ranking_shown", "shop_paused",
                "shop_resumed" -> mio_icif_sounds.UI_TOGGLE;
            case "bounty_refreshed" -> mio_icif_sounds.TERMINAL_REFRESH;
            case "terminal.access_saved" -> mio_icif_sounds.UI_SAVE;
            default -> mio_icif_sounds.UI_CONFIRM;
        };
    }
}
