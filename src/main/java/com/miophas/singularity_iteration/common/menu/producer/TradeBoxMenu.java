// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.TradeBoxBlockEntity;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.TradeBoxRules;
import com.miophas.singularity_iteration.common.exchange.TradeBoxes;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.10.42: the menu of a Trade Box. Slots 0..26 (basic) or 0..53 (advanced) the box, then the 9 return slots of the
 * advanced box (take out only), then the player inventory. Each tier has its own menu type; the filter is not a slot: the panel sets it with an action and the server
 * reads the item on the cursor.
 */
@SuppressWarnings("null")
public class TradeBoxMenu extends MachineMenu<TradeBoxBlockEntity> {
    /** Slot positions in the panel (the screen draws the frames there). */
    public static final int SELL_X = 8, SELL_Y = 18, INV_Y = 140, HOTBAR_Y = 198, RETURN_X = 260, RETURN_Y = 96;

    private final int tier;
    public final int sellSlots;

    /** Client: a box of {@code tier}. */
    public TradeBoxMenu(int id, Inventory inventory, int tier) { this(id, inventory, null, tier); }

    public TradeBoxMenu(int id, Inventory inventory, TradeBoxBlockEntity box) {
        this(id, inventory, box, box.tier());
    }

    private TradeBoxMenu(int id, Inventory inventory, @Nullable TradeBoxBlockEntity box, int tier) {
        super(tier == TradeBoxRules.ADVANCED ? mio_icif_menus.TRADE_BOX_ADVANCED_MENU_TYPE.get() : mio_icif_menus.TRADE_BOX_MENU_TYPE.get(), id, inventory, box);
        this.tier = tier;
        this.sellSlots = TradeBoxRules.slots(tier);
        Container sell = box != null ? box.sellContainer() : new SimpleContainer(sellSlots);
        Container back = box != null ? box.returnContainer() : new SimpleContainer(TradeBoxRules.RETURN_SLOTS);
        for (int i = 0; i < sellSlots; i++) addSlot(new SellSlot(sell, i, SELL_X + (i % 9) * 18, SELL_Y + (i / 9) * 18));
        if (tier == TradeBoxRules.ADVANCED)
            for (int i = 0; i < TradeBoxRules.RETURN_SLOTS; i++) addSlot(new ReturnSlot(back, i, RETURN_X + (i % 3) * 18, RETURN_Y + (i / 3) * 18));
        player(inventory, SELL_X, INV_Y, HOTBAR_Y);
    }

    public int tier() { return tier; }

    public boolean advanced() { return tier == TradeBoxRules.ADVANCED; }

    private final class SellSlot extends Slot {
        SellSlot(Container c, int index, int x, int y) { super(c, index, x, y); }

        @Override
        public boolean mayPlace(ItemStack stack) {
            // the server checks the filter too (the client knows only that it is a commodity)
            return blockEntity != null ? TradeBoxes.accepts(tier, blockEntity.filter(), stack) : ExchangeService.sellableAs(stack) != null;
        }
    }

    private static final class ReturnSlot extends Slot {
        ReturnSlot(Container c, int index, int x, int y) { super(c, index, x, y); }

        @Override
        public boolean mayPlace(ItemStack stack) { return false; }
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && (blockEntity == null || !player.isSpectator() && blockEntity.mayOpen(player));
    }
}
