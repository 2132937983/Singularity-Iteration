// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Recall;
import com.miophas.singularity_iteration.common.client.screen.control.Pending;
import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelStyle;
import com.miophas.singularity_iteration.common.exchange.CardView;
import com.miophas.singularity_iteration.common.exchange.ExchangeView;
import com.miophas.singularity_iteration.common.exchange.MinPrice;
import com.miophas.singularity_iteration.common.exchange.RankingView;
import com.miophas.singularity_iteration.common.exchange.TerminalClientState;
import com.miophas.singularity_iteration.common.exchange.TerminalOrders;
import com.miophas.singularity_iteration.common.exchange.TerminalPackets;
import com.miophas.singularity_iteration.common.exchange.TerminalRules;
import com.miophas.singularity_iteration.common.exchange.TerminalView;
import com.miophas.singularity_iteration.common.exchange.WealthRules;
import com.miophas.singularity_iteration.common.future.FutureCommodity;
import com.miophas.singularity_iteration.common.future.FutureCommodityManager;
import com.miophas.singularity_iteration.common.menu.producer.TradeTerminalMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.IdCardRules;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;

/**
 * 0.1.10.27 (X2): the Trade Terminal panel in five pages: <b>Buffer</b> (sell buffer, output buffer, the settlement slot with
 * its actions, the inventory), <b>Orders</b> (the standing orders and an editor), <b>Access</b> (the access list and the team
 * level; only the owner edits), <b>Log</b> (the trades of the orders) and <b>Settlement</b> (the settlement slot as on the
 * futures panel: quote, sell, deliveries to bounties and commissions, UU-matter, purchases into the container). It shows the {@link TerminalView} that the server
 * sends; every action is a packet that the server checks again.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class TradeTerminalScreen extends mio_icif_screen<TradeTerminalMenu> {
    private static final String K = "gui.mio_icif.terminal.";
    private static final int W = 326, H = 222, TABS = 7, COL_X = 176, SETTLE_PAGE_X = 8, SETTLE_PAGE_Y = 34;
    /** 0.1.10.42: the ranking tab uses the texts of the exchange panel's ranking. */
    private static final String EX = "gui.mio_icif.exchange.";

    private final ShellUi ui = new ShellUi();
    private int tab = Recall.number("terminal.page", 0);
    private int requestTimer;
    private String settleSeen = "";
    // order editor
    private int editing = -1, commodity;
    private boolean editBuy, editEnabled = true;
    /** The sell mode of the editor: 0 auction, 1 instant, 2 instant with the scrap sink (0.1.10.28). */
    private int editMode;
    // 0.1.10.28 (X4): the scrap sink of the settlement sale; the ID card form
    private boolean scrapRest;
    private int cardLevel = TerminalRules.TRADE;
    private NumberBox cardDays;
    // access editor
    private int newLevel = TerminalRules.VIEW;
    // 0.1.10.42: the category of the ranking tab
    private int rankingCategory;
    // settlement page: the commodity to buy into the container
    private int buyCommodity;
    // 0.1.10.29: number boxes; nameBox stays a text field
    private NumberBox amountBox, limitBox, minBox, buyQty, buyLimit;
    private EditBox nameBox;
    /** 0.1.10.29: the editor's limit of an instant sale is a percent; the settlement minimum is in coins. */
    private boolean editPercent, minCoins;
    private static final long MAX_COINS = 999_999_999L;

    public TradeTerminalScreen(TradeTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    @Override
    protected void init() {
        super.init();
        // 0.1.10.29: number boxes with the ranges of the actions; a new init (window resized) keeps what was typed
        amountBox = box(amountBox, 0, ExchangeService.MAX_QUANTITY * 10L, 64);
        limitBox = box(limitBox, 0, MAX_COINS, 0);
        String name = nameBox == null ? "" : nameBox.getValue();
        nameBox = new EditBox(font, 0, 0, 40, 12, Component.empty());
        nameBox.setMaxLength(16);
        nameBox.setValue(name);
        addRenderableWidget(nameBox);
        minBox = box(minBox, 0, minCoins ? MAX_COINS : MinPrice.MAX_PERCENT, 0);
        buyQty = box(buyQty, 1, 100_000, 64);
        cardDays = box(cardDays, 1, 30, 7);
        buyLimit = box(buyLimit, 0, MAX_COINS, 0);
        request();
    }

    private NumberBox box(NumberBox old, long min, long max, long value) {
        NumberBox b = new NumberBox(font, min, max, old == null ? value : old.value());
        addRenderableWidget(b);
        return b;
    }

    private List<EditBox> boxes() { return List.of(amountBox, limitBox, nameBox, minBox, buyQty, buyLimit, cardDays); }

    /** The number of a box (0.1.10.29: clamped to its range), {@code fallback} when it is empty. */
    private static long num(EditBox b, long fallback) {
        if (b instanceof NumberBox n) return n.getValue().isEmpty() ? fallback : n.value();
        try { return b.getValue().isEmpty() ? fallback : Long.parseLong(b.getValue()); } catch (NumberFormatException e) { return fallback; }
    }

    // ------------------------------------------------------------------ network

    private void request() {
        // 0.1.10.42: the ranking tab asks for its category
        PacketDistributor.sendToServer(new TerminalPackets.Request(tab == 6 ? rankingCategory : -1));
        requestTimer = 0;
    }

    /** 0.1.11.446: a double click does not buy twice; the next view from the server is the answer. */
    private final Pending pending = new Pending();
    private Object asked;

    private void act(int kind, int c, String text, long a, long b, int flags) {
        var action = new TerminalPackets.TAction(kind, c, text, a, b, flags);
        pending.send(action, () -> PacketDistributor.sendToServer(action));
        asked = TerminalClientState.view();
        if (kind != TerminalPackets.OUTPUT_MODE && kind != TerminalPackets.TEAM_LEVEL) ui.answered();   // these two say nothing back
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (TerminalClientState.view() != asked) pending.answered();
        ItemStack s = menu.slots.get(TradeTerminalMenu.SETTLE).getItem();
        String seen = s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()) + "#" + s.getComponents().hashCode();
        if (!seen.equals(settleSeen)) { settleSeen = seen; request(); }
        if (++requestTimer >= 20) request();
    }

    @Override
    public void removed() {
        super.removed();
        Recall.keep("terminal.page", tab);
        TerminalClientState.clear();
    }

    // ------------------------------------------------------------------ input

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        ui.spots(out);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (Fields.clicked(this, mx, my, button)) return true;
        if (ui.clicked(mx, my, button)) return true;
        return (tab == 0 || tab == 4) && super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        // 0.1.11.446: the commodity changes only under the wheel (before, anywhere on the page)
        return Fields.scrolled(this, mx, my, sx, sy) || ui.scrolled(mx, my, sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    private void place(EditBox b, int x, int y, int w) {
        b.setX(leftPos + x); b.setY(topPos + y); b.setWidth(w); b.setVisible(true);
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null || !BuiltInRegistries.ITEM.containsKey(rl) ? Items.BARRIER : BuiltInRegistries.ITEM.get(rl);
    }

    private static String name(String id) { return new ItemStack(item(id)).getHoverName().getString(); }

    /** The level {@code by} places on from {@code level}, from VIEW to CONFIG and round again. */
    private static int level(int level, int by) {
        int from = TerminalRules.VIEW, count = TerminalRules.CONFIG - from + 1;
        return from + Math.floorMod(Math.max(level, from) - from + by, count);
    }

    private Component levelName(int level) { return Component.translatable(K + "level." + Math.max(0, Math.min(4, level))); }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        ui.begin(g, leftPos, topPos, mx, my);
        ui.shell(W, H);
        TerminalView v = TerminalClientState.view();
        header(g, v);
        if (v == null) {
            Component loading = Component.translatable(K + "loading");
            for (Slot slot : menu.slots) if (slot.isActive()) ui.slot(slot.x, slot.y);   // the things in it are there already
            ui.text(loading, TradeTerminalMenu.SELL_X, 24, PanelStyle.DIM);
            return;
        }
        if (v.level() < TerminalRules.CONFIG) ui.offBecause(Component.translatable(K + "level_low", levelName(v.level())));
        switch (tab) {
            case 0 -> buffer(g, v);
            case 1 -> orders(g, v);
            case 2 -> access(v);
            case 3 -> log(g, v);
            case 4 -> settlement(g, v);
            case 6 -> ranking(v);
            default -> cards(v);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) { }

    @Override
    protected int statusLampColor() { return 0; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        for (EditBox b : boxes()) b.setVisible(false);
        menu.bufferView = tab == 0;
        menu.settleView = tab == 4;
        // the settlement slot: in the right column of the buffer page, top left on the settlement page
        var settle = menu.slots.get(TradeTerminalMenu.SETTLE);
        settle.x = tab == 4 ? SETTLE_PAGE_X : TradeTerminalMenu.SETTLE_X;
        settle.y = tab == 4 ? SETTLE_PAGE_Y : TradeTerminalMenu.SETTLE_Y;
        super.render(g, mx, my, pt);
        if (menu.getCarried().isEmpty() && (hoveredSlot == null || !hoveredSlot.hasItem())) ui.tooltip();
    }

    private void header(GuiGraphics g, TerminalView v) {
        // 0.1.10.42: seven tabs; narrower padding when they do not leave 60 px for the owner line
        int pad = 10, gap = 2, sum = 0;
        for (int i = 0; i < TABS; i++) sum += font.width(Component.translatable(K + "tab." + i));
        if (4 + sum + TABS * (pad + gap) > W - 60) { pad = 6; gap = 1; }
        int x = 5;
        for (int i = 0; i < TABS; i++) {
            Component label = Component.translatable(K + "tab." + i);
            int w = font.width(label) + pad;
            final int t = i;
            ui.sound(mio_icif_sounds.UI_TAB).button(x, 5, w, 13, label, tab == i, true, () -> { tab = t; request(); });
            x += w + gap;
        }
        if (v != null) {
            String right = v.owner().isEmpty() ? Component.translatable(K + "no_owner").getString()
                : Component.translatable(K + "owner", v.owner()).getString();
            int colour = v.owner().isEmpty() ? PanelStyle.BAD : v.ownerOnline() ? PanelStyle.GOOD : PanelStyle.WARN;
            String help = Component.translatable(K + "owner_help", levelName(v.level()), PanelStyle.number(v.energy()),
                PanelStyle.number(v.maxEnergy())).getString();
            int room = W - x - 10;
            if (room >= 40 && font.width(right) <= room) {
                ui.right(right, W - 8, 8, colour);
            } else {
                // 0.1.10.42: a lamp in the owner's state when the name does not fit (before: the line was cut to a few letters)
                SiGuiTheme.led(g, leftPos + W - 14, topPos + 8, SiGuiTheme.ink(colour));
                help = right + " \u00b7 " + help;
            }
            ui.hover(x, 4, W - x - 4, 14, help);
        }
    }

    // ------------------------------------------------------------------ buffer page

    private void buffer(GuiGraphics g, TerminalView v) {
        boolean trade = TerminalRules.may(v.level(), TerminalRules.Action.SETTLE);
        boolean config = TerminalRules.may(v.level(), TerminalRules.Action.EDIT_ORDERS);
        ui.text(Component.translatable(K + "sell_buffer"), TradeTerminalMenu.SELL_X, 24, PanelStyle.ACCENT);
        ui.hover(TradeTerminalMenu.SELL_X, 22, 160, 10, Component.translatable(K + "sell_buffer_help").getString());
        for (int i = 0; i < TerminalRules.SELL_SLOTS; i++) ui.slot(TradeTerminalMenu.SELL_X + (i % 9) * 18, TradeTerminalMenu.SELL_Y + (i / 9) * 18);
        ui.text(Component.translatable(K + "output_buffer"), TradeTerminalMenu.SELL_X, TradeTerminalMenu.OUTPUT_Y - 10, PanelStyle.ACCENT);
        for (int i = 0; i < TerminalRules.OUTPUT_SLOTS; i++) ui.slot(TradeTerminalMenu.SELL_X + i * 18, TradeTerminalMenu.OUTPUT_Y);
        ui.text(Component.translatable("container.inventory"), TradeTerminalMenu.SELL_X, TradeTerminalMenu.INV_Y - 10, PanelStyle.DIM);
        ui.inventory(TradeTerminalMenu.SELL_X, TradeTerminalMenu.INV_Y, TradeTerminalMenu.HOTBAR_Y);

        // settlement column
        int x = COL_X, w = W - COL_X - 8;
        ui.text(Component.translatable(K + "settle"), x, 24, PanelStyle.ACCENT);
        ui.slot(TradeTerminalMenu.SETTLE_X, TradeTerminalMenu.SETTLE_Y);
        ExchangeView.SettleView st = v.settle();
        long now = 0, auc = 0, items = 0;
        for (ExchangeView.BoxLine l : st.lines()) { now += l.nowCoins(); auc += l.auctionCoins(); items += l.quantity(); }
        Component kind = Component.translatable("gui.mio_icif.exchange.settle.kind." + Math.max(0, Math.min(3, st.kind())));
        ui.line(kind.getString(), TradeTerminalMenu.SETTLE_X + 20, TradeTerminalMenu.SETTLE_Y + 4, W - TradeTerminalMenu.SETTLE_X - 28, PanelStyle.DIM);
        ui.hover(x, 22, w, 32, Component.translatable(K + "settle_help").getString());
        // 0.1.10.29: the instant column at the minimum (from the curves); the rows two to a line, so the column ends above the
        // terminal block (before, Unload at y 139 lay under Output mode at y 141)
        now = nowCoins(v, st);
        ui.screen(x - 3, 53, w + 5, 24);
        int y = 56;
        ui.line(Component.translatable(K + "settle_quote", PanelStyle.number(items), PanelStyle.number(now),
            PanelStyle.number(auc)).getString(), x, y, w, PanelStyle.TEXT);
        ui.hover(x, y - 1, w, 10, Component.translatable(K + "settle_quote_help").getString());
        y += 11;
        ui.line(Component.translatable(K + "settle_uu_coins", PanelStyle.number(st.uu()), PanelStyle.number(st.coins())).getString(), x, y, w, PanelStyle.DIM);
        y += 11;
        int half = (w - 2) / 2;
        sellButtons(x, y, half, trade);
        y += 14;
        minRow(x, y, w);
        y += 14;
        ui.button(x, y, half, 13, Component.translatable(K + "uu_in_short"), false, trade, () -> act(TerminalPackets.SETTLE_UU, 0, "", 0, 0, 0));
        ui.hover(x, y, half, 13, Component.translatable(K + "uu_in").getString());
        ui.button(x + half + 2, y, half, 13, Component.translatable(K + "coins_in_short"), false, trade && st.coins() > 0,
            () -> act(TerminalPackets.SETTLE_COINS, 0, "", 0, 0, 0));
        ui.hover(x + half + 2, y, half, 13, Component.translatable(K + "coins_in_help").getString());
        y += 14;
        ui.button(x, y, half, 13, Component.translatable(K + "load"), false, trade, () -> act(TerminalPackets.SETTLE_LOAD, 0, "", 0, 0, 0));
        ui.hover(x, y, half, 13, Component.translatable(K + "load_help").getString());
        ui.button(x + half + 2, y, half, 13, Component.translatable(K + "unload"), false, config, () -> act(TerminalPackets.SETTLE_UNLOAD, 0, "", 0, 0, 0));
        ui.hover(x + half + 2, y, half, 13, Component.translatable(K + "unload_help").getString());
        // the terminal itself
        y = TradeTerminalMenu.INV_Y - 4;
        ui.text(Component.translatable(K + "terminal"), x, y, PanelStyle.ACCENT);
        y += 11;
        ui.sound(mio_icif_sounds.UI_TOGGLE).button(x, y, w, 13, Component.translatable(K + (v.outputMode() ? "output_on" : "output_off")), v.outputMode(), config,
            () -> act(TerminalPackets.OUTPUT_MODE, 0, "", 0, 0, v.outputMode() ? 0 : 1));
        ui.hover(x, y, w, 13, Component.translatable(K + "output_help").getString());
        y += 15;
        ui.button(x, y, w, 13, Component.translatable(K + "run_now"), false, config, () -> act(TerminalPackets.RUN_NOW, 0, "", 0, 0, 0));
        y += 18;
        ui.screen(x - 3, y - 3, w + 5, 35);
        if (v.ownerCoins() >= 0) ui.line(Component.translatable(K + "owner_coins", PanelStyle.number(v.ownerCoins())).getString(), x, y, w, PanelStyle.TEXT);
        if (v.ownerCoins() >= 0) y += 11;
        ui.line(Component.translatable(K + "energy", PanelStyle.number(v.energy()), PanelStyle.number(v.maxEnergy())).getString(), x, y, w, v.energyOk() ? PanelStyle.DIM : PanelStyle.BAD);
        y += 11;
        ui.line(Component.translatable(K + "your_level", levelName(v.level())).getString(), x, y, w, PanelStyle.DIM);
    }

    // ------------------------------------------------------------------ orders page

    private void orders(GuiGraphics g, TerminalView v) {
        boolean config = TerminalRules.may(v.level(), TerminalRules.Action.EDIT_ORDERS);
        ui.text(Component.translatable(K + "orders", v.orders().size(), TerminalRules.MAX_ORDERS), 6, 24, PanelStyle.ACCENT);
        ui.hover(6, 22, 200, 10, Component.translatable(K + "orders_help").getString());
        ui.screen(5, 33, W - 10, 122);
        int y = 36;
        if (v.orders().isEmpty()) ui.text(Component.translatable(K + "no_orders"), 8, y, PanelStyle.DIM);
        for (int i = 0; i < v.orders().size(); i++) {
            TerminalView.OrderLine o = v.orders().get(i);
            ui.stripe(i, 6, y - 2, W - 12, 15);
            g.renderItem(new ItemStack(item(o.item())), leftPos + 6, topPos + y - 2);
            boolean buy = o.side() == 1;
            String what = buy
                ? Component.translatable(K + "order_buy", PanelStyle.number(o.amount()), PanelStyle.number(o.limit())).getString()
                : Component.translatable(o.mode() == 0 ? K + "order_sell_auction" : o.mode() == 2 ? K + "order_sell_scrap" : K + "order_sell_now",
                    PanelStyle.number(o.amount()), o.percent() ? o.limit() + "%" : PanelStyle.number(o.limit())).getString();
            ui.line(what, 26, y + 2, 128, o.enabled() ? PanelStyle.TEXT : PanelStyle.DIM);
            // 0.1.10.29: an instant sale order: its limit now and what the surplus of the sell buffer would sell for now
            String est = !buy && o.mode() > 0 ? " | " + Component.translatable(K + "order_estimate", PanelStyle.number(o.estLimit()),
                PanelStyle.number(o.estQuantity()), PanelStyle.number(o.estCoins())).getString() : "";
            ui.hover(4, y - 2, 150, 15, name(o.item()) + " - " + what + est);
            String status = o.status() < 0 ? "" : Component.translatable(K + "status." + o.status()).getString();
            int sc = o.status() == 0 ? PanelStyle.GOOD : o.status() == 1 || o.status() == 2 ? PanelStyle.DIM : PanelStyle.WARN;
            ui.line(status, 158, y + 2, 62, sc);
            if (o.status() >= 0) ui.hover(156, y - 2, 64, 15, Component.translatable(K + "status_help." + o.status()).getString());
            final int index = i;
            ui.button(222, y, 16, 12, Component.literal(o.enabled() ? "\u25CF" : "\u25CB"), o.enabled(), config,
                () -> act(TerminalPackets.ORDER_TOGGLE, index, "", 0, 0, 0));
            ui.sound(mio_icif_sounds.UI_SELECT).button(240, y, 18, 12, Component.translatable(K + "edit"), editing == index, config, () -> edit(v, index));
            ui.danger(260, y, 14, 12, "x", config, "order" + index, () -> {
                act(TerminalPackets.ORDER_REMOVE, index, "", 0, 0, 0);
                if (editing == index) editing = -1;
            });
            y += 15;
        }
        // editor
        int ey = 158;
        ui.text(Component.translatable(editing < 0 ? K + "new_order" : K + "edit_order", editing + 1), 6, ey, PanelStyle.ACCENT);
        ey += 11;
        ui.sound(mio_icif_sounds.UI_TOGGLE).button(6, ey, 40, 14, Component.translatable(K + (editBuy ? "buy" : "sell")), editBuy, config, () -> editBuy = !editBuy);
        ui.choice(48, ey, 56, 14, Component.translatable(K + (editMode == 2 ? "scrap" : editMode == 1 ? "instant" : "auction")).getString(), editMode > 0,
            config && !editBuy, by -> editMode = Math.floorMod(editMode + by, 3));
        ui.hover(48, ey, 56, 14, Component.translatable(K + "mode_help").getString());
        List<FutureCommodity> all = FutureCommodityManager.getCommodities();
        String id = all.isEmpty() ? "" : all.get(Math.floorMod(commodity, all.size())).getItemId();
        ui.sound(mio_icif_sounds.UI_PAGE).button(108, ey, 12, 14, Component.literal("<"), false, config && !all.isEmpty(), () -> commodity--);
        if (config && !all.isEmpty()) ui.wheel(108, ey - 2, 166, 18, by -> commodity += by);
        if (!id.isEmpty()) g.renderItem(new ItemStack(item(id)), leftPos + 123, topPos + ey - 1);
        ui.line(id.isEmpty() ? "-" : name(id), 142, ey + 3, 112, PanelStyle.TEXT);
        ui.hover(122, ey, 136, 14, Component.translatable(K + "item_help").getString());
        ui.sound(mio_icif_sounds.UI_PAGE).button(260, ey, 14, 14, Component.literal(">"), false, config && !all.isEmpty(), () -> commodity++);
        ey += 16;
        ui.text(Component.translatable(K + (editBuy ? "target" : "keep")), 6, ey + 2, PanelStyle.DIM);
        place(amountBox, 50, ey, 46);
        // 0.1.10.29: an instant sale's limit in coins or in percent of the bid without pressure (toggle)
        boolean pct = !editBuy && (editMode == 0 || editPercent);
        limitBox.setRange(editBuy ? 1 : 0, pct ? MinPrice.MAX_PERCENT : MAX_COINS);
        ui.line(Component.translatable(K + (editBuy ? "max_price" : editMode > 0 ? (editPercent ? "min_price_percent" : "min_price")
            : "min_percent")).getString(), 102, ey + 2, 50, PanelStyle.DIM);
        if (!editBuy && editMode > 0) {
            ui.sound(mio_icif_sounds.UI_TOGGLE).button(154, ey, 12, 13, Component.literal(editPercent ? "%" : "c"), editPercent, config, () -> editPercent = !editPercent);
            ui.hover(154, ey, 12, 13, Component.translatable("gui.mio_icif.exchange.percent_toggle_help").getString());
        }
        place(limitBox, 168, ey, 46);
        ui.sound(mio_icif_sounds.UI_TOGGLE).button(218, ey, 56, 13, Component.translatable(K + (editEnabled ? "enabled" : "disabled")), editEnabled, config,
            () -> editEnabled = !editEnabled);
        ey += 16;
        ui.button(6, ey, 80, 14, Component.translatable(K + "save"), false, config && !id.isEmpty(), () -> {
            int flags = (editBuy ? 1 : 0) | (editMode == 1 && !editBuy ? 2 : 0) | (editMode == 2 && !editBuy ? 8 : 0) | (editEnabled ? 4 : 0)
                | (editPercent && !editBuy && editMode > 0 ? 16 : 0);
            act(TerminalPackets.ORDER_SET, editing, id, num(amountBox, 0), num(limitBox, 0), flags);
            editing = -1;
        });
        ui.button(90, ey, 60, 14, Component.translatable(K + "new"), false, config, () -> editing = -1);
        if (v.ownerCoins() >= 0)
            ui.right(Component.translatable(K + "owner_coins", PanelStyle.number(v.ownerCoins())).getString(), W - 8, ey + 3, PanelStyle.DIM);
    }

    private void edit(TerminalView v, int index) {
        if (index >= v.orders().size()) return;
        TerminalView.OrderLine o = v.orders().get(index);
        editing = index;
        editBuy = o.side() == 1;
        editMode = Math.max(0, Math.min(2, o.mode()));
        editEnabled = o.enabled();
        editPercent = o.percent();
        amountBox.set(o.amount());
        limitBox.setRange(0, MAX_COINS);
        limitBox.set(o.limit());
        List<FutureCommodity> all = FutureCommodityManager.getCommodities();
        for (int i = 0; i < all.size(); i++) if (all.get(i).getItemId().equals(o.item())) commodity = i;
    }

    // ------------------------------------------------------------------ access page

    private void access(TerminalView v) {
        boolean owner = TerminalRules.may(v.level(), TerminalRules.Action.EDIT_ACCESS);
        ui.text(Component.translatable(K + "access", v.access().size(), TerminalRules.MAX_ACCESS), 6, 24, PanelStyle.ACCENT);
        ui.hover(6, 22, 200, 10, Component.translatable(K + "access_help").getString());
        ui.screen(5, 33, W - 10, 116);
        int y = 36;
        if (v.access().isEmpty()) ui.text(Component.translatable(K + "no_access"), 8, y, PanelStyle.DIM);
        for (int i = 0; i < v.access().size(); i++) {
            TerminalView.AccessLine a = v.access().get(i);
            int x = i < 8 ? 9 : 163, ry = y + (i % 8) * 14;
            ui.line(a.name(), x, ry + 2, 64, PanelStyle.TEXT);
            final String who = a.name();
            ui.choice(x + 68, ry, 46, 12, levelName(a.level()).getString(), false, owner, by -> act(TerminalPackets.ACCESS_SET, 0, who, level(a.level(), by), 0, 0));
            ui.danger(x + 116, ry, 14, 12, "x", owner, "access" + who, () -> act(TerminalPackets.ACCESS_SET, 0, who, 0, 0, 0));
        }
        int ey = 156;
        ui.text(Component.translatable(K + "add_player"), 6, ey + 2, PanelStyle.DIM);
        place(nameBox, 70, ey, 90);
        final int lv = newLevel;
        ui.choice(164, ey, 50, 13, levelName(lv).getString(), false, owner, by -> newLevel = level(lv, by));
        ui.button(218, ey, 56, 13, Component.translatable(K + "add"), false, owner && !nameBox.getValue().isBlank(), () -> {
            act(TerminalPackets.ACCESS_SET, 0, nameBox.getValue().trim(), lv, 0, 0);
            nameBox.setValue("");
        });
        ey += 18;
        ui.text(Component.translatable(K + "team_level"), 6, ey + 2, PanelStyle.DIM);
        final int team = v.teamLevel();
        ui.choice(164, ey, 50, 13, levelName(team).getString(), team > 0, owner,
            by -> act(TerminalPackets.TEAM_LEVEL, 0, "", Math.floorMod(team + by, TerminalRules.CONFIG + 1), 0, 0));
        ui.hover(6, ey, 156, 13, Component.translatable(K + "team_help").getString());
        ey += 18;
        ui.lines(Component.translatable(K + "levels_help"), 6, ey, W - 14, 10, H - 4, PanelStyle.DIM);
    }

    // ------------------------------------------------------------------ settlement page

    private void settlement(GuiGraphics g, TerminalView v) {
        boolean trade = TerminalRules.may(v.level(), TerminalRules.Action.SETTLE);
        ExchangeView.SettleView st = v.settle();
        ui.text(Component.translatable(K + "settle"), SETTLE_PAGE_X, 24, PanelStyle.ACCENT);
        ui.hover(SETTLE_PAGE_X, 22, 130, 10, Component.translatable("gui.mio_icif.exchange.settle.help").getString());
        ui.slot(SETTLE_PAGE_X, SETTLE_PAGE_Y);
        Component kind = Component.translatable("gui.mio_icif.exchange.settle.kind." + Math.max(0, Math.min(3, st.kind())));
        ui.line(kind.getString(), SETTLE_PAGE_X + 20, SETTLE_PAGE_Y + 4, 112, st.kind() == 0 ? PanelStyle.DIM : PanelStyle.TEXT);
        // the quote
        long now = nowCoins(v, st), auc = 0, items = 0;
        for (ExchangeView.BoxLine l : st.lines()) { auc += l.auctionCoins(); items += l.quantity(); }
        ui.screen(5, 53, 141, 24);
        int y = 56;
        ui.line(Component.translatable(K + "settle_quote", PanelStyle.number(items), PanelStyle.number(now),
            PanelStyle.number(auc)).getString(), 8, y, 136, PanelStyle.TEXT);
        ui.hover(8, y - 1, 136, 10, Component.translatable(K + "settle_quote_help").getString());
        y += 11;
        ui.line(Component.translatable(K + "settle_uu_coins", PanelStyle.number(st.uu()), PanelStyle.number(st.coins())).getString(), 8, y, 136, PanelStyle.DIM);
        y += 11;
        sellButtons(8, y, 67, trade);
        y += 14;
        minRow(8, y, 136);
        y += 14;
        ui.button(8, y, 67, 13, Component.translatable(K + "uu_in_short"), false, trade, () -> act(TerminalPackets.SETTLE_UU, 0, "", 0, 0, 0));
        ui.hover(8, y, 67, 13, Component.translatable(K + "uu_in").getString());
        ui.button(77, y, 67, 13, Component.translatable(K + "coins_in_short"), false, trade && st.coins() > 0,
            () -> act(TerminalPackets.SETTLE_COINS, 0, "", 0, 0, 0));
        ui.hover(77, y, 67, 13, Component.translatable(K + "coins_in_help").getString());
        // deliveries
        int x = 153, w = W - x - 8, ty = 24;
        ui.text(Component.translatable("gui.mio_icif.exchange.settle.targets"), x, ty, PanelStyle.ACCENT);
        ty += 12;
        ui.screen(x - 3, 33, w + 6, 87);
        if (st.targets().isEmpty()) ui.lines(Component.translatable("gui.mio_icif.exchange.settle.no_targets"), x, ty + 1, w, 10, 118, PanelStyle.DIM);
        else ty += 2;
        for (ExchangeView.SettleTarget t : st.targets()) {
            if (ty > 106) break;
            g.renderItem(new ItemStack(item(t.item())), leftPos + x, topPos + ty - 3);
            String label = Component.translatable("gui.mio_icif.exchange.settle." + (t.type() == 0 ? "target_bounty" : "target_commission"),
                name(t.item()), PanelStyle.number(t.count())).getString();
            ui.line(label, x + 18, ty + 1, w - 66, PanelStyle.TEXT);
            ui.hover(x, ty - 3, w - 46, 14, label);
            final long id = t.id();
            final int count = (int) Math.min(Integer.MAX_VALUE, t.count());
            final boolean bounty = t.type() == 0;
            ui.button(x + w - 44, ty - 2, 44, 12, Component.translatable("gui.mio_icif.exchange.deliver"), false, trade,
                () -> act(bounty ? TerminalPackets.SETTLE_BOUNTY : TerminalPackets.SETTLE_COMMISSION, count, "", id, 0, 0));
            ty += 14;
        }
        // buying into the container: beside the inventory (0.1.11.398: before, on top of the UU-matter buttons)
        x = COL_X;
        w = W - COL_X - 8;
        int by = TradeTerminalMenu.INV_Y - 10;
        List<FutureCommodity> all = FutureCommodityManager.getCommodities();
        String id = all.isEmpty() ? "" : all.get(Math.floorMod(buyCommodity, all.size())).getItemId();
        ui.text(Component.translatable(K + "buy_into"), x, by, PanelStyle.ACCENT);
        by += 14;
        ui.sound(mio_icif_sounds.UI_PAGE).button(x, by, 12, 13, Component.literal("<"), false, !all.isEmpty(), () -> buyCommodity--);
        if (!all.isEmpty()) ui.wheel(x, by - 2, w, 17, step -> buyCommodity += step);
        if (!id.isEmpty()) g.renderItem(new ItemStack(item(id)), leftPos + x + 15, topPos + by - 2);
        ui.line(id.isEmpty() ? "-" : name(id), x + 34, by + 3, w - 34 - 15, PanelStyle.TEXT);
        ui.hover(x + 14, by - 2, w - 28, 16, (id.isEmpty() ? "-" : name(id)) + " - " + Component.translatable(K + "item_help").getString());
        ui.sound(mio_icif_sounds.UI_PAGE).button(x + w - 12, by, 12, 13, Component.literal(">"), false, !all.isEmpty(), () -> buyCommodity++);
        by += 19;
        place(buyQty, x, by, 56);
        ui.hover(x, by, 56, 13, Component.translatable(K + "buy_qty").getString());
        place(buyLimit, x + 60, by, w - 60);
        ui.hover(x + 60, by, w - 60, 13, Component.translatable("gui.mio_icif.exchange.settle.limit_help").getString());
        by += 17;
        ui.button(x, by, w, 14, Component.translatable("gui.mio_icif.exchange.settle.buy_go"), false, trade && !id.isEmpty(),
            () -> act(TerminalPackets.SETTLE_BUY, (int) Math.max(1, Math.min(100_000, num(buyQty, 1))), id, num(buyLimit, 0), 0, 0));
        ui.hover(x, by, w, 14, Component.translatable(K + "buy_into_help").getString());
        ui.text(Component.translatable("container.inventory"), TradeTerminalMenu.SELL_X, TradeTerminalMenu.INV_Y - 10, PanelStyle.DIM);
        ui.inventory(TradeTerminalMenu.SELL_X, TradeTerminalMenu.INV_Y, TradeTerminalMenu.HOTBAR_Y);
    }

    /** 0.1.10.29: sell now and into the auction at the minimum of {@link #minRow} (two buttons of width {@code half}). */
    private void sellButtons(int x, int y, int half, boolean trade) {
        long value = num(minBox, 0);
        long coins = minCoins ? value : 0, percent = minCoins ? 0 : Math.min(MinPrice.MAX_PERCENT, value);
        ui.button(x, y, half, 13, Component.translatable(K + "sell_now"), false, trade,
            () -> act(TerminalPackets.SETTLE_SELL, 0, "", percent, coins, scrapRest ? 2 : 0));
        ui.button(x + half + 2, y, half, 13, Component.translatable(K + "sell_auction"), false, trade,
            () -> act(TerminalPackets.SETTLE_SELL, 0, "", percent, coins, 1));
    }

    /** 0.1.10.29: the minimum of the settlement sale: the scrap toggle, the unit toggle (coins / percent) and the box. */
    private void minRow(int x, int y, int w) {
        int boxW = 40, boxX = x + w - boxW, toggleX = boxX - 2 - 12;
        scrapToggle(x, y, toggleX - 2 - x);
        ui.sound(mio_icif_sounds.UI_TOGGLE).button(toggleX, y, 12, 13, Component.literal(minCoins ? "c" : "%"), minCoins, true, () -> {
            minCoins = !minCoins;
            minBox.setRange(0, minCoins ? MAX_COINS : MinPrice.MAX_PERCENT);
            minBox.set(0);
        });
        ui.hover(toggleX, y, 12, 13, Component.translatable("gui.mio_icif.exchange.box.min_toggle_help").getString());
        place(minBox, boxX, y, boxW);
        ui.hover(boxX, y, boxW, 13, Component.translatable(minCoins ? "gui.mio_icif.exchange.box.min_coins" : "gui.mio_icif.exchange.box.min").getString()
            + " - " + Component.translatable("gui.mio_icif.exchange.box.min_help").getString());
    }

    /** 0.1.10.29: the coins of an instant sale of the container at the minimum (the curves of the view; the server's quote without one). */
    private long nowCoins(TerminalView v, ExchangeView.SettleView st) {
        long value = num(minBox, 0), total = 0;
        for (ExchangeView.BoxLine l : st.lines()) {
            ExchangeView.CurveLine c = ExchangeView.CurveLine.find(v.curves(), l.id());
            if (c == null) { total += l.nowCoins(); continue; }
            long limit = minCoins ? Math.max(1, value) : MinPrice.limit(c.unit(), true, Math.min(MinPrice.MAX_PERCENT, value));
            total += MinPrice.quote(c.curve(), c.mine(), c.pressure(), limit, l.quantity(), Long.MAX_VALUE).coins();
        }
        return total;
    }

    /** 0.1.10.28 (X4): the scrap sink toggle of the settlement sale. */
    private void scrapToggle(int x, int y, int w) {
        ui.sound(mio_icif_sounds.UI_TOGGLE).button(x, y, w, 13, Component.translatable("gui.mio_icif.exchange." + (scrapRest ? "scrap_on" : "scrap_off")), scrapRest, true,
            () -> scrapRest = !scrapRest);
        ui.hover(x, y, w, 13, Component.translatable("gui.mio_icif.exchange.scrap_help").getString());
    }

    // ------------------------------------------------------------------ ranking page (0.1.10.42)

    /** The wealth ranking of the server (the exchange panel's ranking): categories, top ten, own place, own assets, the name switch. */
    private void ranking(TerminalView v) {
        RankingView r = v.ranking();
        int cat = Math.max(0, Math.min(WealthRules.CATEGORIES - 1, rankingCategory));
        boolean ready = r.category() == cat;
        int lw = COL_X - 18;
        ui.text(Component.translatable(EX + "ranking.title"), 8, 24, PanelStyle.ACCENT);
        // the categories in two rows of two (one row of four cuts the labels at this width)
        int bw = (lw - 3) / 2;
        for (int i = 0; i < WealthRules.CATEGORIES; i++) {
            final int k = i;
            int bx = 8 + (i % 2) * (bw + 3), by = 34 + (i / 2) * 14;
            ui.sound(mio_icif_sounds.UI_TAB).button(bx, by, bw, 12, Component.translatable(EX + "ranking.category." + i), cat == i, true,
                () -> { rankingCategory = k; request(); });
            ui.hover(bx, by, bw, 12, Component.translatable(EX + "ranking.help." + i).getString());
        }
        int y = 65, footer = H - 31;
        ui.screen(5, 62, lw + 6, footer - 61);
        if (!ready) {
            ui.text(Component.translatable(EX + "loading"), 8, y, PanelStyle.DIM);
        } else if (!r.enabled()) {
            ui.lines(Component.translatable(EX + "ranking.off"), 8, y, lw, 10, footer, PanelStyle.DIM);
        } else if (r.top().isEmpty()) {
            ui.text(Component.translatable(EX + "ranking.empty"), 8, y, PanelStyle.DIM);
        } else {
            for (RankingView.Entry e : r.top()) {
                if (y + 8 > footer) break;
                int colour = e.me() ? PanelStyle.ACCENT : PanelStyle.TEXT;
                ui.text("#" + e.rank(), 8, y, colour);
                String value = PanelStyle.number(e.value());
                if (font.width(value) > lw / 2) value = Quantity.compact(e.value());
                int vw = font.width(value);
                ui.right(value, 8 + lw, y, colour);
                String name = e.name().isEmpty() ? Component.translatable(EX + "ranking.anonymous").getString() : e.name();
                ui.line(name, 34, y, Math.max(0, lw - 26 - vw - 6), colour);
                y += 10;
            }
        }
        if (ready && r.enabled()) {
            String mine = r.myRank() > 0
                ? Component.translatable(EX + "ranking.mine", r.myRank(), r.players(), PanelStyle.number(r.myValue())).getString()
                : Component.translatable(EX + "ranking.unranked", r.players()).getString();
            String shown = mine;
            if (font.width(mine) > lw && r.myRank() > 0)   // the own value in the short form, the full line in the tooltip
                shown = Component.translatable(EX + "ranking.mine", r.myRank(), r.players(),
                    Quantity.compact(r.myValue())).getString();
            if (font.width(shown) > lw && r.myRank() > 0)   // only the place (the value is in the assets column)
                shown = Component.translatable(EX + "ranking.mine_place", r.myRank(), r.players()).getString();
            ui.line(shown, 8, H - 26, lw, PanelStyle.ACCENT);
            if (!shown.equals(mine) || font.width(mine) > lw) ui.hover(8, H - 27, lw, 10, mine);
        }
        String note = Component.translatable(EX + "ranking.note").getString();
        ui.line(note, 8, H - 14, lw, PanelStyle.DIM);
        if (font.width(note) > lw) ui.hover(8, H - 15, lw, 10, note);

        int x = COL_X, w = W - COL_X - 8;
        ui.text(Component.translatable(EX + "ranking.assets"), x, 24, PanelStyle.ACCENT);
        ui.screen(x - 3, 33, w + 6, H - 24 - 3 - 33);
        if (!ready || !r.enabled()) return;
        y = 36;
        if (cat == WealthRules.TOTAL && r.parts().size() == WealthRules.PARTS) {
            for (int i = 0; i < WealthRules.PARTS; i++) {
                partRow(x, y, w, Component.translatable(EX + "ranking.part." + i).getString(), r.parts().get(i), PanelStyle.TEXT);
                ui.hover(x, y - 1, w, 10, Component.translatable(EX + "ranking.part_help." + i).getString());
                y += 10;
            }
            partRow(x, y + 2, w, Component.translatable(EX + "ranking.part_total").getString(), r.myValue(), PanelStyle.ACCENT);
            y += 16;
        } else {
            partRow(x, y, w, Component.translatable(EX + "ranking.category." + cat).getString(), r.myValue(), PanelStyle.ACCENT);
            y += 14;
        }
        int hideY = H - 24;
        ui.lines(Component.translatable(EX + "ranking.help." + cat), x, y, w, 9, hideY - 4, PanelStyle.DIM);
        boolean hidden = r.hidden();
        ui.button(x, hideY, w, 14, Component.translatable(EX + (hidden ? "ranking.hidden_on" : "ranking.hidden_off")), hidden, true,
            () -> act(TerminalPackets.RANKING_HIDE, 0, "", 0, 0, hidden ? 0 : 1));
        ui.hover(x, hideY, w, 14, Component.translatable(EX + "ranking.hide_help").getString());
    }

    /** A label (dim, cut) and its number (right-aligned; compact when the full number takes more than half the row). */
    private void partRow(int x, int y, int w, String label, long value, int colour) {
        String val = PanelStyle.number(value);
        if (font.width(val) > w / 2) val = Quantity.compact(value);
        int vw = font.width(val);
        ui.right(val, x + w, y, colour);
        ui.line(label, x, y, Math.max(0, w - vw - 4), PanelStyle.DIM);
    }

    private void cards(TerminalView v) {
        boolean owner = v.level() == TerminalRules.OWNER;
        ui.text(Component.translatable(K + "cards", v.cards().size(), IdCardRules.MAX_DELEGATES), 6, 24, PanelStyle.ACCENT);
        ui.hover(6, 22, 200, 10, Component.translatable(K + "cards_help").getString());
        if (!owner) {
            ui.lines(Component.translatable(K + "cards_owner_only"), 6, 40, W - 14, 10, H - 6, PanelStyle.DIM);
            return;
        }
        if (!v.cards().isEmpty()) ui.danger(W - 8 - 80, 21, 80, 13, Component.translatable(K + "revoke_all").getString(), true, "revoke_all",
            () -> act(TerminalPackets.REVOKE_ALL_CARDS, 0, "", 0, 0, 0));
        // the form: player, level, days, write
        int fy = 38;
        ui.text(Component.translatable(K + "add_player"), 6, fy + 2, PanelStyle.DIM);
        place(nameBox, 60, fy, 90);
        final int lv = cardLevel;
        ui.choice(154, fy, 50, 13, levelName(lv).getString(), false, true, by -> cardLevel = level(lv, by));
        ui.text(Component.translatable(K + "card_days"), 208, fy + 2, PanelStyle.DIM);
        place(cardDays, 240, fy, 22);
        ui.button(266, fy, W - 8 - 266, 13, Component.translatable(K + "card_write"), false, !nameBox.getValue().isBlank(), () -> {
            act(TerminalPackets.ISSUE_CARD, 0, nameBox.getValue().trim(), lv, Math.max(1, Math.min(30, num(cardDays, 7))), 0);
            nameBox.setValue("");
        });
        ui.hover(266, fy, W - 8 - 266, 13, Component.translatable(K + "card_write_help").getString());
        int y = fy + 20;
        ui.screen(5, y - 4, W - 10, H - 28 - y + 4);
        if (v.cards().isEmpty()) ui.text(Component.translatable(K + "no_cards"), 8, y, PanelStyle.DIM);
        for (CardView.CardLine c : v.cards()) {
            if (y + 13 > H - 28) break;
            String line = Component.translatable(K + "card_line", c.holder(), levelName(c.level()), c.expiry() + 1, Math.max(0, c.expiry() - v.day() + 1),
                c.serial()).getString();
            ui.line(line, 8, y + 2, W - 72, PanelStyle.TEXT);
            final long serial = c.serial();
            ui.button(W - 9 - 56, y, 56, 12, Component.translatable(K + "revoke"), false, true,
                () -> act(TerminalPackets.REVOKE_CARD, 0, "", serial, 0, 0));
            y += 14;
        }
        ui.lines(Component.translatable(K + "cards_foot"), 6, H - 24, W - 14, 10, H - 4, PanelStyle.DIM);
    }

    // ------------------------------------------------------------------ log page

    private void log(GuiGraphics g, TerminalView v) {
        ui.text(Component.translatable(K + "log"), 6, 24, PanelStyle.ACCENT);
        ui.screen(5, 33, W - 10, H - 40);
        int y = 38;
        if (v.log().isEmpty()) ui.text(Component.translatable(K + "no_log"), 8, y, PanelStyle.DIM);
        for (TerminalView.LogLine l : v.log()) {
            if (y > H - 19) break;
            String key = l.kind() == TerminalOrders.LOG_SOLD ? "log_sold" : l.kind() == TerminalOrders.LOG_AUCTION ? "log_auction"
                : l.kind() == TerminalOrders.LOG_SCRAP ? "log_scrap" : "log_bought";
            String line = Component.translatable(K + key, l.day() + 1, PanelStyle.number(l.quantity()), name(l.item()), PanelStyle.number(l.coins())).getString();
            g.renderItem(new ItemStack(item(l.item())), leftPos + 6, topPos + y - 4);
            ui.line(line, 26, y, W - 32, l.kind() == TerminalOrders.LOG_BOUGHT ? PanelStyle.WARN : PanelStyle.TEXT);
            y += 13;
        }
    }
}
