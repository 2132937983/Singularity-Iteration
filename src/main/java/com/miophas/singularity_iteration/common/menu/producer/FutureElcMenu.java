package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_future_elc;
import com.miophas.singularity_iteration.common.exchange.ExchangeHost;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.SettlementStorages;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The futures panel: the sell box, the player's inventory and the settlement slot, which the panel places where its page has
 * them. Everything else on it comes in the packets of the exchange.
 */
public class FutureElcMenu extends MachineMenu<mio_icif_future_elc> {

    /** 0.1.10.25 (X1): slots 1-18 are the sell box, 19-54 the player inventory (27 main, then the hotbar). */
    public static final int SELL_BOX_SIZE = 18, SELL_BOX_FIRST = 1, INVENTORY_FIRST = SELL_BOX_FIRST + SELL_BOX_SIZE, INVENTORY_END = INVENTORY_FIRST + 36;
    /** 0.1.10.27 (X2): slot 55 holds a container for bulk settlement (shulker box, backpack, AE2 cell, UU-matter container). */
    public static final int SETTLEMENT_SLOT = 55;
    /** 0.1.10.27: the panel tells the server which page it shows (settlement page on / off). */
    public static final int BUTTON_SETTLE_PAGE = 106, BUTTON_OTHER_PAGE = 107;

    /** Client: the page that is shown; only then are its slots drawn and clickable. The server is told of the settlement page. */
    public boolean sellView, settleView;

    private final Player owner;
    private final SimpleContainer sellBox = new SimpleContainer(SELL_BOX_SIZE), settlement = new SimpleContainer(1);

    public FutureElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public FutureElcMenu(int id, Inventory inventory, @Nullable mio_icif_future_elc machine) { this(mio_icif_menus.FUTURE_ELC_MENU_TYPE.get(), id, inventory, machine); }

    /** 0.1.10.38: {@code machine} is null for the panel of a Portable Futures Trader. */
    protected FutureElcMenu(MenuType<?> type, int id, Inventory inventory, @Nullable mio_icif_future_elc machine) {
        super(type, id, inventory, machine, null, 0);
        owner = inventory.player;
        panel(new SimpleContainer(1), 0, () -> true, stack -> false);   // kept, so that the numbers of the others stay
        for (int i = 0; i < SELL_BOX_SIZE; i++) panel(sellBox, i, () -> sellView, stack -> ExchangeService.sellable(owner, stack) != null);
        for (int i = 0; i < 36; i++) panel(inventory, (i + 9) % 36, () -> sellView || settleView, stack -> true);
        panel(settlement, 0, () -> settleView, SettlementStorages::accepts);
    }

    private void panel(Container container, int index, BooleanSupplier shown, Predicate<ItemStack> accepts) {
        addSlot(new Slot(container, index, -10000, -10000) {
            @Override public boolean isActive() { return !owner.level().isClientSide || shown.getAsBoolean(); }
            @Override public boolean mayPlace(ItemStack stack) { return accepts.test(stack); }
            @Override public int getMaxStackSize() { return container == settlement ? 1 : super.getMaxStackSize(); }
        });
    }

    /** 0.1.10.25: the sell box of this menu (each player has their own while the panel is open). */
    public SimpleContainer sellBox() { return sellBox; }

    /** 0.1.10.27: the settlement container of this menu (returned to the player when the menu closes). */
    public SimpleContainer settlementSlot() { return settlement; }

    /** 0.1.10.25: moves the sellable stacks of the main inventory (not the hotbar) into the sell box. */
    public void fillSellBox(Player player) {
        for (int i = INVENTORY_FIRST; i < INVENTORY_FIRST + 27; i++) {
            Slot slot = slots.get(i);
            ItemStack stack = slot.getItem();
            if (ExchangeService.sellable(player, stack) != null && moveItemStackTo(stack, SELL_BOX_FIRST, INVENTORY_FIRST, false)) slot.setChanged();
        }
        broadcastChanges();
    }

    /** 0.1.10.25: puts the sell box back into the inventory; what does not fit goes to the exchange mailbox. */
    public void returnSellBox(Player player) {
        for (int i = 0; i < SELL_BOX_SIZE; i++) {
            ItemStack stack = sellBox.removeItemNoUpdate(i);
            if (stack.isEmpty() || player.getInventory().add(stack) || stack.isEmpty()) continue;
            if (player instanceof ServerPlayer sp) ExchangeService.toMailbox(sp, stack); else player.drop(stack, false);
        }
        sellBox.setChanged();
        broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!(player instanceof ServerPlayer)) return;
        returnSellBox(player);
        // 0.1.10.27 (X2): the settlement container goes back to the player (dropped when the inventory is full)
        ItemStack held = settlement.removeItemNoUpdate(0);
        if (!held.isEmpty() && !player.getInventory().add(held) && !held.isEmpty()) player.drop(held, false);
    }

    /** 0.1.10.38: what serves this panel: the machine here, the item in a Portable Futures Trader's menu. */
    public @Nullable ExchangeHost host() { return blockEntity; }

    /** 0.1.10.25 (X1), 0.1.10.27 (X2): between the inventory and the sell box, or the settlement slot on its page. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < SELL_BOX_FIRST || index >= slots.size() || !slots.get(index).hasItem()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem(), copy = stack.copy();
        boolean own = index >= INVENTORY_FIRST && index < INVENTORY_END;
        if (!(own ? settleView ? moveItemStackTo(stack, SETTLEMENT_SLOT, SETTLEMENT_SLOT + 1, false) : moveItemStackTo(stack, SELL_BOX_FIRST, INVENTORY_FIRST, false)
            : moveItemStackTo(stack, INVENTORY_FIRST, INVENTORY_END, true))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    /** On both sides and for both hosts: a shift-click goes by the page. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != BUTTON_SETTLE_PAGE && button != BUTTON_OTHER_PAGE) return false;
        settleView = button == BUTTON_SETTLE_PAGE;
        return true;
    }
}
