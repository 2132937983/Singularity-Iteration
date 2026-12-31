// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Recall;
import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.Locale;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelStyle;
import com.miophas.singularity_iteration.common.exchange.CardClientState;
import com.miophas.singularity_iteration.common.exchange.CardPackets;
import com.miophas.singularity_iteration.common.exchange.CardView;
import com.miophas.singularity_iteration.common.exchange.UuBoard;
import com.miophas.singularity_iteration.common.item.normal.IdCardItem;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 0.1.10.28 (X4): the account screen of a personal ID card, opened by using the card anywhere. Two pages: <b>Account</b>
 * (mailbox, allowance left, the stabiliser's factor, resting orders and auction orders with cancel; refunds go to the
 * mailbox) and <b>Cards</b> (the delegate cards the holder issued, revoke one or all). The server checks the card on every
 * request and action.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class IdCardScreen extends Screen implements Pointer.Host {
    private static final String K = "gui.mio_icif.card.";
    private static final int W = 300, H = 210;

    private final ShellUi ui = new ShellUi();
    private int tab = Recall.number("card.page", 0), timer, scroll;

    public IdCardScreen() {
        super(Component.translatable(K + "title"));
    }

    /** Installs the hook of the card item (client setup). */
    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class Hook {
        @SubscribeEvent
        static void setup(FMLClientSetupEvent event) {
            IdCardItem.OPEN_ACCOUNT = () -> Minecraft.getInstance().setScreen(new IdCardScreen());
        }
    }

    @Override
    protected void init() {
        super.init();
        PacketDistributor.sendToServer(new CardPackets.Request());
    }

    @Override
    public void tick() {
        if (++timer >= 20) { timer = 0; PacketDistributor.sendToServer(new CardPackets.Request()); }
    }

    @Override
    public void removed() {
        super.removed();
        Recall.keep("card.page", tab);
        CardClientState.clear();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return Fields.plainKey(this, key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    private void act(int kind, long a) {
        PacketDistributor.sendToServer(new CardPackets.CAction(kind, a));
        ui.answered();
    }

    @Override
    public void spots(Pointer.Spots out) {
        ui.spots(out.widgets(this));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return ui.clicked(mx, my, button) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, scroll - (int) Math.signum(sy));
        return true;
    }

    private static Item item(String id) {
        if (UuBoard.is(id)) return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "uumatter_bucket"));
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null || !BuiltInRegistries.ITEM.containsKey(rl) ? Items.BARRIER : BuiltInRegistries.ITEM.get(rl);
    }

    private static String name(String id) {
        return UuBoard.is(id) ? Component.translatable("gui.mio_icif.exchange.uu_board").getString() : new ItemStack(item(id)).getHoverName().getString();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int left = (width - W) / 2, top = (height - H) / 2;
        ui.begin(g, left, top, mx, my);
        ui.shell(W, H);
        g.drawString(font, title, left + 8, top + 7, VanillaFrame.TITLE, false);
        int tx = 14 + font.width(title);
        for (int i = 0; i < 2; i++) {
            Component label = Component.translatable(K + "tab." + i);
            int w = font.width(label) + 10;
            final int t = i;
            ui.sound(mio_icif_sounds.UI_TAB).button(tx, 5, w, 13, label, tab == i, true, () -> { tab = t; scroll = 0; });
            tx += w + 2;
        }
        ui.screen(5, 21, W - 10, H - 21 - 17);
        CardView v = CardClientState.view();
        if (v == null) {
            Component loading = Component.translatable(K + "loading");
            ui.text(loading, (W - font.width(loading)) / 2, H / 2, PanelStyle.DIM);
        } else {
            ui.right(v.holder(), W - 8, 7, PanelStyle.TEXT);
            if (tab == 0) account(g, v, left, top); else cards(v);
        }
        ui.tooltip();
    }

    private void account(GuiGraphics g, CardView v, int left, int top) {
        int y = 26;
        ui.line(Component.translatable(K + "mail", PanelStyle.number(v.mailCoins()), PanelStyle.number(v.mailUu()), PanelStyle.number(v.mailItems())).getString(),
            9, y, W - 18, PanelStyle.TEXT);
        y += 11;
        String allowance = v.allowance() < 0 ? Component.translatable("gui.mio_icif.exchange.box.unlimited").getString() : PanelStyle.number(v.allowance());
        ui.text(Component.translatable(K + "allowance", allowance), 9, y, PanelStyle.DIM);
        if (v.factor() < 1) ui.right(Component.translatable(K + "factor", Quantity.percent(v.factor())).getString(), W - 9, y, PanelStyle.WARN);
        y += 13;
        ui.text(Component.translatable(K + "orders"), 9, y, PanelStyle.ACCENT);
        y += 12;
        int max = (H - 19 - y) / 13;
        List<Object> lines = new ArrayList<>(v.orders());
        lines.addAll(v.auctions());
        if (lines.isEmpty()) ui.text(Component.translatable(K + "none"), 11, y, PanelStyle.DIM);
        scroll = Math.min(scroll, Math.max(0, lines.size() - max));
        for (int i = scroll; i < lines.size() && i - scroll < max; i++) {
            Object o = lines.get(i);
            int ry = y + (i - scroll) * 13;
            String text, id;
            int kind;
            long key;
            if (o instanceof CardView.OrderLine l) {
                id = l.commodity();
                text = Component.translatable(K + (l.buy() ? "order_buy" : "order_sell"), name(id), PanelStyle.number(l.remaining()),
                    PanelStyle.number(l.price())).getString();
                kind = CardPackets.CANCEL_ORDER;
                key = l.id();
            } else {
                CardView.AuctionLine a = (CardView.AuctionLine) o;
                id = a.item();
                text = Component.translatable(K + "auction", name(id), PanelStyle.number(a.quantity()), a.minPercent()).getString();
                kind = CardPackets.CANCEL_AUCTION;
                key = a.id();
            }
            g.renderItem(new ItemStack(item(id)), left + 8, top + ry - 4);
            ui.line(text, 28, ry, W - 94, PanelStyle.TEXT);
            ui.button(W - 61, ry - 2, 52, 12, Component.translatable(K + "cancel"), false, true, () -> act(kind, key));
        }
        ui.line(Component.translatable(K + "remote_help").getString(), 8, H - 13, W - 16, PanelStyle.DIM);
    }

    private void cards(CardView v) {
        int y = 27;
        ui.text(Component.translatable(K + "issued", v.cards().size()), 9, y, PanelStyle.ACCENT);
        if (!v.cards().isEmpty()) ui.danger(W - 89, y - 3, 80, 13, Component.translatable(K + "revoke_all").getString(), true, "revoke_all", () -> act(CardPackets.REVOKE_ALL, 0));
        y += 15;
        if (v.cards().isEmpty()) ui.text(Component.translatable(K + "no_cards"), 11, y, PanelStyle.DIM);
        int max = (H - 19 - y) / 13;
        scroll = Math.min(scroll, Math.max(0, v.cards().size() - max));
        for (int i = scroll; i < v.cards().size() && i - scroll < max; i++) {
            CardView.CardLine c = v.cards().get(i);
            int ry = y + (i - scroll) * 13;
            ui.line(Component.translatable(K + "card_line", c.holder(), Component.translatable("gui.mio_icif.terminal.level." + Math.max(0, Math.min(4, c.level()))),
                c.expiry() + 1, Math.max(0, c.expiry() - v.day() + 1), c.serial()).getString(), 9, ry, W - 74, PanelStyle.TEXT);
            ui.danger(W - 61, ry - 2, 52, 12, Component.translatable(K + "revoke").getString(), true, c.serial(), () -> act(CardPackets.REVOKE, c.serial()));
        }
        ui.line(Component.translatable(K + "cards_help").getString(), 8, H - 13, W - 16, PanelStyle.DIM);
    }
}
