// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.TradeTerminalBlockEntity;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.SettlementStorages;
import com.miophas.singularity_iteration.common.exchange.TerminalRules;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.10.27 (X2): the menu of the Trade Terminal. Slots 0-26 the sell buffer (put in: TRADE, take out: CONFIG), 27-35 the
 * output buffer (take out: CONFIG), 36 the settlement slot of this viewer (TRADE; returned when the menu closes), 37-72 the
 * player inventory. The viewer's access level is menu data 0; the server checks it again on every click and action.
 */
@SuppressWarnings("null")
public class TradeTerminalMenu extends MachineMenu<TradeTerminalBlockEntity> {
    public static final int SELL_FIRST = 0, OUTPUT_FIRST = TerminalRules.SELL_SLOTS, SETTLE = OUTPUT_FIRST + TerminalRules.OUTPUT_SLOTS,
        INV_FIRST = SETTLE + 1, INV_END = INV_FIRST + 36;
    /** Slot positions in the panel (the screen draws the frames there). */
    public static final int SELL_X = 8, SELL_Y = 34, OUTPUT_Y = 104, SETTLE_X = 192, SETTLE_Y = 34, INV_Y = 140, HOTBAR_Y = 198;

    private final SimpleContainer settlement = new SimpleContainer(1);
    private final Player viewer;
    private final Value access;
    /** Client: the panel shows the buffer page (all slots drawn and clickable). */
    public boolean bufferView = true;
    /** Client: the panel shows the settlement page (the settlement slot and the inventory drawn and clickable). */
    public boolean settleView;

    public TradeTerminalMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public TradeTerminalMenu(int id, Inventory inventory, @Nullable TradeTerminalBlockEntity terminal) {
        super(mio_icif_menus.TRADE_TERMINAL_MENU_TYPE.get(), id, inventory, terminal);
        viewer = inventory.player;
        access = value(m -> m.levelOf(viewer));
        Container sell = terminal != null ? terminal.sellBuffer() : new SimpleContainer(TerminalRules.SELL_SLOTS);
        Container output = terminal != null ? terminal.outputBuffer() : new SimpleContainer(TerminalRules.OUTPUT_SLOTS);
        for (int i = 0; i < TerminalRules.SELL_SLOTS; i++) addSlot(new BufferSlot(sell, i, SELL_X + i % 9 * 18, SELL_Y + i / 9 * 18) {
            @Override public boolean mayPlace(ItemStack stack) { return may(TerminalRules.Action.LOAD_BUFFER) && ExchangeService.sellableAs(stack) != null; }
        });
        for (int i = 0; i < TerminalRules.OUTPUT_SLOTS; i++) addSlot(new BufferSlot(output, i, SELL_X + i * 18, OUTPUT_Y));
        addSlot(new PageSlot(settlement, 0, SETTLE_X, SETTLE_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return may(TerminalRules.Action.SETTLE) && SettlementStorages.accepts(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int i = 0; i < 27; i++) addSlot(new PageSlot(inventory, 9 + i, SELL_X + i % 9 * 18, INV_Y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new PageSlot(inventory, i, SELL_X + i * 18, HOTBAR_Y));
    }

    /** The viewer's access level ({@link TerminalRules}); on the server the one of this moment. */
    public int level() { return blockEntity != null ? blockEntity.levelOf(viewer) : access.get(); }

    private boolean may(TerminalRules.Action action) { return TerminalRules.may(level(), action); }

    /** The settlement container of this viewer. */
    public SimpleContainer settlementSlot() { return settlement; }

    /** The inventory and the settlement slot: on the buffer and the settlement page. */
    private class PageSlot extends Slot {
        PageSlot(Container c, int index, int x, int y) { super(c, index, x, y); }

        @Override public boolean isActive() { return !viewer.level().isClientSide || bufferView || settleView; }
    }

    /** The buffers: on the buffer page only. */
    private class BufferSlot extends PageSlot {
        BufferSlot(Container c, int index, int x, int y) { super(c, index, x, y); }

        @Override public boolean isActive() { return !viewer.level().isClientSide || bufferView; }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return may(TerminalRules.Action.TAKE_BUFFER); }
    }

    /**
     * Into the sell buffer only for a viewer who may take items out again (a shift-click of a trade-level player would give the
     * items to the owner by mistake; they put items in by clicking a slot).
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < INV_FIRST || index >= INV_END) return super.quickMoveStack(player, index);
        ItemStack settled = move(index, SETTLE, INV_FIRST);
        return settled.isEmpty() && may(TerminalRules.Action.TAKE_BUFFER) ? move(index, SELL_FIRST, OUTPUT_FIRST) : settled;
    }

    /** A viewer whose access was taken away loses the panel. */
    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && (blockEntity == null || !player.isSpectator() && TerminalRules.may(blockEntity.levelOf(player), TerminalRules.Action.OPEN));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) clearContainer(player, settlement);
    }
}
