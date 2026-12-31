// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.panel;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelCanvas.Box;
import com.miophas.singularity_iteration.common.exchange.BondFundView;
import com.miophas.singularity_iteration.common.exchange.BondRules;
import com.miophas.singularity_iteration.common.exchange.CommissionHours;
import com.miophas.singularity_iteration.common.exchange.CommissionLots;
import com.miophas.singularity_iteration.common.exchange.ExchangePackets;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.ExchangeView;
import com.miophas.singularity_iteration.common.exchange.FundRules;
import com.miophas.singularity_iteration.common.exchange.FuturesLimits;
import com.miophas.singularity_iteration.common.exchange.ItemMatch;
import com.miophas.singularity_iteration.common.exchange.MinPrice;
import com.miophas.singularity_iteration.common.exchange.RankingView;
import com.miophas.singularity_iteration.common.exchange.ShopRules;
import com.miophas.singularity_iteration.common.exchange.UuBoard;
import com.miophas.singularity_iteration.common.exchange.WealthRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * 0.1.10.33: the pages of the exchange panel of the futures machine (eight tabs), drawn through a {@link PanelCanvas}
 * without Minecraft types: the screen ({@code mio_icif_gui_future_elc}) draws them with the game, the offline layout
 * harness with the vanilla font's advances, so the harness checks exactly what the game draws.
 *
 * <p>Layout rules (bug 1 of 0.1.10.32: 19 places where text overlapped, a button left the screen or a list ran into the rows
 * below it):
 * <ul>
 *   <li>The account line moved from the header into a status bar at the bottom ({@link #STATUS}); the tabs fall back to short
 *       labels, then to short labels without the title, then to scrolling with arrows.</li>
 *   <li>A label and its value share a row: the value keeps its width, the label is cut to the rest ({@link #labelValue}).</li>
 *   <li>Lists stop above the fixed rows at the bottom of their panel and say how many more there are ({@link #more}).</li>
 *   <li>Heights come from what must fit: the ticket first, the order book gets the rest; the quotes first, the chart the rest.</li>
 *   <li>Narrow screens: the quotes take the whole width (the last trades are not shown), the futures positions go under the
 *       contracts, the bounty side panel becomes a tooltip of the board title.</li>
 * </ul>
 */
public final class FuturePanel {
    public static final int TABS = 8, ROW = 20, TOP = 26;
    /** The status bar at the bottom (the account line, before 0.1.10.33 in the header). */
    public static final int STATUS = 11;
    static final String K = "gui.mio_icif.exchange.";
    static final long MAX_COINS = 999_999_999L;

    private PanelCanvas c;
    private int W, H;

    // state of the panel (kept while the screen is open; a resize keeps it)
    public int tab;
    public String selected = "";
    public boolean prefilled;
    int listScroll, boardScroll, bountyScroll, positionScroll, pickScroll, tabScroll;
    public boolean buySide = true, resting;
    /** Commission form: the asked item and the reward item ("" = none picked), reward kind, which one the picker sets. */
    public String target = "", rewardItem = "";
    public int rewardKind, pickMode;
    /** 0.1.10.29: the minimum of the sell and settlement pages is in coins (else percent of the bid without pressure). */
    public boolean minCoins;
    /** 0.1.10.29: the ticket's limit of a sale is a percent of the bid without pressure. */
    public boolean pricePercent;
    /** 0.1.10.28 (X4): the scrap sink of the instant sales (sell page, settlement page). */
    public boolean scrapRest;
    /** 0.1.10.33: the first entry shown of the lists that scroll with the wheel (orders, mail, stock, auctions, quotes, targets). */
    final Map<String, Integer> scrolls = new HashMap<>();
    /** 0.1.10.35: the commissions tab shows the commission board (0), the shops (1) or the own shop (2). */
    public int shopPage;
    /** 0.1.10.35: the open shop (owner UUID; "" = the list) and the item the list is filtered by ("" = all shops). */
    public String shopOpen = "", shopFilter = "";
    /** 0.1.10.35: the offer form: kind (0 exchange, 1 sell, 2 buy), the goods and the cost item ("" = none picked). */
    public int shopKind = 1;
    public String shopGoods = "", shopCost = "";
    /** 0.1.10.35: the trades of an open shop take the cost from the container in the settlement slot (else the inventory). */
    public boolean shopFromSettle;
    /** 0.1.10.35: the hours box got the server's default and range (once per screen; then it keeps what the player typed). */
    boolean hoursFromServer;
    /**
     * 0.1.10.42: the treasury tab shows the treasury (0) or the wealth ranking (1); the category of the ranking. 0.1.10.43: the
     * treasury bonds (2) and the treasury fund (3); the switch shows them in the order treasury, bonds, fund, ranking.
     */
    public int treasuryPage, rankingCategory;
    /** 0.1.10.43: the term of a bond purchase ({@link BondRules#TERMS} index). */
    public int bondTerm;
    static final int[] TREASURY_ORDER = {0, 2, 3, 1};

    // ------------------------------------------------------------------ common pieces

    String tr(String key, Object... args) { return c.tr(K + key, args); }

    static String n(long v) { return PanelStyle.number(v); }

    int bottom() { return H - 6 - STATUS + 3; }

    int leftW() { return Math.max(110, Math.min(170, W / 4)); }

    int rightW() { return Math.max(140, Math.min(190, W * 3 / 10)); }

    String name(String id) {
        if (UuBoard.is(id)) return tr("uu_board");
        return c.itemName(id);
    }

    String unit(int currency) { return tr(currency == 1 ? "uu" : "coins"); }

    /** 0.1.10.36: " | Also accepts: #c:ingots/copper" for a bounty need (its table tag, or the item's material tags); "" without. */
    String accepts(ExchangeView.NeedLine nl) {
        List<String> tags = new ArrayList<>();
        if (!nl.tag().isEmpty()) tags.add(nl.tag().startsWith("#") ? nl.tag() : "#" + nl.tag());
        else {
            var id = ResourceLocation.tryParse(nl.item());
            var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item != null) for (var t : ItemMatch.materialTags(item)) tags.add("#" + t.location());
        }
        return tags.isEmpty() ? "" : " | " + tr("bounty_accepts", String.join(", ", tags));
    }

    /** Text fitted to {@code w} ({@link #fitText}); the whole text as tooltip when it changed. Returns the width drawn. */
    int text(String s, int x, int y, int w, int colour) {
        String fit = fitText(s, w);
        if (!fit.isEmpty()) c.text(fit, x, y, colour);
        if (!fit.equals(s) && w > 0) c.hover(x, y - 1, Math.max(1, c.width(fit)), 10, s);
        return c.width(fit);
    }

    static final Pattern NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{3})+(?![\\d.])|(?<![\\d.,])\\d{5,}(?![\\d.,])");

    /** 0.1.10.33: the numbers of a text with thousands separators (or of five digits and more) in compact form (1.73M). */
    static String compactNumbers(String s) {
        Matcher m = NUMBER.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String digits = m.group().replace(",", "");
            String r = digits.length() > 18 ? m.group() : Quantity.compact(Long.parseLong(digits));
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    static boolean numeric(char ch) { return Character.isDigit(ch) || ch == ',' || ch == '.'; }

    /**
     * 0.1.10.33: {@code s} within {@code w}: as it is when it fits; else with compact numbers; else the longest start of that
     * which does not end inside a number (before, "1,234,567" could read "1,2"). The harness hears of every change.
     */
    String fitText(String s, int w) {
        if (c.width(s) <= w) return s;
        String from = compactNumbers(s);
        String f = from;
        if (w <= 0) f = "";
        else if (c.width(from) > w) {
            f = c.fit(from, w);
            int at = f.length();
            if (at > 0 && at < from.length() && numeric(from.charAt(at - 1)) && (numeric(from.charAt(at)) || "kMGTPE%u".indexOf(from.charAt(at)) >= 0)) {
                int k = at;
                while (k > 0 && (numeric(from.charAt(k - 1)) || "/+-".indexOf(from.charAt(k - 1)) >= 0)) k--;
                f = from.substring(0, k).stripTrailing();
            }
        }
        c.cut(s, from, f);
        return f;
    }

    /** A button label that fits the button (the canvas cuts nothing then). */
    String label(String s, int w) { return c.width(s) > w - 4 ? fitText(s, w - 6) : s; }

    void right(String s, int right, int y, int colour) { c.text(s, right - c.width(s), y, colour); }

    /**
     * 0.1.10.33: a text with numbers that must not be cut: drawn with full numbers when it fits, else with compact numbers
     * (1.73M), else cut (the tooltip has the full text). {@code make} builds the text with the given number format.
     */
    int textNum(Function<LongFunction<String>, String> make, int x, int y, int w, int colour) {
        String full = make.apply(PanelStyle::number);
        if (c.width(full) <= w) { c.text(full, x, y, colour); return c.width(full); }
        String compact = make.apply(Quantity::compact);
        int drawn = text(compact, x, y, w, colour);
        c.hover(x, y - 1, Math.max(1, drawn), 10, full);
        return drawn;
    }

    /** 0.1.10.33: a number right-aligned at {@code right} in at most {@code w}: full, else compact. Returns its width. */
    int rightNum(String prefix, long value, int right, int y, int w, int colour) {
        String s = fitText(prefix + n(value), w);
        right(s, right, y, colour);
        return c.width(s);
    }

    /** A label and its value in a row of width {@code w}: the value at the right keeps its width, the label gets the rest. */
    void labelValue(int x, int y, int w, String label, String value, int colour) {
        String val = fitText(value, w);
        int vw = c.width(val);
        right(val, x + w, y, colour);
        int lw = w - vw - 4;
        String fit = lw <= 0 ? "" : fitText(label, lw);
        if (!fit.isEmpty()) c.text(fit, x, y, PanelStyle.DIM);
        if (fit.length() < label.length()) c.hover(x, y - 1, w, 10, label + ": " + value);
    }

    /** "+N more" in a row (a list that does not fit; the wheel scrolls it). */
    void more(int x, int y, int w, int hidden) {
        if (hidden <= 0) return;
        int drawn = text(tr("more", hidden), x, y, w, PanelStyle.DIM);
        c.hover(x, y - 1, Math.max(1, drawn), 10, tr("more_help"));
    }

    /** 0.1.10.33: the first entry shown of the list {@code key} of {@code size} entries; the wheel over the area scrolls it. */
    int first(String key, int size, int x, int y, int w, int h) {
        int s = Math.max(0, Math.min(scrolls.getOrDefault(key, 0), size - 1));
        scrolls.put(key, s);
        c.wheel(x, y, w, h, d -> scrolls.merge(key, d, Integer::sum));
        return s;
    }

    void button(int x, int y, int w, int h, String label, boolean on, Runnable click) {
        String l = label(label, w);
        c.button(x, y, w, h, l, on, true, click);
        if (!l.equals(label)) c.hover(x, y, w, h, label);
    }

    void button(int x, int y, int w, int h, String label, Runnable click) { button(x, y, w, h, label, false, click); }

    /** 0.1.11.446: a button that asks for a second press: {@code action} and {@code id} name what it does. */
    void danger(int x, int y, int w, int h, String label, String action, long id, Runnable click) {
        String l = label(label, w);
        c.danger(x, y, w, h, l, true, action + id, click);
        if (!l.equals(label)) c.hover(x, y, w, h, label);
    }

    /** 0.1.10.34: a button that may be off (drawn dim, does nothing). */
    void button(int x, int y, int w, int h, String label, boolean on, boolean enabled, Runnable click) {
        String l = label(label, w);
        c.button(x, y, w, h, l, on, enabled, click);
        if (!l.equals(label)) c.hover(x, y, w, h, label);
    }

    /** A time that goes down to 0. */
    static String clock(long seconds) {
        return Quantity.duration(Math.max(0, seconds));
    }

    void place(Box b, int x, int y, int w) { c.box(b, x, y, w); }

    /** Positions of the sell box / inventory / settlement slots (the screen moves the menu's slots there). */
    public static final int SELL_TOP = TOP, BOX_LEFT = 12;

    public static int boxTop() { return SELL_TOP + 16; }

    public static int invTop() { return boxTop() + 2 * 18 + 4 + 14 + 16; }

    public static int boxSlotX(int i) { return BOX_LEFT + (i % 9) * 18; }

    public static int boxSlotY(int i) { return boxTop() + (i / 9) * 18; }

    public static int invSlotX(int i) { return BOX_LEFT + (i % 9) * 18; }

    public static int invSlotY(int i) { return i < 27 ? invTop() + (i / 9) * 18 : invTop() + 3 * 18 + 4; }

    // ------------------------------------------------------------------ page and frame

    /** Draws the whole panel for the view {@code v} (null: loading). */
    public void render(PanelCanvas canvas, ExchangeView v) {
        this.c = canvas;
        this.W = canvas.screenWidth();
        this.H = canvas.screenHeight();
        c.shell();
        header(v);
        status(v);
        if (v == null) {
            String s = tr("loading");
            int lw = Math.min(W - 12, c.width(s) + 16);
            c.panel((W - lw) / 2, H / 2 - 6, lw, 20);
            text(s, (W - lw) / 2 + 8, H / 2, lw - 16, PanelStyle.DIM);
            return;
        }
        switch (tab) {
            case 0 -> market(v);
            case 1 -> commissions(v);
            case 2 -> futures(v);
            case 3 -> orders(v);
            case 4 -> treasury(v);
            case 5 -> sell(v);
            case 7 -> settlement(v);
            default -> bounties(v);
        }
    }

    /** Changes the page (0.1.10.27: the server learns whether the settlement page is shown). */
    public void page(int t) {
        int was = tab;
        tab = t;
        if (t != 0) pricePercent(false);
        if (c != null) c.pageChanged(was, t);
    }

    /**
     * The tabs: full labels after the title; short labels; short labels without the title; else the short labels that fit
     * with arrows to scroll them (the current tab is always shown).
     */
    void header(ExchangeView v) {
        String title = tr("title");
        String[] full = new String[TABS], brief = new String[TABS];
        for (int i = 0; i < TABS; i++) { full[i] = tr("tab." + i); brief[i] = tr("tab_short." + i); }
        int[][] modes = {{1, 0, 12}, {1, 1, 12}, {0, 1, 8}};   // {title, short, padding}
        for (int[] m : modes) {
            String[] labels = m[1] == 1 ? brief : full;
            int x0 = m[0] == 1 ? 8 + c.width(title) + 12 : 6;
            int end = x0;
            for (int i = 0; i < TABS; i++) end += c.width(labels[i]) + m[2] + (i > 0 ? 3 : 0);
            if (end > W - 6) continue;
            if (m[0] == 1) c.text(title, 8, 8, PanelStyle.TEXT);
            int x = x0;
            for (int i = 0; i < TABS; i++) {
                int w = c.width(labels[i]) + m[2];
                tabButton(i, x, w, labels[i], full[i]);
                x += w + 3;
            }
            return;
        }
        // scrolling: arrows at the right, as many short labels as fit from tabScroll
        int arrows = W - 6 - 27;
        tabScroll = Math.max(0, Math.min(tabScroll, tab));
        while (true) {
            int x = 6, last = tabScroll - 1;
            for (int i = tabScroll; i < TABS; i++) {
                int w = c.width(brief[i]) + 8;
                if (x + w > arrows - 3) break;
                last = i;
                x += w + 3;
            }
            if (tab <= last || tabScroll >= tab) break;
            tabScroll++;
        }
        int x = 6;
        for (int i = tabScroll; i < TABS; i++) {
            int w = c.width(brief[i]) + 8;
            if (x + w > arrows - 3) break;
            tabButton(i, x, w, brief[i], full[i]);
            x += w + 3;
        }
        c.means(PanelCanvas.Meaning.PAGE);
        c.button(arrows, 4, 12, 14, "<", false, tabScroll > 0, () -> tabScroll = Math.max(0, tabScroll - 1));
        c.means(PanelCanvas.Meaning.PAGE);
        c.button(arrows + 15, 4, 12, 14, ">", false, tabScroll < TABS - 1, () -> tabScroll = Math.min(TABS - 1, tabScroll + 1));
        c.wheel(0, 0, W, 22, d -> tabScroll = Math.max(0, Math.min(TABS - 1, tabScroll + d)));
    }

    void tabButton(int i, int x, int w, String label, String full) {
        c.means(PanelCanvas.Meaning.TAB);
        button(x, 4, w, 14, label, tab == i, () -> { page(i); c.request(); });
        if (!label.equals(full)) c.hover(x, 4, w, 14, full);
    }

    /** 0.1.10.33: the account line in a status bar at the bottom; its tooltip says that the day is the market's day. */
    /** 0.1.11.446: the right half of the status bar is for what stops the machine (energy); the tabs stay free. */
    public boolean halted;

    void status(ExchangeView v) {
        int y = H - STATUS;
        if (v == null) return;
        String line = tr("header_account", v.day() + 1, n(v.coins()), n(v.mailCoins()) + (v.bankMode() ? " B" : ""), n(v.uu()));
        String fit = fitText(line, (halted ? W / 2 : W) - 16);
        c.text(fit, 8, y - 1, v.energy() ? PanelStyle.TEXT : PanelStyle.BAD);
        c.hover(0, y, W, STATUS, (fit.length() < line.length() ? line + " | " : "") + tr("day_help"));
    }

    // ------------------------------------------------------------------ market tab

    void market(ExchangeView v) {
        int lw = leftW(), rw = rightW(), top = TOP, bottom = bottom();
        // watchlist
        c.panel(6, top, lw, bottom - top);
        int rows = Math.max(1, (bottom - top - 4) / ROW);
        listScroll = Math.max(0, Math.min(listScroll, v.markets().size() - rows));
        c.wheel(6, top, lw, bottom - top, d -> listScroll = Math.max(0, listScroll + d));
        for (int i = 0; i < rows && i + listScroll < v.markets().size(); i++) {
            ExchangeView.Row r = v.markets().get(i + listScroll);
            int y = top + 2 + i * ROW;
            if (r.id().equals(selected)) c.fill(7, y, 6 + lw - 1, y + ROW - 1, 0x305FD3F5);
            c.item(r.id(), 9, y + 2);
            String change = PanelStyle.percent(r.changePermille());
            int changeX = 6 + lw - 4 - c.width(change);
            int nameW = changeX - 4 - 28 - (r.system() ? 0 : 8);
            text(name(r.id()), 28, y + 2, nameW, r.locked() ? PanelStyle.DIM : PanelStyle.TEXT);
            if (!r.system()) c.text("P", changeX - 10, y + 2, PanelStyle.WARN);
            right(change, 6 + lw - 4, y + 2, r.changePermille() >= 0 ? PanelStyle.up() : PanelStyle.down());
            int sparkX = 6 + lw - 34;
            textNum(f -> f.apply(r.price()) + (r.currency() == 1 ? "u" : ""), 28, y + 11, sparkX - 4 - 28, PanelStyle.DIM);
            c.sparkline(sparkX, y + 11, 30, 7, r.spark());
            if (r.locked()) c.shade(9, y + 2, 25, y + 18, 0xA0000000);
            final String id = r.id();
            c.means(PanelCanvas.Meaning.SELECT);
            c.region(7, y, lw - 2, ROW, () -> { if (!id.equals(selected)) { selected = id; prefilled = false; c.request(); } }, null);
            c.hover(7, y, lw - 2, ROW, name(r.id()) + (r.system() ? "" : " - " + tr("player_listing"))
                + (r.locked() ? " - " + tr("locked") : "") + " | " + tr("volume", n(r.volume())));
        }
        c.hidden("watchlist", Math.min(rows, v.markets().size()), v.markets().size());
        if (selected.isEmpty() && !v.markets().isEmpty()) { selected = v.markets().get(0).id(); c.request(); }
        ExchangeView.Detail d = v.detail();
        int cx = 12 + lw, cw = W - lw - rw - 24;
        if (d == null || !d.id().equals(selected)) {
            c.panel(cx, top, cw, bottom - top);
            return;
        }
        ExchangeView.CurveLine curve = ExchangeView.CurveLine.find(v.curves(), d.id());
        if (pricePercent && (buySide || !d.system() || curve == null)) pricePercent(false);
        if (!prefilled && !pricePercent) {
            // 0.1.10.33: a sale takes the market's bid even under the band (an instant sale may go there)
            long p = buySide ? firstPositive(d.ask(), d.asks().isEmpty() ? 0 : d.asks().get(0).price(), d.price())
                : d.system() ? Math.max(1, d.bid()) : firstPositive(d.bids().isEmpty() ? 0 : d.bids().get(0).price(), d.price());
            c.set(Box.PRICE, p);
            prefilled = true;
        }
        // quotes first (7 rows), the chart takes the rest of the height
        int quotesH = 4 + 11 + 6 * 10 + 2;
        int chartH = Math.max(56, Math.min((bottom - top) * 3 / 5, bottom - top - 4 - quotesH));
        chart(d, cx, top, cw, chartH);
        int by = top + chartH + 4, bh = bottom - by;
        boolean wide = cw >= 240;
        int qw = wide ? cw / 2 - 2 : cw;
        quotes(v, d, cx, by, qw, bh);
        if (wide) trades(d, cx + qw + 4, by, cw - qw - 4, bh, bottom);
        else c.hidden("last trades (narrow)", 0, d.trades().size());
        depthAndTicket(v, d, curve, W - rw - 6, top, rw, bottom);
    }

    void chart(ExchangeView.Detail d, int cx, int top, int cw, int chartH) {
        c.panel(cx, top, cw, chartH);
        String title = name(d.id()) + "  " + n(d.price()) + " " + unit(d.currency());
        text(title, cx + 4, top + 4, cw - 8, PanelStyle.TEXT);
        String sub = tr("meta", d.depth(), d.fundamental() > 0 ? n(d.fundamental()) : "-",
            d.system() ? tr("system_market") : tr("player_listing"));
        text(sub, cx + 4, top + 14, cw - 8, PanelStyle.DIM);
        int bars = d.bars().size();
        long[] o = new long[bars], h = new long[bars], l = new long[bars], cl = new long[bars], vol = new long[bars];
        for (int i = 0; i < bars; i++) { var b = d.bars().get(i); o[i] = b.open(); h[i] = b.high(); l[i] = b.low(); cl[i] = b.close(); vol[i] = b.volume(); }
        int gx = cx + 4, gy = top + 26, gw = cw - 8, gh = chartH - 30;
        if (gh < 8) return;
        c.candles(gx, gy, gw, gh, o, h, l, cl, vol);
        long[] sc = PanelStyle.scale(l, h, 0, 0);
        double[] ma = new double[bars];
        for (int i = 0; i < bars; i++) {
            if (i < 4) { ma[i] = Double.NaN; continue; }
            double s = 0;
            for (int k = i - 4; k <= i; k++) s += cl[k];
            ma[i] = s / 5;
        }
        c.line(gx, gy, gw, gh, ma, sc[0], sc[1], PanelStyle.ACCENT, false);
        long fundamental = d.fundamental();
        if (fundamental > 0 && fundamental >= sc[0] && fundamental <= sc[1]) {
            double[] f = new double[bars];
            Arrays.fill(f, fundamental);
            c.line(gx, gy, gw, gh, f, sc[0], sc[1], PanelStyle.WARN, true);
        }
        right(n(sc[1]), cx + cw - 4, gy, PanelStyle.DIM);
        if (gh * 4 / 5 - 10 >= 10) right(n(sc[0]), cx + cw - 4, gy + gh * 4 / 5 - 10, PanelStyle.DIM);
        c.hover(gx, gy, gw, gh, tr("chart_help"));
    }

    void quotes(ExchangeView v, ExchangeView.Detail d, int x, int y, int w, int h) {
        c.panel(x, y, w, h);
        int ty = y + 4;
        text(tr("quotes"), x + 4, ty, w - 8, PanelStyle.ACCENT);
        ty += 11;
        int iw = w - 8;
        if (d.system()) {
            // 0.1.10.33: a bounty that needs the item raises the ask to its reward per item (before: the market did not sell)
            boolean floored = v.bountyFloor() > 0 && d.ask() > 0;
            String ask = d.ask() > 0 ? n(d.ask()) + (floored ? "*" : "") : "-";
            labelValue(x + 4, ty, iw, tr("ask"), ask, d.ask() <= 0 ? PanelStyle.DIM : floored ? PanelStyle.WARN : PanelStyle.down());
            if (floored) c.hover(x + 4, ty - 1, iw, 10, tr("bounty_floor_help", n(v.bountyFloor())));
            else if (d.ask() <= 0) c.hover(x + 4, ty - 1, iw, 10, tr("ask_none_help"));   // 0.1.10.35: no stock, or sold only to the market
            labelValue(x + 4, ty + 10, iw, tr("supply"), n(d.supply()), PanelStyle.TEXT);
            // 0.1.10.33: a bid under one coin shows "<1" (before "-", as if the market did not buy)
            labelValue(x + 4, ty + 20, iw, tr("bid"), d.bid() > 0 ? n(d.bid()) : "<1", d.bid() > 0 ? PanelStyle.up() : PanelStyle.DIM);
            labelValue(x + 4, ty + 30, iw, tr("pressure"), n(d.pressure()), PanelStyle.TEXT);
            if (d.buyLeft() >= 0) labelValue(x + 4, ty + 40, iw, tr("buy_left"), n(d.buyLeft()), PanelStyle.TEXT);
            else labelValue(x + 4, ty + 40, iw, tr("sold_today"), n(d.mine()), PanelStyle.TEXT);
            c.hover(x + 4, ty + 20, iw, 30, tr("sell_curve_help"));
        } else {
            text(tr("listing_only_book"), x + 4, ty, iw, PanelStyle.DIM);
        }
        labelValue(x + 4, ty + 50, iw, tr("band"), n(d.low()) + " - " + n(d.high()), PanelStyle.DIM);
    }

    void trades(ExchangeView.Detail d, int x, int y, int w, int h, int bottom) {
        c.panel(x, y, w, h);
        text(tr("trades"), x + 4, y + 4, w - 8, PanelStyle.ACCENT);
        int row = y + 15, shown = 0;
        for (ExchangeView.TradeLine t : d.trades()) {
            if (row + 8 > bottom - 2) break;
            String q = "x" + t.quantity();
            right(q, x + w - 4, row, PanelStyle.DIM);
            text(n(t.price()), x + 4, row, w - 12 - c.width(q), t.mine() ? PanelStyle.WARN : PanelStyle.TEXT);
            row += 9;
            shown++;
        }
        c.hidden("last trades", shown, d.trades().size());
    }

    static long firstPositive(long... values) {
        for (long v : values) if (v > 0) return v;
        return 1;
    }

    /**
     * The order book and the ticket. 0.1.10.33: the ticket's height is fixed (it fits at 240 px high), the book shows the
     * levels that fit above it (before: 5 or 8 levels, and the submit button left the screen at 240 and 300 px high).
     */
    void depthAndTicket(ExchangeView v, ExchangeView.Detail d, ExchangeView.CurveLine curve, int x, int top, int w, int bottom) {
        boolean uu = UuBoard.is(d.id());
        int ticketH = 104 + (uu ? 10 : 0);
        int levels = Math.max(1, Math.min(ExchangeView.MAX_LEVELS, (bottom - top - 4 - ticketH - 18) / 18));
        int depthH = 18 + levels * 18;
        c.panel(x, top, w, depthH);
        text(tr("depth"), x + 4, top + 4, w - 8, PanelStyle.ACCENT);
        long maxQ = 1;
        for (var l : d.asks()) maxQ = Math.max(maxQ, l.quantity());
        for (var l : d.bids()) maxQ = Math.max(maxQ, l.quantity());
        int y = top + 14;
        for (int i = levels - 1; i >= 0; i--, y += 9) {
            if (i >= d.asks().size()) continue;
            var l = d.asks().get(i);
            depthRow(x, y, w, l, (PanelStyle.down() & 0x00FFFFFF) | 0x50000000, PanelStyle.down(), maxQ, true);
        }
        y = top + 14 + levels * 9;
        c.fill(x + 2, y - 1, x + w - 2, y, PanelStyle.PANEL_LINE);
        for (int i = 0; i < levels; i++, y += 9) {
            if (i >= d.bids().size()) continue;
            var l = d.bids().get(i);
            depthRow(x, y, w, l, (PanelStyle.up() & 0x00FFFFFF) | 0x50000000, PanelStyle.up(), maxQ, false);
        }
        c.hidden("book levels", Math.min(levels, d.asks().size()) + Math.min(levels, d.bids().size()), d.asks().size() + d.bids().size());
        // ticket
        int ty = top + depthH + 4;
        c.panel(x, ty, w, bottom - ty);
        int half = (w - 12) / 2;
        c.means(PanelCanvas.Meaning.SELECT);
        button(x + 4, ty + 3, half, 13, tr("buy"), buySide, () -> { buySide = true; prefilled = false; });
        c.means(PanelCanvas.Meaning.SELECT);
        button(x + 8 + half, ty + 3, half, 13, tr("sell"), !buySide, () -> { buySide = false; prefilled = false; });
        c.means(PanelCanvas.Meaning.SELECT);
        button(x + 4, ty + 18, half, 13, tr("now"), !resting, () -> resting = false);
        c.means(PanelCanvas.Meaning.SELECT);
        button(x + 8 + half, ty + 18, half, 13, tr("rest"), resting, () -> resting = true);
        int bx = x + w - 4 - 70;
        boolean toggle = !buySide && d.system() && curve != null;
        text(tr(pricePercent ? "price_percent" : "price"), x + 4, ty + 36, (toggle ? bx - 15 : bx) - 3 - (x + 4), PanelStyle.DIM);
        place(Box.PRICE, bx, ty + 34, 70);
        if (toggle) {
            // 0.1.10.29: a sale on the market may name its limit in percent of the bid without pressure
            c.means(PanelCanvas.Meaning.TOGGLE);
            button(bx - 15, ty + 34, 13, 12, pricePercent ? "%" : "c", pricePercent, () -> pricePercent(!pricePercent));
            c.hover(bx - 15, ty + 34, 13, 12, tr("percent_toggle_help"));
        }
        text(tr("quantity"), x + 4, ty + 51, bx - 30 - 3 - (x + 4), PanelStyle.DIM);
        place(Box.QTY, bx, ty + 49, 70);
        button(bx - 30, ty + 49, 13, 12, "-", false, () -> c.step(Box.QTY, -1));
        button(bx - 15, ty + 49, 13, 12, "+", false, () -> c.step(Box.QTY, 1));
        long price = ticketLimit(v, d), qty = c.num(Box.QTY, 0);
        int ry = ty + 64;
        if (uu) {
            // 0.1.10.28 (X4): one unit of the board is a lot of 100 mB of the UU account (0.1.10.33: its own row)
            text(tr("uu_lot", n(qty * UuBoard.LOT_MB), n(v.uu())), x + 4, ry, w - 8, PanelStyle.WARN);
            c.hover(x + 4, ry - 1, w - 8, 10, tr("uu_board_help"));
            ry += 10;
        }
        labelValue(x + 4, ry, w - 8, tr("total"), n(price * qty) + " " + unit(d.currency()), PanelStyle.TEXT);
        String note = tr(resting ? "rest_help" : "now_help");
        boolean belowBand = !buySide && d.system() && price < d.low();
        if (belowBand) {
            // 0.1.10.33: an instant sale may go under the band; a resting order may not
            text(tr(resting ? "below_band_rest" : "below_band", n(d.low())), x + 4, ry + 11, w - 8, resting ? PanelStyle.down() : PanelStyle.WARN);
            c.hover(x + 4, ry + 10, w - 8, 10, note + " | " + tr("below_band_help", n(d.low()), n(d.high())));
        } else if (toggle) {
            // 0.1.10.29: what the market part of this sale pays now (every item at the limit or above, one payout)
            MinPrice.Quote q = MinPrice.quote(curve.curve(), curve.mine(), curve.pressure(), price, qty, v.allowance() < 0 ? Long.MAX_VALUE : v.allowance());
            String est = tr("ticket_estimate", n(q.quantity()), n(qty), n(q.coins()), n(q.quantity() > 0 ? q.coins() / q.quantity() : 0));
            text(est, x + 4, ry + 11, w - 8, q.quantity() < qty ? PanelStyle.WARN : PanelStyle.up());
            c.hover(x + 4, ry + 10, w - 8, 10, note + " | " + tr("ticket_estimate_help", n(price), n(Math.round(q.last())), n(Math.round(q.next()))));
        } else {
            text(note, x + 4, ry + 11, w - 8, PanelStyle.DIM);
        }
        button(x + 4, ry + 22, w - 8, 15, tr(buySide ? "submit_buy" : "submit_sell"),
            false, () -> c.act(ExchangePackets.PLACE, d.id(), ticketLimit(v, d), 0, resting ? 1 : 0,
                (int) Math.min(ExchangeService.MAX_QUANTITY, c.num(Box.QTY, 0)), buySide, ""));
    }

    void depthRow(int x, int y, int w, ExchangeView.Level l, int barColour, int colour, long maxQ, boolean ask) {
        c.bar(x + 2, y, w - 4, 8, l.quantity() / (double) maxQ, barColour, true);
        String q = n(l.quantity());
        right(q, x + w - 4, y, PanelStyle.TEXT);
        text(n(l.price()), x + 4, y, w - 12 - c.width(q), colour);
        final long price = l.price();
        c.means(PanelCanvas.Meaning.SELECT);
        c.region(x + 2, y, w - 4, 9, () -> { buySide = ask; pricePercent(false); c.set(Box.PRICE, price); }, null);
    }

    /** 0.1.10.29: the ticket's limit in coins (a percent limit turned into coins with the curve now). */
    long ticketLimit(ExchangeView v, ExchangeView.Detail d) {
        ExchangeView.CurveLine curve = ExchangeView.CurveLine.find(v.curves(), d.id());
        if (pricePercent && curve != null) return MinPrice.limit(curve.unit(), true, c.num(Box.PRICE, 0));
        return c.num(Box.PRICE, 0);
    }

    /** 0.1.10.29: switches the ticket's limit between coins and percent (90 % to start; back in coins the price is filled in again). */
    public void pricePercent(boolean on) {
        if (on == pricePercent || c == null) { pricePercent = on && pricePercent; return; }
        pricePercent = on;
        if (on) { c.range(Box.PRICE, 0, MinPrice.MAX_PERCENT); c.set(Box.PRICE, 90); }
        else { c.range(Box.PRICE, 1, MAX_COINS); prefilled = false; }
    }

    // ------------------------------------------------------------------ commissions tab

    void commissions(ExchangeView v) {
        int top = TOP, bottom = bottom(), formW = Math.max(180, Math.min(220, W / 3)), listW = W - formW - 18;
        c.panel(6, top, listW, bottom - top);
        // 0.1.10.35 (items 5-8): the commission board, the shops and the own shop share the tab
        shopSwitch(10, top + 2, listW - 8);
        if (shopPage != 0) {
            if (shopPage == 1) shopList(v, 6, top, listW, bottom); else myShop(v, 6, top, listW, bottom);
            shopForm(v, W - formW - 6, top, formW, bottom);
            return;
        }
        int rows = Math.max(1, (bottom - top - 18) / 22);
        boardScroll = Math.max(0, Math.min(boardScroll, v.commissions().size() - rows));
        c.wheel(6, top, listW, bottom - top, d -> boardScroll = Math.max(0, boardScroll + d));
        int buttonX = 6 + listW - 64;
        for (int i = 0; i < rows && i + boardScroll < v.commissions().size(); i++) {
            ExchangeView.CommissionLine cl = v.commissions().get(i + boardScroll);
            int y = top + 16 + i * 22;
            c.fill(7, y, 6 + listW - 1, y + 21, i % 2 == 0 ? 0x10FFFFFF : 0);
            c.item(cl.item(), 10, y + 2);
            // 0.1.10.33: the reward sits right before the button and the texts get what is left (before: fixed halves overlapped)
            String reward = cl.kind() == 1 ? "x" + n(cl.rewardTotal()) : n(cl.rewardTotal()) + " " + unit(cl.kind() == 2 ? 1 : 0);
            int rewardW = (cl.kind() == 1 ? 18 : 0) + c.width(reward);
            int rx = Math.max(30 + 24, buttonX - 6 - rewardW);
            if (cl.kind() == 1) {
                c.item(cl.rewardItem(), rx, y + 2);
                text(reward, rx + 18, y + 6, buttonX - 6 - rx - 18, PanelStyle.WARN);
            } else {
                text(reward, rx, y + 6, buttonX - 6 - rx, PanelStyle.WARN);
            }
            int nameW = rx - 4 - 30;
            // 0.1.10.33: the progress and the days stand right (a long item or player name is cut, never them)
            // 0.1.10.35 (item 3): the time left in hours (a commission of an older version: in market days); red under 3 hours
            String prog = cl.delivered() + "/" + cl.quantity();
            String days = cl.secondsLeft() >= 0 ? timeLeft(cl.secondsLeft()) : tr("days_left", Math.max(0, cl.expiry() - v.day()));
            int dayColour = cl.secondsLeft() >= 0 && CommissionHours.soon(cl.secondsLeft()) ? PanelStyle.WARN : PanelStyle.DIM;
            int progW = c.width(prog), daysW = c.width(days);
            if (progW + 30 <= nameW) {
                right(prog, 30 + nameW, y + 2, PanelStyle.TEXT);
                text(name(cl.item()), 30, y + 2, nameW - progW - 6, PanelStyle.TEXT);
            } else {
                text(name(cl.item()) + "  " + prog, 30, y + 2, nameW, PanelStyle.TEXT);
            }
            String who = cl.system() ? tr("market_request") : cl.requester();
            if (daysW + 30 <= nameW) {
                right(days, 30 + nameW, y + 11, dayColour);
                text(who, 30, y + 11, nameW - daysW - 6, PanelStyle.DIM);
            } else {
                text(who + " \u00b7 " + days, 30, y + 11, nameW, dayColour);
            }
            // 0.1.10.33 (Q20): item and UU rewards are delivered in whole lots
            long lot = CommissionLots.lot(cl.quantity(), cl.rewardTotal(), cl.kind() == 0);
            if (lot > 1)
                c.hover(30, y, rx - 30, 21, tr("commission_lot_help", n(lot), n(CommissionLots.perLot(cl.quantity(), cl.rewardTotal(), lot))));
            final long id = cl.id();
            if (cl.mine()) {
                danger(buttonX, y + 3, 58, 15, tr("withdraw"), "withdraw", id, () -> c.act(ExchangePackets.WITHDRAW, "", id, 0, 0, 0, false, ""));
            } else {
                final int left = cl.quantity() - cl.delivered();
                button(buttonX, y + 3, 58, 15, tr("deliver"), () -> c.act(ExchangePackets.DELIVER, "", id, 0, 0, left, false, ""));
            }
        }
        c.hidden("commissions", Math.min(rows, v.commissions().size()), v.commissions().size());
        commissionForm(v, W - formW - 6, top, formW, bottom);
    }

    void commissionForm(ExchangeView v, int fx, int top, int formW, int bottom) {
        c.panel(fx, top, formW, bottom - top);
        // 0.1.10.35 (item 3): the chat notice of new commissions, at the right of the title
        boolean notify = v.shops().commissionNotify();
        String note = tr(notify ? "notify_on" : "notify_off");
        int nw = Math.min(formW / 2, c.width(note) + 8);
        text(tr("post"), fx + 4, top + 4, formW - 12 - nw, PanelStyle.ACCENT);
        button(fx + formW - 4 - nw, top + 2, nw, 12, note, notify, () -> c.act(ExchangePackets.COMMISSION_NOTIFY, "", 0, 0, 0, 0, !notify, ""));
        c.hover(fx + formW - 4 - nw, top + 2, nw, 12, tr("notify_help"));
        int y = top + 15;
        c.means(PanelCanvas.Meaning.SELECT);
        button(fx + 4, y, formW / 2 - 6, 16, tr("pick_target"), pickMode == 0, () -> pickMode = 0);
        if (!target.isEmpty()) c.item(target, fx + formW / 2, y);
        y += 19;
        int boxX = fx + formW - 64;
        text(tr("quantity"), fx + 4, y + 2, boxX - 3 - (fx + 4), PanelStyle.DIM);
        place(Box.POST_QTY, boxX, y, 60);
        y += 15;
        for (int k = 0; k < 3; k++) {
            final int kind = k;
            c.means(PanelCanvas.Meaning.SELECT);
            button(fx + 4 + k * ((formW - 8) / 3), y, (formW - 8) / 3 - 2, 13, tr("reward." + k), rewardKind == k, () -> rewardKind = kind);
        }
        y += 16;
        if (rewardKind == 1) {
            c.means(PanelCanvas.Meaning.SELECT);
            button(fx + 4, y, formW / 2 - 6, 16, tr("pick_reward"), pickMode == 1, () -> pickMode = 1);
            if (!rewardItem.isEmpty()) c.item(rewardItem, fx + formW / 2, y);
            y += 19;
        }
        text(tr(rewardKind == 1 ? "reward_count" : "reward_amount"), fx + 4, y + 2, boxX - 3 - (fx + 4), PanelStyle.DIM);
        place(Box.POST_AMOUNT, boxX, y, 60);
        y += 15;
        // 0.1.10.35 (item 3): hours; - / + step through 1, 3, 6, 12, 24, 48, 72, 168 (up to the server's longest)
        int maxHours = CommissionHours.clamp(v.shops().commissionMaxHours(), CommissionHours.MAX_HOURS);
        if (!hoursFromServer && v.shops().commissionHours() > 0) {
            c.range(Box.POST_DAYS, 1, maxHours);
            c.set(Box.POST_DAYS, CommissionHours.clamp(v.shops().commissionHours(), maxHours));
            hoursFromServer = true;
        }
        text(tr("hours"), fx + 4, y + 2, boxX - 33 - (fx + 4), PanelStyle.DIM);
        c.hover(fx + 4, y, Math.max(1, boxX - 33 - (fx + 4)), 12, tr("hours_help"));
        button(boxX - 30, y, 13, 12, "-", () -> c.set(Box.POST_DAYS, CommissionHours.step((int) c.num(Box.POST_DAYS, 24), -1, maxHours)));
        button(boxX - 15, y, 13, 12, "+", () -> c.set(Box.POST_DAYS, CommissionHours.step((int) c.num(Box.POST_DAYS, 24), 1, maxHours)));
        place(Box.POST_DAYS, boxX, y, 60);
        y += 15;
        text(tr(rewardKind == 0 ? "fee_coin" : "fee_flat"), fx + 4, y, formW - 8, PanelStyle.DIM);
        y += 10;
        button(fx + 4, y, formW - 8, 15, tr("post_button"), () -> {
            if (target.isEmpty()) return;
            c.act(ExchangePackets.POST, target, c.num(Box.POST_AMOUNT, 0), c.num(Box.POST_DAYS, 24), rewardKind,
                (int) Math.min(ExchangeService.MAX_QUANTITY, c.num(Box.POST_QTY, 0)), false, rewardItem);
        });
        y += 18;
        // inventory picker: the rows that fit, scrolled with the wheel (0.1.10.33: before, 0 to 9 of 36 slots at 240 px high)
        text(tr("inventory_pick"), fx + 4, y, formW - 8, PanelStyle.DIM);
        y += 10;
        List<String> inv = c.inventory();
        int cols = Math.max(1, Math.min(9, (formW - 8) / 18));
        int allRows = (inv.size() + cols - 1) / cols;
        // listing progress below the picker while the picker keeps two rows (or all of its rows)
        int avail = bottom - 2 - y;
        int candidatesH = v.candidates().isEmpty() ? 0 : 2 + 11 + Math.min(2, v.candidates().size()) * 10;
        int fitRows = Math.min(allRows, avail / 18);
        if (candidatesH > 0 && Math.min(allRows, (avail - candidatesH) / 18) >= Math.min(allRows, 2)) fitRows = Math.min(allRows, (avail - candidatesH) / 18);
        else candidatesH = 0;
        fitRows = Math.max(1, fitRows);
        pickerGrid(inv, fx + 4, y, cols, fitRows, allRows);
        if (candidatesH > 0) {
            int cy = y + fitRows * 18 + 2;
            text(tr("candidates"), fx + 4, cy, formW - 8, PanelStyle.ACCENT);
            int k = 0;
            for (ExchangeView.Candidate cand : v.candidates()) {
                if (k >= 2) break;
                text(name(cand.item()) + "  " + tr("candidate", cand.requesters(), cand.fulfilled(), cand.deliverers()), fx + 4, cy + 11 + k * 10,
                    formW - 8, PanelStyle.DIM);
                k++;
            }
        } else {
            c.hidden("listing progress", 0, v.candidates().size());
        }
    }

    /** The inventory picker's grid: {@code rows} rows of {@code cols} from {@link #pickScroll}; a click picks for {@link #pickMode}. */
    void pickerGrid(List<String> inv, int x, int y, int cols, int rows, int allRows) {
        pickScroll = Math.max(0, Math.min(pickScroll, allRows - rows));
        c.wheel(x, y, cols * 18, rows * 18, d -> pickScroll = Math.max(0, pickScroll + d));
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < cols; col++) {
                int s = (r + pickScroll) * cols + col;
                if (s >= inv.size()) break;
                int sx = x + col * 18, sy = y + r * 18;
                c.fill(sx, sy, sx + 17, sy + 17, 0x40000000);
                String it = inv.get(s);
                if (it.isEmpty()) continue;
                c.item(it, sx, sy);
                c.means(PanelCanvas.Meaning.SELECT);
                c.region(sx, sy, 17, 17, () -> pick(it), null);
                c.hover(sx, sy, 17, 17, c.itemName(it));
            }
        }
        c.hidden("inventory picker rows (wheel)", rows, allRows);
    }

    /** The picked item goes where {@link #pickMode} says: 0 target, 1 reward, 2 shop goods, 3 shop cost, 4 the shop filter. */
    void pick(String it) {
        switch (pickMode) {
            case 1 -> rewardItem = it;
            case 2 -> shopGoods = it;
            case 3 -> shopCost = it;
            case 4 -> { shopFilter = it; shopOpen = ""; pickMode = 2; c.request(); }
            default -> target = it;
        }
    }

    /** 0.1.10.35: seconds left as "5h 20m left" ("20m left" under an hour). */
    String timeLeft(long seconds) {
        long[] hm = CommissionHours.hoursMinutes(seconds);
        return hm[0] > 0 ? tr("hours_left", hm[0], hm[1]) : tr("minutes_left", hm[1]);
    }

    /** 0.1.10.35: seconds left in short form ("71h", "20m"). */
    String timeShort(long seconds) {
        long[] hm = CommissionHours.hoursMinutes(seconds);
        return hm[0] > 0 ? tr("hours_short", hm[0]) : tr("minutes_short", hm[1]);
    }

    // ------------------------------------------------------------------ shops (0.1.10.35, items 5-8)

    /** The shop query of the view request: the list (of the shops that trade the filter item) or the open shop; else "". */
    public String shopQuery() {
        if (tab != 1 || shopPage != 1) return "";
        return shopOpen.isEmpty() ? "*" + shopFilter : shopOpen;
    }

    /** 0.1.10.42: the ranking category of the view request ({@link WealthRules}); -1 while the ranking is not shown. */
    public int rankingQuery() {
        return tab == 4 && treasuryPage == 1 ? Math.max(0, Math.min(WealthRules.CATEGORIES - 1, rankingCategory)) : -1;
    }

    /** The switch of the commissions tab: the board, the shops, the own shop. */
    void shopSwitch(int x, int y, int w) {
        int bw = (w - 6) / 3;
        for (int i = 0; i < 3; i++) {
            final int page = i;
            c.means(PanelCanvas.Meaning.TAB);
            button(x + i * (bw + 3), y, bw, 12, tr("shop_switch." + i), shopPage == i, () -> {
                shopPage = page;
                // the picker follows the page: target / reward on the board, goods / cost / filter in the shops
                if (page == 0 && pickMode >= 2) pickMode = 0;
                if (page != 0 && pickMode < 2) pickMode = 2;
                c.request();
            });
        }
    }

    /** 0.1.10.42: the most a shop pays per upkeep period ("no cap" for 0). */
    String upkeepCap(ExchangeView.ShopView sv) { return sv.upkeepMax() > 0 ? n(sv.upkeepMax()) : tr("upkeep_no_cap"); }

    /** An offer in a line: what the customer gets and gives. */
    String offerText(ExchangeView.OfferLine o) {
        return switch (o.kind()) {
            case 0 -> tr("offer.0", name(o.goods()), n(o.goodsCount()), name(o.cost()), n(o.costCount()));
            case 1 -> tr("offer.1", name(o.goods()), n(o.goodsCount()), n(o.price()));
            default -> tr("offer.2", name(o.cost()), n(o.costCount()), n(o.price()));
        };
    }

    /** The trades left and done; paused, upkeep unpaid. */
    String offerState(ExchangeView.OfferLine o) {
        String s = tr("offer_state", n(o.stock()), n(o.trades()));
        if (o.unpaid()) s += " \u00b7 " + tr("offer_unpaid");
        else if (o.paused()) s += " \u00b7 " + tr("offer_paused");
        return s;
    }

    /** The shops (by activity: away owners last) or, when one is open, its offers. */
    void shopList(ExchangeView v, int x, int top, int w, int bottom) {
        ExchangeView.ShopView sv = v.shops();
        int y = top + 17;
        if (!sv.enabled()) { text(tr("shops_off"), x + 4, y + 3, w - 8, PanelStyle.DIM); return; }
        if (!shopOpen.isEmpty() && shopOpen.equals(sv.openOwner())) { shopOffers(v, x, top, w, bottom); return; }
        // the filter: the next item picked in the inventory (the list then holds the shops that trade it)
        boolean picking = pickMode == 4;
        int fw = Math.min(70, (w - 8) / 3);
        c.means(picking ? PanelCanvas.Meaning.COLLAPSE : PanelCanvas.Meaning.EXPAND);
        button(x + 4, y, fw, 13, tr("shop_filter"), picking, () -> pickMode = picking ? 2 : 4);
        c.hover(x + 4, y, fw, 13, tr("shop_filter_help"));
        int ix = x + 8 + fw;
        if (!shopFilter.isEmpty()) {
            c.item(shopFilter, ix, y - 2);
            c.hover(ix, y - 2, 16, 16, c.itemName(shopFilter));
            c.means(PanelCanvas.Meaning.RESET);
            button(ix + 18, y, 13, 13, "x", () -> { shopFilter = ""; c.request(); });
            c.hover(ix + 18, y, 13, 13, tr("shop_filter_clear"));
            ix += 35;
        }
        text(tr("shops_count", sv.list().size()), ix + 2, y + 3, x + w - 6 - ix, PanelStyle.DIM);
        int ry = y + 17, shown = 0;
        List<ExchangeView.ShopLine> list = sv.list();
        int s0 = first("shops", list.size(), x, ry, w, bottom - ry);
        for (int i = s0; i < list.size(); i++) {
            if (ry + 22 > bottom - 2 - (i < list.size() - 1 || s0 > 0 ? 10 : 0)) break;
            ExchangeView.ShopLine s = list.get(i);
            c.fill(x + 1, ry, x + w - 1, ry + 21, shown % 2 == 0 ? 0x10FFFFFF : 0);
            int bw = 50, bx = x + w - 4 - bw;
            String counts = tr("shop_offers", s.open(), s.offers());
            int cw = c.width(counts);
            if (cw + 40 <= bx - 6 - (x + 4)) {
                right(counts, bx - 6, ry + 2, PanelStyle.TEXT);
                text(s.name(), x + 4, ry + 2, bx - 12 - cw - (x + 4), s.idle() ? PanelStyle.DIM : PanelStyle.TEXT);
            } else {
                text(s.name() + "  " + counts, x + 4, ry + 2, bx - 6 - (x + 4), s.idle() ? PanelStyle.DIM : PanelStyle.TEXT);
            }
            String when = s.idle() ? tr("shop_idle") : s.lastTradeDay() >= 0 ? tr("shop_last_trade", s.lastTradeDay() + 1) : tr("shop_no_trade");
            int ww = text(when, x + 4, ry + 11, bx - 6 - (x + 4), PanelStyle.DIM);
            if (s.idle()) c.hover(x + 4, ry + 10, Math.max(1, ww), 10, tr("shop_idle_help"));
            final String owner = s.owner();
            final boolean mine = s.mine();
            c.means(PanelCanvas.Meaning.SELECT);
            button(bx, ry + 3, bw, 15, tr(mine ? "shop_mine" : "shop_open"), () -> {
                if (mine) shopPage = 2; else shopOpen = owner;
                c.request();
            });
            ry += 22;
            shown++;
        }
        if (list.isEmpty()) text(tr(shopFilter.isEmpty() ? "shops_none" : "shops_none_item"), x + 4, ry, w - 8, PanelStyle.DIM);
        more(x + 4, ry + 2, w - 8, list.size() - shown);
        c.hidden("shops (wheel)", shown, list.size());
    }

    /** An open shop: its offers with x1 / xN / Max (xN from the box at the top). */
    void shopOffers(ExchangeView v, int x, int top, int w, int bottom) {
        ExchangeView.ShopView sv = v.shops();
        int y = top + 17;
        int backW = Math.min(50, c.width(tr("shop_back")) + 10);
        c.means(PanelCanvas.Meaning.BACK);
        button(x + 4, y, backW, 13, tr("shop_back"), () -> { shopOpen = ""; c.request(); });
        int nx = x + w - 4 - 40;
        place(Box.SHOP_N, nx, y, 40);
        c.hover(nx, y, 40, 12, tr("shop_n_help"));
        String src = tr(shopFromSettle ? "shop_src_settle" : "shop_src_inv");
        int sw = Math.min(Math.max(30, (w - 8) / 4), c.width(src) + 8);
        int sx = nx - 4 - sw;
        c.means(PanelCanvas.Meaning.TOGGLE);
        button(sx, y, sw, 13, src, shopFromSettle, () -> shopFromSettle = !shopFromSettle);
        c.hover(sx, y, sw, 13, tr("shop_src_help"));
        String title = sv.openName() + (sv.openIdle() ? " (" + tr("shop_idle") + ")" : "");
        text(title, x + 8 + backW, y + 3, sx - 4 - (x + 8 + backW), sv.openIdle() ? PanelStyle.DIM : PanelStyle.ACCENT);
        int ry = y + 17, shown = 0;
        List<ExchangeView.OfferLine> offers = sv.open();
        long nUnits = Math.max(1, c.num(Box.SHOP_N, 1));
        int s0 = first("shop offers", offers.size(), x, ry, w, bottom - ry);
        for (int i = s0; i < offers.size(); i++) {
            if (ry + 22 > bottom - 2 - (i < offers.size() - 1 || s0 > 0 ? 10 : 0)) break;
            ExchangeView.OfferLine o = offers.get(i);
            c.fill(x + 1, ry, x + w - 1, ry + 21, shown % 2 == 0 ? 0x10FFFFFF : 0);
            c.item(o.kind() == 2 ? o.cost() : o.goods(), x + 4, ry + 2);
            int b1 = 20, bn = 34, bm = 30, bx = x + w - 4 - b1 - bn - bm - 4;
            boolean open = o.stock() > 0 && !o.paused() && !o.unpaid();
            text(offerText(o), x + 24, ry + 2, bx - 4 - (x + 24), open ? PanelStyle.TEXT : PanelStyle.DIM);
            text(offerState(o), x + 24, ry + 11, bx - 4 - (x + 24), PanelStyle.DIM);
            final long id = o.id(), max = o.maxNow();
            final String owner = sv.openOwner();
            // from the settlement container the server finds how many fit; from the inventory the view knows it
            boolean can = open && (shopFromSettle || max >= 1);
            String why = !open ? tr(o.stock() <= 0 ? "shop_sold_out" : "offer_paused") : shopFromSettle ? tr("shop_src_help") : tr("take_help", n(max));
            c.button(bx, ry + 3, b1, 15, "x1", false, can, () -> shopTrade(owner, id, 1));
            c.button(bx + b1 + 2, ry + 3, bn, 15, label("x" + Quantity.compact(nUnits), bn), false, can, () -> shopTrade(owner, id, nUnits));
            c.button(bx + b1 + bn + 4, ry + 3, bm, 15, label(tr("take_max"), bm), false, can, () -> shopTrade(owner, id, shopFromSettle ? ShopRules.MAX_UNITS : max));
            c.hover(bx, ry + 3, b1 + bn + bm + 4, 15, why);
            ry += 22;
            shown++;
        }
        if (offers.isEmpty()) text(tr("shop_no_offers"), x + 4, ry, w - 8, PanelStyle.DIM);
        more(x + 4, ry + 2, w - 8, offers.size() - shown);
        c.hidden("shop offers (wheel)", shown, offers.size());
    }

    void shopTrade(String owner, long offer, long units) {
        int d = (int) Math.max(1, Math.min(Integer.MAX_VALUE, units));
        c.act(shopFromSettle ? ExchangePackets.SETTLE_SHOP : ExchangePackets.SHOP_TRADE, owner, offer, 0, 0, d, false, "");
    }

    /** The own shop: offers and storage, the proceeds and Collect, every offer with restock / pause / withdraw. */
    void myShop(ExchangeView v, int x, int top, int w, int bottom) {
        ExchangeView.ShopView sv = v.shops();
        int y = top + 17;
        if (!sv.enabled()) { text(tr("shops_off"), x + 4, y + 3, w - 8, PanelStyle.DIM); return; }
        int cw = Math.min(60, (w - 8) / 3);
        String sum = tr("my_shop_summary", sv.mine().size(), sv.maxOffers(), n(sv.stacks()), n(sv.maxStacks()));
        int sw = text(sum, x + 4, y + 3, w - 12 - cw, sv.stacks() > sv.maxStacks() ? PanelStyle.WARN : PanelStyle.TEXT);
        c.hover(x + 4, y + 2, Math.max(1, sw), 10, tr("my_shop_help", n(sv.offerFee()), n(sv.upkeep()), sv.upkeepHours(), upkeepCap(sv)));
        c.button(x + w - 4 - cw, y, cw, 13, label(tr("shop_collect"), cw), false, !sv.proceeds().isEmpty(),
            () -> c.act(ExchangePackets.SHOP_COLLECT, "", 0, 0, 0, 0, false, ""));
        c.hover(x + w - 4 - cw, y, cw, 13, tr("shop_collect_help"));
        y += 16;
        // the proceeds: icon and count while they fit (all of them in the tooltip of the row)
        int lw = text(tr("proceeds"), x + 4, y + 4, Math.max(1, (w - 8) / 4), PanelStyle.DIM);
        int px = x + 8 + lw, pshown = 0;
        StringBuilder all = new StringBuilder();
        for (ExchangeView.MailLine m : sv.proceeds()) {
            all.append(all.length() == 0 ? "" : ", ").append(name(m.item())).append(" x").append(n(m.count()));
            String cnt = Quantity.compact(m.count());
            int ew = 18 + c.width(cnt);
            if (px + ew > x + w - 4 - (pshown < sv.proceeds().size() - 1 ? 24 : 0)) continue;
            c.item(m.item(), px, y);
            c.text(cnt, px + 17, y + 4, PanelStyle.TEXT);
            px += ew + 4;
            pshown++;
        }
        if (sv.proceeds().isEmpty()) text(tr("proceeds_none"), px, y + 4, x + w - 4 - px, PanelStyle.DIM);
        else if (pshown < sv.proceeds().size()) c.text("+" + (sv.proceeds().size() - pshown), px, y + 4, PanelStyle.DIM);
        if (all.length() > 0) c.hover(x + 4, y, w - 8, 16, all.toString());
        c.hidden("shop proceeds", pshown, sv.proceeds().size());
        int ry = y + 19, shown = 0;
        List<ExchangeView.OfferLine> offers = sv.mine();
        int s0 = first("my offers", offers.size(), x, ry, w, bottom - ry);
        for (int i = s0; i < offers.size(); i++) {
            if (ry + 22 > bottom - 2 - (i < offers.size() - 1 || s0 > 0 ? 10 : 0)) break;
            ExchangeView.OfferLine o = offers.get(i);
            c.fill(x + 1, ry, x + w - 1, ry + 21, shown % 2 == 0 ? 0x10FFFFFF : 0);
            c.item(o.kind() == 2 ? o.cost() : o.goods(), x + 4, ry + 2);
            int br = 18, bp = 44, bwd = 48, bx = x + w - 4 - br - bp - bwd - 4;
            text(offerText(o), x + 24, ry + 2, bx - 4 - (x + 24), o.paused() || o.unpaid() ? PanelStyle.DIM : PanelStyle.TEXT);
            text(offerState(o), x + 24, ry + 11, bx - 4 - (x + 24), o.unpaid() ? PanelStyle.WARN : PanelStyle.DIM);
            final long id = o.id();
            final boolean paused = o.paused() || o.unpaid();
            button(bx, ry + 3, br, 15, "+", () -> c.act(ExchangePackets.SHOP_RESTOCK, "", id, 0, 0,
                (int) Math.min(Integer.MAX_VALUE, c.num(Box.SHOP_UNITS, 1)), false, ""));
            c.hover(bx, ry + 3, br, 15, tr("restock_help", n(c.num(Box.SHOP_UNITS, 1))));
            button(bx + br + 2, ry + 3, bp, 15, tr(paused ? "shop_resume" : "shop_pause"), () -> c.act(ExchangePackets.SHOP_PAUSE, "", id, 0, 0, 0, !paused, ""));
            if (o.unpaid()) c.hover(bx + br + 2, ry + 3, bp, 15, tr("shop_resume_help",
                n(ShopRules.resumeShare(sv.mine().size(), sv.upkeep(), sv.upkeepMax()))));
            danger(bx + br + bp + 4, ry + 3, bwd, 15, tr("withdraw"), "shop", id, () -> c.act(ExchangePackets.SHOP_WITHDRAW, "", id, 0, 0, 0, false, ""));
            c.hover(bx + br + bp + 4, ry + 3, bwd, 15, tr("shop_withdraw_help"));
            ry += 22;
            shown++;
        }
        if (offers.isEmpty()) text(tr("my_shop_empty"), x + 4, ry, w - 8, PanelStyle.DIM);
        more(x + 4, ry + 2, w - 8, offers.size() - shown);
        c.hidden("my offers (wheel)", shown, offers.size());
    }

    /** The form of a new offer and the inventory picker. */
    void shopForm(ExchangeView v, int fx, int top, int formW, int bottom) {
        ExchangeView.ShopView sv = v.shops();
        c.panel(fx, top, formW, bottom - top);
        int tw = text(tr("shop_form"), fx + 4, top + 4, formW - 8, PanelStyle.ACCENT);
        c.hover(fx + 4, top + 3, Math.max(1, tw), 10, tr("shop_form_help", n(sv.offerFee()), n(sv.upkeep()), sv.upkeepHours(), upkeepCap(sv)));
        int y = top + 15;
        for (int k = 0; k < 3; k++) {
            final int kind = k;
            c.means(PanelCanvas.Meaning.SELECT);
            button(fx + 4 + k * ((formW - 8) / 3), y, (formW - 8) / 3 - 2, 13, tr("shop_kind." + k), shopKind == k, () -> {
                shopKind = kind;
                if (kind == 1 && pickMode == 3) pickMode = 2;
                if (kind == 2 && pickMode == 2) pickMode = 3;
            });
        }
        c.hover(fx + 4, y, formW - 8, 13, tr("shop_kind_help." + shopKind));
        y += 16;
        int boxX = fx + formW - 64, pw = formW / 2 - 24;
        if (shopKind != 2) {
            c.means(PanelCanvas.Meaning.SELECT);
            button(fx + 4, y, pw, 16, tr("shop_goods"), pickMode == 2, () -> pickMode = 2);
            if (!shopGoods.isEmpty()) { c.item(shopGoods, fx + 8 + pw, y); c.hover(fx + 8 + pw, y, 16, 16, c.itemName(shopGoods)); }
            place(Box.SHOP_GOODS, boxX, y + 2, 60);
            c.hover(boxX, y + 2, 60, 12, tr("shop_goods_count"));
            y += 19;
        }
        if (shopKind != 1) {
            c.means(PanelCanvas.Meaning.SELECT);
            button(fx + 4, y, pw, 16, tr("shop_cost"), pickMode == 3, () -> pickMode = 3);
            if (!shopCost.isEmpty()) { c.item(shopCost, fx + 8 + pw, y); c.hover(fx + 8 + pw, y, 16, 16, c.itemName(shopCost)); }
            place(Box.SHOP_COST, boxX, y + 2, 60);
            c.hover(boxX, y + 2, 60, 12, tr("shop_cost_count"));
            y += 19;
        }
        if (shopKind != 0) {
            text(tr(shopKind == 1 ? "shop_price_sell" : "shop_price_buy"), fx + 4, y + 2, boxX - 3 - (fx + 4), PanelStyle.DIM);
            place(Box.SHOP_PRICE, boxX, y, 60);
            y += 15;
        }
        text(tr("shop_units"), fx + 4, y + 2, boxX - 3 - (fx + 4), PanelStyle.DIM);
        c.hover(fx + 4, y, Math.max(1, boxX - 7 - fx), 12, tr("shop_units_help"));
        place(Box.SHOP_UNITS, boxX, y, 60);
        y += 15;
        long units = Math.max(1, c.num(Box.SHOP_UNITS, 1));
        String need = shopKind == 2
            ? tr("shop_need_coins", n(Math.min(MAX_COINS * 1000, units * Math.max(1, c.num(Box.SHOP_PRICE, 1)) + sv.offerFee())))
            : tr("shop_need_items", n(Math.min(MAX_COINS * 1000, units * Math.max(1, c.num(Box.SHOP_GOODS, 1)))), n(sv.offerFee()));
        text(need, fx + 4, y, formW - 8, PanelStyle.DIM);
        y += 10;
        boolean ready = sv.enabled() && (shopKind == 2 || !shopGoods.isEmpty()) && (shopKind == 1 || !shopCost.isEmpty())
            && !(shopKind == 0 && shopGoods.equals(shopCost));
        c.button(fx + 4, y, formW - 8, 15, label(tr("shop_post", n(sv.offerFee())), formW - 8), false, ready, () -> c.act(ExchangePackets.SHOP_POST,
            shopKind == 2 ? "" : shopGoods, ShopRules.pack(c.num(Box.SHOP_PRICE, 1), c.num(Box.SHOP_UNITS, 1)), c.num(Box.SHOP_COST, 1), shopKind,
            (int) c.num(Box.SHOP_GOODS, 1), false, shopKind == 1 ? "" : shopCost));
        if (!ready) c.hover(fx + 4, y, formW - 8, 15, tr(sv.enabled() ? "shop_post_pick" : "shops_off"));
        y += 18;
        text(tr(pickMode == 4 ? "shop_filter_pick" : "inventory_pick"), fx + 4, y, formW - 8, pickMode == 4 ? PanelStyle.WARN : PanelStyle.DIM);
        y += 10;
        List<String> inv = c.inventory();
        int cols = Math.max(1, Math.min(9, (formW - 8) / 18));
        int allRows = (inv.size() + cols - 1) / cols;
        int rows = Math.max(1, Math.min(allRows, (bottom - 2 - y) / 18));
        pickerGrid(inv, fx + 4, y, cols, rows, allRows);
    }

    // ------------------------------------------------------------------ futures tab

    void futures(ExchangeView v) {
        int top = TOP, bottom = bottom(), x = 6;
        // 0.1.10.33: the positions are always shown: beside the contracts (from 448 px wide; the contracts get at least 280 px),
        // or under them (before: not drawn under 458 px)
        boolean beside = W - 12 - 6 - 280 >= 150;
        int w = beside ? Math.min(320, W - 12 - 6 - 150) : Math.min(320, W - 12);
        int px = x + w + 6, pw = W - px - 6;
        ExchangeView.Detail d = v.detail();
        int contentH = 18 + (d == null || !d.system() ? 12 : 20 + 16 + 2 * 28 + 11) + 4;
        int fh = beside ? bottom - top : Math.min(bottom - top - 40, contentH);
        c.panel(x, top, w, fh);
        text(tr("futures"), x + 4, top + 4, w - 8, PanelStyle.ACCENT);
        // 0.1.10.42: the rows (commodity, side, expiry) and the collateral of their lots
        ExchangeView.FuturesLine fl = v.futures();
        int open = v.positions().size();
        long collateral = 0;
        for (ExchangeView.PositionLine p : v.positions()) collateral += p.collateral();
        int y = top + 18;
        if (d == null || !d.system()) {
            text(tr("futures_pick"), x + 4, y, w - 8, PanelStyle.DIM);
        } else {
            c.item(d.id(), x + 4, y);
            text(name(d.id()) + "  " + n(d.price()), x + 24, y + 4, w - 28, PanelStyle.TEXT);
            y += 20;
            int boxX = x + w - 70;
            long[][] prices = {{d.futLong3(), d.futShort3()}, {d.futLong7(), d.futShort7()}};
            // 0.1.10.42: the most items one order may have now (the cap of its price, the free collateral)
            long most = FuturesLimits.MAX_QUANTITY;
            for (long[] pair : prices) for (long p : pair) most = Math.min(most, FuturesLimits.orderRoom(p, collateral, fl.cap()));
            final long mostNow = most;
            textNum(f -> tr("quantity_max", f.apply(mostNow)), x + 4, y + 2, boxX - 3 - (x + 4), PanelStyle.DIM);
            c.hover(x + 4, y, boxX - 3 - (x + 4), 12, tr("quantity_max_help", n(FuturesLimits.MIN_ORDER), n(FuturesLimits.ORDER_VALUE),
                n(FuturesLimits.MAX_QUANTITY)));
            place(Box.FUT_QTY, boxX, y, 66);
            y += 16;
            long q = Math.min(FuturesLimits.MAX_QUANTITY, c.num(Box.FUT_QTY, 0));
            int[] days = {3, 7};
            long have = v.coins() + v.mailCoins();
            for (int i = 0; i < 2; i++) {
                final int dd = days[i];
                text(tr("contract_days", dd), x + 4, y + 3, 76, PanelStyle.TEXT);
                int bw = (w - 90) / 2;
                for (int side = 0; side < 2; side++) {
                    final boolean isLong = side == 0;
                    // 0.1.10.33: a contract that cannot be opened says why (0.1.10.42: the limits of FuturesLimits too)
                    String why = futureWhy(v, fl, d.id(), isLong, v.day() + dd, prices[i][side], q, collateral, have);
                    int bx = x + 82 + side * (bw + 4);
                    c.button(bx, y, bw, 15, label(tr(isLong ? "long" : "short", n(prices[i][side])), bw), false, why == null,
                        () -> c.act(ExchangePackets.FUTURE, d.id(), 0, 0, dd, (int) Math.min(FuturesLimits.MAX_QUANTITY, c.num(Box.FUT_QTY, 0)), isLong, ""));
                    if (why != null) c.hover(bx, y, bw, 15, why);
                }
                y += 17;
                text(tr("collateral", n(prices[i][0] * q), n(prices[i][1] * q)), x + 82, y, w - 86, PanelStyle.DIM);
                y += 11;
            }
            // 0.1.10.29: the collateral comes from the inventory and the coin account together
            text(tr("pay_from", n(v.coins()), n(v.mailCoins())), x + 4, y, w - 8, PanelStyle.DIM);
            y += 13;
            List<String> help = c.wrap(tr("futures_help"), w - 8);
            int shown = 0;
            for (String line : help) {
                if (y + 8 > top + fh - 3) break;
                c.text(line, x + 4, y, PanelStyle.DIM);
                y += 9;
                shown++;
            }
            c.hidden("futures help lines", shown, help.size());
            if (shown < help.size()) c.hover(x, top, w, 14, tr("futures_help"));
        }
        if (beside) positions(v, px, top, pw, bottom - top, open, collateral, 1);
        else {
            int py = top + fh + 4;
            positions(v, 6, py, W - 12, bottom - py, open, collateral, Math.max(1, (W - 12 - 8) / 200));
        }
    }

    /**
     * 0.1.10.42: why a futures order cannot open now (null: it can), in the order of the server's check
     * ({@link FuturesLimits#check}); a row with 32 lots is left to the server (an order at the price of one of its lots adds to it).
     */
    String futureWhy(ExchangeView v, ExchangeView.FuturesLine fl, String id, boolean isLong, long expiry, long price, long q, long open,
                     long have) {
        if (q < 1) return tr("future_no_quantity");
        int max = FuturesLimits.maxQuantity(price);
        if (q > max) return tr("future_quantity_cap", n(max), n(price));
        ExchangeView.PositionLine row = null;
        for (ExchangeView.PositionLine p : v.positions())
            if (p.commodity().equals(id) && p.isLong() == isLong && p.expiry() == expiry) row = p;
        if (row == null && v.positions().size() >= fl.maxRows()) return tr("future_full", fl.maxRows());
        if (row != null && row.quantity() + q > FuturesLimits.MAX_ROW_QUANTITY) return tr("future_row_full", n(FuturesLimits.MAX_ROW_QUANTITY));
        long need = price * q;
        long room = FuturesLimits.room(open, fl.cap());
        if (fl.cap() >= 0 && need > room) return tr("future_collateral_cap", n(fl.cap()), n(room));
        if (need > have) return tr("future_no_coins", n(need), n(have));
        return null;
    }

    /** 0.1.10.42: a cap in short form (5,000,000 = 5M, 2,500,000 = 2.5M). */
    static String shortNumber(long v) {
        return Quantity.compact(v);
    }

    void positions(ExchangeView v, int px, int py, int pw, int ph, int open, long collateral, int cols) {
        c.panel(px, py, pw, ph);
        // 0.1.10.42: "Positions N/16 - collateral X / 5M"; at a limit the line turns amber and its tooltip says why first
        ExchangeView.FuturesLine fl = v.futures();
        boolean rowsFull = open >= fl.maxRows();
        boolean capFull = fl.cap() >= 0 && collateral >= fl.cap();
        String cap = fl.cap() < 0 ? tr("positions_no_cap") : shortNumber(fl.cap());
        textNum(f -> tr("positions_line", open, fl.maxRows(), f.apply(collateral), cap), px + 4, py + 4, pw - 8,
            rowsFull || capFull ? PanelStyle.WARN : PanelStyle.ACCENT);
        String help = tr("positions_help", fl.maxRows(), n(FuturesLimits.MIN_ORDER), n(FuturesLimits.MAX_QUANTITY),
            fl.cap() < 0 ? tr("positions_no_cap") : n(fl.cap()), fl.maxLots());
        if (capFull) help = tr("positions_cap_full", n(collateral), n(fl.cap())) + " " + help;
        if (rowsFull) help = tr("positions_rows_full", fl.maxRows()) + " " + help;
        c.hover(px, py, pw, 12, help);
        int lines = (v.positions().size() + cols - 1) / cols;
        int rows = Math.max(0, (ph - 16) / 22);
        if (lines > rows) rows = Math.max(0, (ph - 26) / 22);   // room for "+N more"
        int perPage = Math.max(1, rows * cols);
        positionScroll = Math.max(0, Math.min(positionScroll, lines - rows));
        c.wheel(px, py, pw, ph, d -> positionScroll = Math.max(0, positionScroll + d));
        int colW = (pw - 8) / cols;
        int shown = 0;
        for (int i = positionScroll * cols; i < v.positions().size() && shown < perPage && rows > 0; i++, shown++) {
            ExchangeView.PositionLine p = v.positions().get(i);
            int k = i - positionScroll * cols;
            int rx = px + 4 + (k % cols) * colW, ry = py + 16 + (k / cols) * 22;
            c.item(p.commodity(), rx, ry);
            String side = tr(p.isLong() ? "side_long" : "side_short");
            // 0.1.10.42: a row of several lots shows their average price and their number
            String lots = p.lots() > 1 ? " \u00b7 " + tr("position_lots", p.lots()) : "";
            textNum(f -> side + " x" + f.apply(p.quantity()) + " @ " + f.apply(p.price()) + lots, rx + 20, ry, colW - 24, PanelStyle.TEXT);
            long coll = p.collateral();
            textNum(f -> tr("position_value", f.apply(p.valueNow()), Math.max(0, p.expiry() - v.day())), rx + 20, ry + 9, colW - 24,
                p.valueNow() >= coll ? PanelStyle.up() : PanelStyle.down());
            c.hover(rx, ry, colW - 4, 18, tr("position_help", p.lots(), n(p.price()), n(coll), n(p.valueNow())));
        }
        if (rows > 0) more(px + 4, py + ph - 11, pw - 8, v.positions().size() - shown);
        c.hidden("positions (wheel)", shown, v.positions().size());
    }

    // ------------------------------------------------------------------ orders and mail tab

    void orders(ExchangeView v) {
        int top = TOP, bottom = bottom(), half = (W - 18) / 2;
        c.panel(6, top, half, bottom - top);
        text(tr("my_orders"), 10, top + 4, half - 8, PanelStyle.ACCENT);
        int y = top + 18, shown = 0;
        int s0 = first("orders", v.orders().size(), 6, top, half, bottom - top);
        for (int i = s0; i < v.orders().size(); i++) {
            ExchangeView.MyOrder o = v.orders().get(i);
            if (y + 16 > bottom - 2 - (i < v.orders().size() - 1 || s0 > 0 ? 10 : 0)) break;
            c.item(o.commodity(), 10, y);
            String side = tr(o.buy() ? "buy" : "sell");
            // 0.1.10.35: the hours left of a resting order (orders of older versions end with the market day)
            String left = o.secondsLeft() >= 0 ? " \u00b7 " + timeShort(o.secondsLeft()) : "";
            textNum(f -> side + " x" + o.remaining() + " @ " + f.apply(o.price()) + left, 30, y + 4, half - 60 - 30, o.buy() ? PanelStyle.up() : PanelStyle.down());
            final long id = o.id();
            button(6 + half - 60, y + 1, 54, 14, tr("cancel"), () -> c.act(ExchangePackets.CANCEL, "", id, 0, 0, 0, false, ""));
            y += 18;
            shown++;
        }
        more(10, y + 2, half - 8, v.orders().size() - shown);
        c.hidden("orders (wheel)", shown, v.orders().size());
        int x = 12 + half;
        c.panel(x, top, half, bottom - top);
        text(tr("mailbox"), x + 4, top + 4, half - 8, PanelStyle.ACCENT);
        y = top + 18;
        // 0.1.10.29: the coin account: deposit / withdraw (0 = all), bank mode
        text(tr("account_coins", n(v.mailCoins())), x + 4, y, half - 80, PanelStyle.TEXT);
        c.hover(x + 4, y - 2, half - 80, 12, tr("account_help"));
        button(x + half - 70, y - 2, 64, 14, tr("collect"), () -> c.act(ExchangePackets.COLLECT, "", 0, 0, 0, 0, false, ""));
        y += 16;
        int cw = Math.max(36, (half - 20) / 3);
        place(Box.COIN, x + 4, y, cw);
        c.hover(x + 4, y, cw, 12, tr("coin_amount_help"));
        button(x + 8 + cw, y - 1, cw, 14, tr("coin_in"), () -> c.act(ExchangePackets.COIN_IN, "", c.num(Box.COIN, 0), 0, 0, 0, false, ""));
        button(x + 12 + 2 * cw, y - 1, cw, 14, tr("coin_out"), () -> c.act(ExchangePackets.COIN_OUT, "", c.num(Box.COIN, 0), 0, 0, 0, false, ""));
        y += 16;
        button(x + 4, y - 1, half - 8, 14, tr(v.bankMode() ? "bank_on" : "bank_off"), v.bankMode(),
            () -> c.act(ExchangePackets.BANK_MODE, "", 0, 0, 0, 0, !v.bankMode(), ""));
        c.hover(x + 4, y - 1, half - 8, 14, tr("bank_help"));
        y += 18;
        // 0.1.10.33: the mail stops above the UU-matter rows (before, the last line ran into them)
        int uy = bottom - 31;
        shown = 0;
        int m0 = first("mail", v.mail().size(), x, y, half, uy - y);
        for (int i = m0; i < v.mail().size(); i++) {
            ExchangeView.MailLine m = v.mail().get(i);
            if (y + 16 > uy - 2 - (i < v.mail().size() - 1 || m0 > 0 ? 10 : 0)) break;
            c.item(m.item(), x + 4, y);
            int cw2 = rightNum("x", m.count(), x + half - 4, y + 4, (half - 28) / 2, PanelStyle.TEXT);
            text(name(m.item()), x + 24, y + 4, half - 28 - cw2 - 6, PanelStyle.TEXT);
            y += 18;
            shown++;
        }
        more(x + 4, y + 2, half - 8, v.mail().size() - shown);
        c.hidden("mail (wheel)", shown, v.mail().size());
        text(tr("uu_account", n(v.uu())), x + 4, uy, half - 8, PanelStyle.ACCENT);
        button(x + 4, uy + 11, half / 2 - 6, 16, tr("uu_deposit"), () -> c.act(ExchangePackets.UU_IN, "", 0, 0, 0, 0, false, ""));
        button(x + half / 2, uy + 11, half / 2 - 6, 16, tr("uu_withdraw"), () -> c.act(ExchangePackets.UU_OUT, "", 0, 0, 0, 0, false, ""));
    }

    // ------------------------------------------------------------------ treasury tab

    void treasury(ExchangeView v) {
        // 0.1.10.42: the tab shows the treasury or the wealth ranking; 0.1.10.43: or the bonds or the fund
        if (treasuryPage < 0 || treasuryPage >= TREASURY_ORDER.length) treasuryPage = 0;
        int sw = (Math.min(440, W - 12) - 3 * (TREASURY_ORDER.length - 1)) / TREASURY_ORDER.length;
        for (int i = 0; i < TREASURY_ORDER.length; i++) {
            final int page = TREASURY_ORDER[i];
            c.means(PanelCanvas.Meaning.TAB);
            button(6 + i * (sw + 3), TOP, sw, 12, tr("treasury_switch." + page), treasuryPage == page, () -> { treasuryPage = page; c.request(); });
        }
        if (treasuryPage == 1) { ranking(v); return; }
        if (treasuryPage == 2) { bonds(v); return; }
        if (treasuryPage == 3) { fund(v); return; }
        int top = TOP + 15, bottom = bottom(), half = (W - 18) / 2;
        c.panel(6, top, half, bottom - top);
        text(tr("ledger"), 10, top + 4, half - 8, PanelStyle.ACCENT);
        long max = 1, minted = 0, burned = 0;
        for (var l : v.ledger()) { max = Math.max(max, Math.max(l.minted(), l.burned())); minted += l.minted(); burned += l.burned(); }
        int gx = 12, gy = top + 18, gw = half - 12, gh = bottom - top - 62;
        int count = Math.max(1, v.ledger().size());
        double step = gw / (double) count;
        for (int i = 0; i < v.ledger().size(); i++) {
            var l = v.ledger().get(i);
            int bx = gx + (int) (step * i), bw = Math.max(2, (int) (step / 2) - 1);
            int mh = (int) (gh * l.minted() / (double) max), bh = (int) (gh * l.burned() / (double) max);
            c.fill(bx, gy + gh - mh, bx + bw, gy + gh, PanelStyle.up());
            c.fill(bx + bw + 1, gy + gh - bh, bx + 2 * bw + 1, gy + gh, PanelStyle.down());
            c.hover(bx, gy, 2 * bw + 2, gh, tr("ledger_day", l.day() + 1, n(l.minted()), n(l.burned())));
        }
        // 0.1.10.33: the total is cut to the panel (its tooltip has all of it)
        // 0.1.10.35 (item 4): the treasury reserve (fees in; bounty coins paid from it first)
        ExchangeView.ReserveLine rs = v.reserve();
        int rw = text(tr("reserve_line", n(rs.reserve()), n(rs.cap())), 10, bottom - 38, half - 8, PanelStyle.TEXT);
        c.hover(10, bottom - 39, Math.max(1, rw), 10, tr("reserve_help", n(rs.weekIn()), n(rs.weekOut()), n(rs.weekNew())));
        text(tr("ledger_total", n(minted), n(burned), n(minted - burned)), 10, bottom - 26, half - 8, PanelStyle.TEXT);
        text(tr("ledger_help"), 10, bottom - 14, half - 8, PanelStyle.DIM);
        int x = 12 + half;
        c.panel(x, top, half, bottom - top);
        text(tr("stock"), x + 4, top + 4, half - 8, PanelStyle.ACCENT);
        // 0.1.10.33: the stock stops above the three rows at the bottom (before, it ran into them)
        int footer = bottom - 39, y = top + 18, shown = 0;
        int k0 = first("stock", v.stocks().size(), x, top, half, footer - top);
        for (int i = k0; i < v.stocks().size(); i++) {
            ExchangeView.StockLine s = v.stocks().get(i);
            if (y + 16 > footer - 2 - (i < v.stocks().size() - 1 || k0 > 0 ? 10 : 0)) break;
            c.item(s.item(), x + 4, y);
            int cw2 = rightNum("x", s.stock(), x + half - 4, y + 4, (half - 28) / 2, PanelStyle.TEXT);
            text(name(s.item()), x + 24, y + 4, half - 28 - cw2 - 6, PanelStyle.TEXT);
            y += 18;
            shown++;
        }
        more(x + 4, y + 2, half - 8, v.stocks().size() - shown);
        c.hidden("stock (wheel)", shown, v.stocks().size());
        // 0.1.10.28 (X4): the stabiliser and the scrap sink of the last 7 days
        ExchangeView.StabilizerLine st = v.stabilizer();
        String stab = st.enabled()
            ? tr("stabilizer_on", String.format(Locale.ROOT, "%.0f%%", st.factor() * 100), n(st.net7()), n(st.target()))
            : tr("stabilizer_off", n(st.net7()));
        text(stab, x + 4, bottom - 37, half - 8, st.enabled() && st.factor() < 1 ? PanelStyle.WARN : PanelStyle.TEXT);
        c.hover(x + 4, bottom - 38, half - 8, 10, tr("stabilizer_help", n(st.supply()), st.active()));
        text(tr("scrap_week", n(st.scrapIn()), n(st.scrapOut())), x + 4, bottom - 26, half - 8, PanelStyle.DIM);
        long listings = v.markets().stream().filter(r -> !r.system()).count();
        text(tr("listings", listings), x + 4, bottom - 14, half - 8, PanelStyle.DIM);
    }

    // ------------------------------------------------------------------ treasury bonds and fund (0.1.10.43)

    /** "+1,234", "-1,234" or "0". */
    static String signed(long v) { return v > 0 ? "+" + n(v) : v < 0 ? "-" + n(-v) : "0"; }

    /**
     * The treasury bonds: the weekly rate a purchase gets now and the stabiliser behind it, the term, the units, what the
     * purchase costs and earns, the caps on the left; the player's holdings with the early exit on the right.
     */
    void bonds(ExchangeView v) {
        int top = TOP + 15, bottom = bottom(), half = (W - 18) / 2, x0 = 10, cw = half - 8;
        BondFundView.Bonds b = v.bondsFund().bonds();
        c.panel(6, top, half, bottom - top);
        text(tr("bonds.title"), x0, top + 4, cw, PanelStyle.ACCENT);
        labelValue(x0, top + 18, cw, tr("bonds.rate"), BondRules.percent(b.ratePpm()), PanelStyle.ACCENT);
        c.hover(x0, top + 17, cw, 10, tr("bonds.rate_help"));
        text(b.stabilizer() ? tr("bonds.stabilizer", n(b.net7()), n(b.target())) : tr("bonds.stabilizer_off"), x0, top + 29, cw, PanelStyle.DIM);
        int footer = bottom - 38;
        if (!b.enabled()) {
            int y = top + 43, shown = 0;
            List<String> off = c.wrap(tr("bonds.off"), cw);
            for (String line : off) { if (y + 8 > footer - 3) break; c.text(line, x0, y, PanelStyle.DIM); y += 10; shown++; }
            if (shown < off.size()) c.hover(x0, top + 42, cw, Math.max(10, y - top - 42), tr("bonds.off"));   // the lines that do not fit
            c.hidden("bonds off lines", shown, off.size());
        } else {
            int tw = (cw - 3) / 2;
            for (int i = 0; i < BondRules.TERMS.length; i++) {
                final int k = i;
                c.means(PanelCanvas.Meaning.SELECT);
                button(x0 + i * (tw + 3), top + 41, tw, 12, tr("bonds.term", BondRules.TERMS[i]), bondTerm == i, () -> bondTerm = k);
            }
            int term = BondRules.TERMS[Math.max(0, Math.min(BondRules.TERMS.length - 1, bondTerm))];
            int y = top + 57;
            String ul = tr("bonds.units");
            int lw = Math.min(c.width(ul), cw / 3), bw = Math.max(40, Math.min(64, cw / 4));
            int boxW = Math.max(30, Math.min(70, cw - lw - bw - 8));
            text(ul, x0, y + 2, lw, PanelStyle.TEXT);
            place(Box.BOND_UNITS, x0 + lw + 4, y, boxW);
            long units = Math.max(1, Math.min(BondRules.MAX_UNITS, c.num(Box.BOND_UNITS, 1)));
            button(x0 + cw - bw, y, bw, 12, tr("bonds.buy"), () -> c.act(ExchangePackets.BOND_BUY, "", units, 0, term, 0, false, ""));
            c.hover(x0 + cw - bw, y, bw, 12, tr("bonds.buy_help", n(units * BondRules.UNIT), term));
            y += 16;
            long principal = units * BondRules.UNIT;
            labelValue(x0, y, cw, tr("bonds.cost"), n(principal), PanelStyle.TEXT);
            y += 11;
            labelValue(x0, y, cw, tr("bonds.interest", v.day() + term + 1), "+" + n(BondRules.interest(principal, b.ratePpm(), term)), PanelStyle.up());
            y += 11;
            if (y + 8 <= footer - 3) labelValue(x0, y, cw, tr("bonds.room"), n(b.unitsRoom()), b.unitsRoom() > 0 ? PanelStyle.TEXT : PanelStyle.WARN);
        }
        labelValue(x0, footer, cw, tr("bonds.mine"), b.maxPerPlayer() > 0 ? n(b.mine()) + " / " + n(b.maxPerPlayer()) : n(b.mine()), PanelStyle.TEXT);
        labelValue(x0, footer + 12, cw, tr("bonds.all"), b.serverCap() >= 0 ? n(b.outstanding()) + " / " + n(b.serverCap()) : n(b.outstanding()),
            b.serverCap() >= 0 && b.outstanding() >= b.serverCap() ? PanelStyle.WARN : PanelStyle.TEXT);
        c.hover(x0, footer + 11, cw, 10, tr("bonds.all_help"));
        text(tr("bonds.exit_note"), x0, footer + 24, cw, PanelStyle.DIM);

        int x = 12 + half;
        c.panel(x, top, half, bottom - top);
        text(tr("bonds.holdings"), x + 4, top + 4, cw, PanelStyle.ACCENT);
        List<BondFundView.Holding> hs = b.holdings();
        int listEnd = bottom - 16, y = top + 18, shown = 0;
        int ew = Math.max(30, Math.min(56, c.width(tr("bonds.exit")) + 10));
        if (hs.isEmpty()) text(tr("bonds.none"), x + 4, y, cw, PanelStyle.DIM);
        int k0 = first("bonds", hs.size(), x, top, half, listEnd - top);
        long sumP = 0, sumI = 0;
        for (BondFundView.Holding h : hs) { sumP = WealthRules.add(sumP, h.units() * BondRules.UNIT); sumI = WealthRules.add(sumI, h.interest()); }
        for (int i = k0; i < hs.size(); i++) {
            if (y + 20 > listEnd - (i < hs.size() - 1 || k0 > 0 ? 10 : 0)) break;
            BondFundView.Holding h = hs.get(i);
            text(tr("bonds.row", n(h.units()), h.term(), BondRules.percent(h.ratePpm())), x + 4, y, cw - ew - 4, PanelStyle.TEXT);
            text(tr("bonds.row2", h.maturity() + 1, n(h.interest())), x + 4, y + 10, cw - ew - 4, PanelStyle.DIM);
            final long id = h.id();
            long p = h.units() * BondRules.UNIT, pen = BondRules.penalty(p);
            danger(x + half - 4 - ew, y + 2, ew, 14, tr("bonds.exit"), "bond", id, () -> c.act(ExchangePackets.BOND_EXIT, "", id, 0, 0, 0, false, ""));
            c.hover(x + half - 4 - ew, y + 2, ew, 14, tr("bonds.exit_help", n(p - pen), n(pen), n(h.interest())));
            y += 22;
            shown++;
        }
        more(x + 4, y, cw, hs.size() - shown);
        c.hidden("bond holdings (wheel)", shown, hs.size());
        labelValue(x + 4, bottom - 14, cw, tr("bonds.total"), n(sumP) + " +" + n(sumI), PanelStyle.ACCENT);
    }

    /**
     * The treasury fund: the player's units, principal, waiting and booked units, dividends and losses, the units box and the
     * actions, the rules on the left; the fund's invested principal, the stock cost, the investors' share, this week's realised
     * profit and loss so far and the distributed weeks on the right.
     */
    void fund(ExchangeView v) {
        int top = TOP + 15, bottom = bottom(), half = (W - 18) / 2, x0 = 10, cw = half - 8;
        BondFundView.Fund f = v.bondsFund().fund();
        c.panel(6, top, half, bottom - top);
        text(tr("fund.title"), x0, top + 4, cw, PanelStyle.ACCENT);
        int y = top + 18;
        labelValue(x0, y, cw, tr("fund.units"), n(f.units()), PanelStyle.TEXT);
        y += 11;
        labelValue(x0, y, cw, tr("fund.principal"), n(f.principal()), PanelStyle.TEXT);
        c.hover(x0, y - 1, cw, 10, tr("fund.principal_help"));
        y += 11;
        labelValue(x0, y, cw, tr("fund.pending"), n(f.pending()), f.pending() > 0 ? PanelStyle.ACCENT : PanelStyle.TEXT);
        y += 11;
        long booked = f.units() - f.free(), next = Long.MAX_VALUE;
        for (BondFundView.Lot l : f.lots()) if (l.redeemDay() >= 0) next = Math.min(next, l.redeemDay());
        labelValue(x0, y, cw, tr("fund.booked"), booked > 0 ? tr("fund.booked_value", n(booked), next + 1) : "0", PanelStyle.TEXT);
        y += 11;
        labelValue(x0, y, cw, tr("fund.result"), "+" + n(f.paid()) + " / -" + n(f.lost()), PanelStyle.TEXT);
        y += 14;
        String ul = tr("fund.units_box");
        int lw = Math.min(c.width(ul), cw / 3), boxW = Math.max(30, Math.min(70, cw / 3));
        text(ul, x0, y + 2, lw, PanelStyle.TEXT);
        place(Box.FUND_UNITS, x0 + lw + 4, y, boxW);
        long units = Math.max(1, Math.min(FundRules.MAX_UNITS, c.num(Box.FUND_UNITS, 1)));
        int cx = x0 + lw + 4 + boxW + 4;
        textNum(fn -> tr("fund.coins", fn.apply(units * FundRules.UNIT)), cx, y + 2, x0 + cw - cx, PanelStyle.DIM);
        y += 16;
        int bw3 = (cw - 6) / 3;
        button(x0, y, bw3, 14, tr("fund.subscribe"), false, f.enabled(), () -> c.act(ExchangePackets.FUND_SUBSCRIBE, "", units, 0, 0, 0, false, ""));
        c.hover(x0, y, bw3, 14, tr("fund.subscribe_help"));
        button(x0 + bw3 + 3, y, bw3, 14, tr("fund.redeem"), false, f.free() > 0, () -> c.act(ExchangePackets.FUND_REDEEM, "", units, 0, 0, 0, false, ""));
        c.hover(x0 + bw3 + 3, y, bw3, 14, tr("fund.redeem_help"));
        button(x0 + 2 * (bw3 + 3), y, bw3, 14, tr("fund.cancel"), false, f.pending() > 0, () -> c.act(ExchangePackets.FUND_CANCEL, "", 0, 0, 0, 0, false, ""));
        c.hover(x0 + 2 * (bw3 + 3), y, bw3, 14, tr("fund.cancel_help"));
        y += 18;
        List<String> rules = c.wrap(tr(f.enabled() ? "fund.rules" : "fund.off"), cw);
        int shown = 0, rulesTop = y;
        for (String line : rules) { if (y + 8 > bottom - 3) break; c.text(line, x0, y, PanelStyle.DIM); y += 9; shown++; }
        // the lines that do not fit (small windows): the whole text in the tooltip
        if (shown < rules.size()) c.hover(x0, rulesTop - 1, cw, Math.max(10, y - rulesTop), tr(f.enabled() ? "fund.rules" : "fund.off"));
        c.hidden("fund rules lines", shown, rules.size());

        int x = 12 + half;
        c.panel(x, top, half, bottom - top);
        text(tr("fund.results"), x + 4, top + 4, cw, PanelStyle.ACCENT);
        y = top + 18;
        labelValue(x + 4, y, cw, tr("fund.invested"), n(f.invested()), PanelStyle.TEXT);
        c.hover(x + 4, y - 1, cw, 10, tr("fund.invested_help", f.investors(), n(f.allPending())));
        y += 11;
        labelValue(x + 4, y, cw, tr("fund.stock_cost"), n(f.stockCost()), PanelStyle.TEXT);
        y += 11;
        labelValue(x + 4, y, cw, tr("fund.share"), BondRules.percent(f.sharePpm()), PanelStyle.ACCENT);
        c.hover(x + 4, y - 1, cw, 10, tr("fund.share_help"));
        y += 14;
        text(tr("fund.this_week"), x + 4, y, cw, PanelStyle.ACCENT);
        y += 11;
        labelValue(x + 4, y, cw, tr("fund.gain"), "+" + n(f.week(FundRules.SALE_PROFIT) + f.week(FundRules.IMPORT_FEE)), PanelStyle.up());
        c.hover(x + 4, y - 1, cw, 10, tr("fund.gain_help", n(f.week(FundRules.SALE_PROFIT)), n(f.week(FundRules.IMPORT_FEE))));
        y += 11;
        labelValue(x + 4, y, cw, tr("fund.loss"), "-" + n(f.week(FundRules.SALE_LOSS) + f.week(FundRules.BOUNTY_COST)), PanelStyle.down());
        c.hover(x + 4, y - 1, cw, 10, tr("fund.loss_help", n(f.week(FundRules.SALE_LOSS)), n(f.week(FundRules.BOUNTY_COST))));
        y += 14;
        text(tr("fund.history"), x + 4, y, cw, PanelStyle.ACCENT);
        y += 11;
        if (f.weeks().isEmpty()) text(tr("fund.no_history"), x + 4, y, cw, PanelStyle.DIM);
        shown = 0;
        for (BondFundView.Week w : f.weeks()) {
            if (y + 8 > bottom - 3) break;
            labelValue(x + 4, y, cw, tr("fund.week_row", w.week() + 1, signed(w.profit() - w.loss())), signed(w.mine()),
                w.mine() > 0 ? PanelStyle.up() : w.mine() < 0 ? PanelStyle.down() : PanelStyle.TEXT);
            c.hover(x + 4, y - 1, cw, 10, tr("fund.week_help", w.week() + 1, n(w.profit()), n(w.loss()), n(w.invested()), n(w.stockCost()),
                BondRules.percent(w.sharePpm()), n(w.dividends()), n(w.losses()), n(w.kept()), signed(w.mine())));
            y += 10;
            shown++;
        }
        c.hidden("fund weeks", shown, f.weeks().size());
    }

    // ------------------------------------------------------------------ wealth ranking (0.1.10.42)

    /**
     * The wealth ranking of the server: the categories (total assets; this market week's net trade, futures profit and bounty
     * deliveries), the top ten and the viewer's place on the left; the viewer's assets by part and the name switch on the right.
     */
    void ranking(ExchangeView v) {
        int top = TOP + 15, bottom = bottom(), half = (W - 18) / 2;
        RankingView r = v.ranking();
        int cat = Math.max(0, Math.min(WealthRules.CATEGORIES - 1, rankingCategory));
        boolean ready = r.category() == cat;
        c.panel(6, top, half, bottom - top);
        text(tr("ranking.title"), 10, top + 4, half - 8, PanelStyle.ACCENT);
        int bw = (half - 8 - 3 * (WealthRules.CATEGORIES - 1)) / WealthRules.CATEGORIES;
        for (int i = 0; i < WealthRules.CATEGORIES; i++) {
            final int k = i;
            c.means(PanelCanvas.Meaning.TAB);
            button(10 + i * (bw + 3), top + 15, bw, 12, tr("ranking.category." + i), cat == i, () -> { rankingCategory = k; c.request(); });
            c.hover(10 + i * (bw + 3), top + 15, bw, 12, tr("ranking.help." + i));
        }
        int y = top + 31, footer = bottom - 24;
        if (!ready) {
            text(tr("loading"), 10, y, half - 8, PanelStyle.DIM);
        } else if (!r.enabled()) {
            for (String line : c.wrap(tr("ranking.off"), half - 8)) { if (y + 8 > footer) break; c.text(line, 10, y, PanelStyle.DIM); y += 10; }
        } else if (r.top().isEmpty()) {
            text(tr("ranking.empty"), 10, y, half - 8, PanelStyle.DIM);
        } else {
            int shown = 0;
            for (RankingView.Entry e : r.top()) {
                if (y + 9 > footer) break;
                int colour = e.me() ? PanelStyle.ACCENT : PanelStyle.TEXT;
                String place = "#" + e.rank();
                c.text(place, 10, y, colour);
                int vw = rightNum("", e.value(), 6 + half - 4, y, (half - 8) / 2, colour);
                text(e.name().isEmpty() ? tr("ranking.anonymous") : e.name(), 34, y, half - 28 - 8 - vw - 6, e.me() ? colour : PanelStyle.TEXT);
                y += 10;
                shown++;
            }
            c.hidden("ranking places", shown, r.top().size());
        }
        if (ready && r.enabled()) {
            // the own value in the short form when the full one does not fit (the tooltip has it)
            textNum(f -> r.myRank() > 0 ? tr("ranking.mine", r.myRank(), r.players(), f.apply(r.myValue())) : tr("ranking.unranked", r.players()),
                10, bottom - 22, half - 8, PanelStyle.ACCENT);
        }
        text(tr("ranking.note"), 10, bottom - 11, half - 8, PanelStyle.DIM);

        int x = 12 + half;
        c.panel(x, top, half, bottom - top);
        text(tr("ranking.assets"), x + 4, top + 4, half - 8, PanelStyle.ACCENT);
        y = top + 18;
        int hideY = bottom - 18;
        if (ready && r.enabled()) {
            if (cat == WealthRules.TOTAL && r.parts().size() == WealthRules.PARTS) {
                for (int i = 0; i < WealthRules.PARTS; i++) {
                    labelValue(x + 4, y, half - 8, tr("ranking.part." + i), n(r.parts().get(i)), PanelStyle.TEXT);
                    c.hover(x + 4, y - 1, half - 8, 10, tr("ranking.part_help." + i));
                    y += 10;
                }
                labelValue(x + 4, y + 2, half - 8, tr("ranking.part_total"), n(r.myValue()), PanelStyle.ACCENT);
                y += 16;
            } else {
                labelValue(x + 4, y, half - 8, tr("ranking.category." + cat), n(r.myValue()), r.myValue() < 0 ? PanelStyle.down() : PanelStyle.ACCENT);
                y += 14;
            }
            List<String> help = c.wrap(tr("ranking.help." + cat), half - 8);
            int shown = 0;
            for (String line : help) {
                if (y + 8 > hideY - 3) break;
                c.text(line, x + 4, y, PanelStyle.DIM);
                y += 9;
                shown++;
            }
            c.hidden("ranking help lines", shown, help.size());
            boolean hidden = r.hidden();
            button(x + 4, hideY, half - 8, 14, tr(hidden ? "ranking.hidden_on" : "ranking.hidden_off"), hidden,
                () -> c.act(ExchangePackets.RANKING_HIDE, "", 0, 0, 0, 0, !hidden, ""));
            c.hover(x + 4, hideY, half - 8, 14, tr("ranking.hide_help"));
        }
    }

    // ------------------------------------------------------------------ sell page (0.1.10.25, X1)

    void sell(ExchangeView v) {
        int top = SELL_TOP, bottom = bottom(), lw = 9 * 18 + 12;
        // left: the box and the inventory (the slots themselves are drawn by the screen on top)
        text(tr("box.title"), BOX_LEFT, top + 4, lw - 12, PanelStyle.ACCENT);
        for (int i = 0; i < 18; i++) c.slot(boxSlotX(i), boxSlotY(i));
        int by = boxTop() + 2 * 18 + 4, half = (lw - 16) / 2;
        c.means(PanelCanvas.Meaning.SLOT);
        button(BOX_LEFT, by, half, 14, tr("box.fill"), () -> c.act(ExchangePackets.BOX_FILL, "", 0, 0, 0, 0, false, ""));
        c.hover(BOX_LEFT, by, half, 14, tr("box.fill_help"));
        c.means(PanelCanvas.Meaning.SLOT);
        button(BOX_LEFT + half + 4, by, half, 14, tr("box.return"), () -> c.act(ExchangePackets.BOX_RETURN, "", 0, 0, 0, 0, false, ""));
        text(tr("box.inventory"), BOX_LEFT, invTop() - 11, lw - 12, PanelStyle.DIM);
        for (int i = 0; i < 36; i++) c.slot(invSlotX(i), invSlotY(i));

        // right: the quote, the actions and the auction orders
        int x = 6 + lw + 6, w = W - x - 6;
        int need = 27 + (v.box().isEmpty() ? c.wrap(tr("box.empty"), w - 8).size() * 10 : v.box().size() * 18) + 60;
        int quoteH = Math.max(120, Math.min(need, bottom - top - 4 - 48));
        c.panel(x, top, w, quoteH);
        int fy = top + quoteH - 56;
        long[] totals = quoteLines(v, v.box(), x, top, w, fy, "box.quote", true);
        g_footer(v, x, w, fy, totals, tr("box.allowance"),
            v.allowance() < 0 ? tr("box.unlimited") : n(v.allowance()), ExchangePackets.BOX_SELL, tr("box.sell_now_help"));

        int ay = top + quoteH + 4;
        c.panel(x, ay, w, bottom - ay);
        text(tr("auction.title"), x + 4, ay + 4, w - 8, PanelStyle.ACCENT);
        int row = ay + 16, shown = 0;
        if (v.auctions().isEmpty()) text(tr("auction.none"), x + 4, row, w - 8, PanelStyle.DIM);
        int a0 = first("auctions", v.auctions().size(), x, ay, w, bottom - ay);
        for (int i = a0; i < v.auctions().size(); i++) {
            ExchangeView.AuctionLine a = v.auctions().get(i);
            if (row + 10 > bottom - 2 - (i < v.auctions().size() - 1 || a0 > 0 ? 10 : 0)) break;
            textNum(f -> tr("auction.line", name(a.item()), f.apply(a.quantity()), a.minPercent(), f.apply(a.estQuantity()), f.apply(a.estCoins())),
                x + 4, row, w - 60, PanelStyle.TEXT);
            final long id = a.id();
            button(x + w - 52, row - 2, 48, 12, tr("auction.cancel"), () -> c.act(ExchangePackets.AUCTION_CANCEL, "", id, 0, 0, 0, false, ""));
            row += 13;
            shown++;
        }
        if (!v.auctions().isEmpty()) more(x + 4, row, w - 8, v.auctions().size() - shown);
        c.hidden("auction orders (wheel)", shown, v.auctions().size());
    }

    /**
     * The quote lines of the sell box or the settlement container from {@code top + 27} down to the footer row {@code fy}:
     * 0.1.10.33: the lines that fit and "+N more" (before, the last line ran into the total row); the totals count every
     * line. Returns {coins now, coins at the auction}.
     */
    long[] quoteLines(ExchangeView v, List<ExchangeView.BoxLine> lines, int x, int top, int w, int fy, String titleKey, boolean emptyHelp) {
        text(tr(titleKey), x + 4, top + 4, w - 8, PanelStyle.ACCENT);
        int cQty = x + w * 45 / 100, cNow = x + w * 70 / 100, cAuc = x + w - 6;
        String hq = tr("box.qty"), hn = tr("box.now"), ha = tr("box.auction");
        right(fitText(hq, cQty - x - 28), cQty, top + 16, PanelStyle.DIM);
        right(fitText(hn, cNow - cQty - 6), cNow, top + 16, PanelStyle.DIM);
        right(fitText(ha, cAuc - cNow - 6), cAuc, top + 16, PanelStyle.DIM);
        int y = top + 27;
        long nowCoins = 0, aucCoins = 0;
        long[] min = minimum();
        long[] allowance = {v.allowance() < 0 ? Long.MAX_VALUE : v.allowance()};
        if (lines.isEmpty() && emptyHelp) {
            for (String line : c.wrap(tr("box.empty"), w - 8)) {
                if (y + 8 > fy - 4) break;
                c.text(line, x + 4, y, PanelStyle.DIM);
                y += 10;
            }
        }
        int shown = 0;
        int q0 = first(titleKey, lines.size(), x, top + 24, w, fy - 4 - (top + 24));
        boolean full = false;
        for (int i = 0; i < lines.size(); i++) {
            ExchangeView.BoxLine l = lines.get(i);
            MinPrice.Quote q = nowQuote(v, l, min, allowance);
            nowCoins += q.coins();
            aucCoins += l.auctionCoins();
            boolean last = i == lines.size() - 1;
            if (i < q0 || full) continue;
            if (y + 12 > fy - 4 - (last && q0 == 0 ? 0 : 10)) { full = true; continue; }
            c.item(l.id(), x + 4, y - 4);
            int qtyW = rightNum("", l.quantity(), cQty, y, (cQty - x - 24) / 2, PanelStyle.TEXT);
            text(name(l.id()), x + 24, y, cQty - qtyW - 4 - (x + 24), PanelStyle.TEXT);
            // 0.1.10.33: "sold: coins" with compact numbers when the column is narrow (before, the digits were cut)
            right(column(q.quantity() < l.quantity(), q.quantity(), q.coins(), cNow - cQty - 6), cNow, y, q.quantity() < l.quantity() ? PanelStyle.WARN : PanelStyle.up());
            right(column(l.auctionQuantity() < l.quantity(), l.auctionQuantity(), l.auctionCoins(), cAuc - cNow - 6), cAuc, y,
                l.auctionQuantity() < l.quantity() ? PanelStyle.WARN : PanelStyle.up());
            c.hover(x + 2, y - 4, w - 4, 16, tr("box.line_help", n(l.quantity()), n(q.quantity()), n(q.coins()), n(l.auctionQuantity()),
                n(l.auctionCoins())) + " | " + tr("box.item_prices", n(Math.round(q.last())), n(Math.round(q.next()))));
            y += 18;
            shown++;
        }
        if (shown < lines.size()) more(x + 24, y - 1, w - 28, lines.size() - shown);
        c.hidden(titleKey + " lines (wheel)", shown, lines.size());
        return new long[] {nowCoins, aucCoins};
    }

    /** A quote column: "quantity: coins" when not all sell, else "coins"; full numbers, else compact, else only the coins. */
    String column(boolean part, long quantity, long coins, int w) {
        String full = (part ? n(quantity) + ": " : "") + n(coins);
        if (c.width(full) <= w) return full;
        String compact = (part ? Quantity.compact(quantity) + ": " : "") + Quantity.compact(coins);
        if (c.width(compact) <= w) return compact;
        return fitText(Quantity.compact(coins), w);
    }

    /** The footer of the sell and settlement quotes: totals, one value row, the minimum row and the two sale buttons. */
    void g_footer(ExchangeView v, int x, int w, int fy, long[] totals, String rowLabel, String rowValue, int sellKind, String nowHelp) {
        int cNow = x + w * 70 / 100, cAuc = x + w - 6;
        c.fill(x + 2, fy - 3, x + w - 2, fy - 2, PanelStyle.PANEL_LINE);
        String tn = n(totals[0]), ta = n(totals[1]);
        right(fitText(tn, cNow - x - 60), cNow, fy, PanelStyle.TEXT);
        right(fitText(ta, cAuc - cNow - 6), cAuc, fy, PanelStyle.TEXT);
        text(tr("box.total"), x + 4, fy, cNow - c.width(tn) - 4 - (x + 4), PanelStyle.DIM);
        labelValue(x + 4, fy + 11, w - 8, rowLabel, rowValue, PanelStyle.TEXT);
        long[] mr = minRow(x, fy + 22, w);
        int bw = (w - 12) / 2;
        button(x + 4, fy + 38, bw, 16, tr("box.sell_now"), () -> c.act(sellKind, "", mr[0], scrapRest ? 1 : 0, (int) mr[1], 0, false, ""));
        c.hover(x + 4, fy + 38, bw, 16, nowHelp);
        button(x + 8 + bw, fy + 38, bw, 16, tr("box.sell_auction"), () -> c.act(sellKind, "", mr[0], 0, (int) mr[1], 0, true, ""));
        c.hover(x + 8 + bw, fy + 38, bw, 16, tr("box.sell_auction_help"));
    }

    /** 0.1.10.29: the page's minimum as {coins, percent} (one of them 0). */
    long[] minimum() {
        long value = c.num(Box.MIN, 0);
        return minCoins ? new long[] {value, 0} : new long[] {0, Math.min(MinPrice.MAX_PERCENT, value)};
    }

    /**
     * 0.1.10.29: the minimum row of the sell and settlement pages: the box (coins or percent), the unit toggle and the scrap toggle;
     * returns the minimum as the action fields {coins (a), percent (c)}.
     */
    long[] minRow(int x, int y, int w) {
        int boxX = x + w - 4 - 56, toggleX = boxX - 2 - 14, room = toggleX - 6 - x,
            scrapW = Math.max(Math.min(96, Math.max(40, (toggleX - x) / 2)), Math.min(c.width(tr("scrap_off")) + 8, room * 2 / 3)), scrapX = toggleX - 6 - scrapW;
        text(tr(minCoins ? "box.min_coins" : "box.min"), x + 4, y + 2, scrapX - 4 - (x + 4), PanelStyle.DIM);
        place(Box.MIN, boxX, y, 56);
        c.means(PanelCanvas.Meaning.TOGGLE);
        button(toggleX, y, 14, 13, minCoins ? "c" : "%", minCoins, () -> {
            minCoins = !minCoins;
            c.range(Box.MIN, 0, minCoins ? MAX_COINS : MinPrice.MAX_PERCENT);
            c.set(Box.MIN, 0);
        });
        c.hover(toggleX, y, 14, 13, tr("box.min_toggle_help"));
        c.hover(boxX, y, 56, 13, tr("box.min_help"));
        c.means(PanelCanvas.Meaning.TOGGLE);
        button(scrapX, y, scrapW, 13, tr(scrapRest ? "scrap_on" : "scrap_off"), scrapRest, () -> scrapRest = !scrapRest);
        c.hover(scrapX, y, scrapW, 13, tr("scrap_help"));
        return minimum();
    }

    /**
     * 0.1.10.29: the instant sale of a quote line at the page's minimum, from the line's curve (the allowance as the earlier lines
     * leave it, in the order the server sells them); the server's own quote (limit 1) when the view has no curve.
     */
    MinPrice.Quote nowQuote(ExchangeView v, ExchangeView.BoxLine l, long[] min, long[] allowance) {
        ExchangeView.CurveLine cv = ExchangeView.CurveLine.find(v.curves(), l.id());
        if (cv == null) return new MinPrice.Quote(l.nowQuantity(), l.nowCoins(), 0, 0);
        long limit = min[0] > 0 ? min[0] : MinPrice.limit(cv.unit(), true, min[1]);
        MinPrice.Quote q = MinPrice.quote(cv.curve(), cv.mine(), cv.pressure(), limit, l.quantity(), allowance[0]);
        if (allowance[0] != Long.MAX_VALUE) allowance[0] = Math.max(0, allowance[0] - q.coins());
        return q;
    }

    // ------------------------------------------------------------------ settlement page (0.1.10.27, X2)

    void settlement(ExchangeView v) {
        int top = SELL_TOP, bottom = bottom(), lw = 9 * 18 + 12;
        ExchangeView.SettleView st = v.settle();
        text(tr("settle.title"), BOX_LEFT, top + 4, lw - 12, PanelStyle.ACCENT);
        c.slot(BOX_LEFT, boxTop());
        text(tr("settle.kind." + Math.max(0, Math.min(3, st.kind()))), BOX_LEFT + 22, boxTop() + 4, lw - 34, st.kind() == 0 ? PanelStyle.DIM : PanelStyle.TEXT);
        int hy = boxTop() + 22;
        List<String> help = c.wrap(tr("settle.help"), lw - 12);
        int shownHelp = 0;
        for (String line : help) {
            if (hy + 8 > invTop() - 14) break;
            c.text(line, BOX_LEFT, hy, PanelStyle.DIM);
            hy += 10;
            shownHelp++;
        }
        c.hidden("settlement help lines", shownHelp, help.size());
        if (shownHelp < help.size()) c.hover(BOX_LEFT, boxTop() + 20, lw - 12, Math.max(1, hy - boxTop() - 20), tr("settle.help"));
        text(tr("box.inventory"), BOX_LEFT, invTop() - 11, lw - 12, PanelStyle.DIM);
        for (int i = 0; i < 36; i++) c.slot(invSlotX(i), invSlotY(i));

        int x = 6 + lw + 6, w = W - x - 6;
        // 0.1.10.33: the quote gets what its lines need, at most 3/5, and leaves the deliveries room for three targets
        int need = 27 + Math.max(1, st.lines().size()) * 18 + 60;
        int lowerNeed = 18 + (st.coins() > 0 ? 16 : 0) + 17 + 12 + Math.max(1, Math.min(3, st.targets().size())) * 16 + 4;
        int quoteH = Math.max(120, Math.min(need, Math.min((bottom - top) * 3 / 5, bottom - top - 4 - lowerNeed)));
        c.panel(x, top, w, quoteH);
        int fy = top + quoteH - 56;
        if (st.lines().isEmpty()) text(tr(st.kind() == 0 ? "settle.empty" : "settle.no_commodity"), x + 4, top + 27, w - 8, PanelStyle.DIM);
        long[] totals = quoteLines(v, st.lines(), x, top, w, fy, "settle.quote", false);
        g_footer(v, x, w, fy, totals, tr("settle.other"), n(st.other()), ExchangePackets.SETTLE_SELL, tr("settle.sell_now_help"));

        // deliveries, UU-matter, buying into the container
        int ay = top + quoteH + 4;
        c.panel(x, ay, w, bottom - ay);
        text(tr("settle.uu", n(st.uu())), x + 4, ay + 5, w - 8 - 92, st.uu() > 0 ? PanelStyle.TEXT : PanelStyle.DIM);
        button(x + w - 92, ay + 2, 88, 13, tr("settle.uu_in"), () -> c.act(ExchangePackets.SETTLE_UU, "", 0, 0, 0, 0, false, ""));
        int by = ay + 18;
        if (st.coins() > 0) {
            // 0.1.10.29: the coins of the container onto the coin account
            text(tr("settle.coins", n(st.coins())), x + 4, by + 3, w - 8 - 92, PanelStyle.TEXT);
            button(x + w - 92, by, 88, 13, tr("settle.coins_in"), () -> c.act(ExchangePackets.SETTLE_COINS, "", 0, 0, 0, 0, false, ""));
            by += 16;
        }
        int bx = x + w - 4 - 64, qx = bx - 4 - 44, prx = qx - 4 - 60;
        text(tr("settle.buy", name(selected.isEmpty() ? "minecraft:air" : selected)), x + 4, by + 3, prx - 4 - (x + 4), PanelStyle.TEXT);
        c.hover(x + 4, by, Math.max(1, prx - 4 - (x + 4)), 12, tr("settle.buy_help"));
        button(bx, by, 64, 13, tr("settle.buy_go"), () -> {
            if (!selected.isEmpty()) c.act(ExchangePackets.SETTLE_BUY, selected, c.num(Box.PRICE, 1), 0, 0,
                (int) Math.max(1, Math.min(ExchangeService.MAX_QUANTITY, c.num(Box.QTY, 1))), true, "");
        });
        place(Box.QTY, qx, by, 44);
        place(Box.PRICE, prx, by, 60);
        c.hover(prx, by, 60, 12, tr("settle.limit_help"));
        int ty = by + 17;
        text(tr("settle.targets"), x + 4, ty, w - 8, PanelStyle.ACCENT);
        ty += 12;
        if (st.targets().isEmpty()) text(tr("settle.no_targets"), x + 4, ty, w - 8, PanelStyle.DIM);
        int shown = 0;
        int t0 = first("targets", st.targets().size(), x, ty - 4, w, bottom - ty + 4);
        for (int i = t0; i < st.targets().size(); i++) {
            ExchangeView.SettleTarget t = st.targets().get(i);
            if (ty + 12 > bottom - 2 - (i < st.targets().size() - 1 || t0 > 0 ? 10 : 0)) break;
            c.item(t.item(), x + 4, ty - 4);
            textNum(f -> tr(t.type() == 0 ? "settle.target_bounty" : "settle.target_commission", name(t.item()), f.apply(t.count())), x + 24, ty, w - 90,
                PanelStyle.TEXT);
            final long id = t.id();
            final int count = (int) Math.min(Integer.MAX_VALUE, t.count());
            final boolean bounty = t.type() == 0;
            button(x + w - 62, ty - 2, 58, 13, tr("deliver"),
                () -> c.act(bounty ? ExchangePackets.SETTLE_BOUNTY : ExchangePackets.SETTLE_COMMISSION, "", id, 0, 0, count, false, ""));
            ty += 16;
            shown++;
        }
        if (!st.targets().isEmpty()) more(x + 24, ty - 2, w - 28, st.targets().size() - shown);
        c.hidden("settlement targets (wheel)", shown, st.targets().size());
    }

    // ------------------------------------------------------------------ 0.1.10.26 (X3): bounties tab

    static final int[] TIER_COLOR = {0xFF57606A, 0xFF1F6FEB, 0xFFBB8009};

    /**
     * 0.1.10.33: a bounty row has its rewards on the first line (before: right half, not drawn under 534 px) and its needs on
     * one or two lines below, unfinished first, then "+N" with all of them in the tooltip (before, the needs that did not fit
     * in half the row were left out without a sign: the third need of a bounty could not be seen). Under 560 px the side panel
     * becomes the tooltip of the board title.
     */
    void bounties(ExchangeView v) {
        int top = TOP, bottom = bottom();
        int sideW = W >= 560 ? Math.max(170, Math.min(230, W / 4)) : 0;
        int listW = W - 12 - (sideW > 0 ? sideW + 6 : 0);
        c.panel(6, top, listW, bottom - top);
        ExchangeView.BountyBudget q = v.budget();
        // 0.1.10.34: the refresh of the unclaimed NORMAL requests, at the right of the title row
        String refresh = q.refreshable() <= 0 ? tr("bounty.refresh_none") : q.refreshCost() < 0 ? tr("bounty.refresh_used")
            : q.refreshWait() > 0 ? tr("bounty.refresh_wait", clock(q.refreshWait())) : tr("bounty.refresh", n(q.refreshCost()));
        int refreshW = Math.min(Math.max(48, c.width(refresh) + 8), Math.max(48, listW / 3));
        int refreshX = 6 + listW - 4 - refreshW;
        boolean canRefresh = q.refreshable() > 0 && q.refreshCost() >= 0 && q.refreshWait() <= 0;
        button(refreshX, top + 2, refreshW, 12, refresh, false, canRefresh,
            () -> c.act(ExchangePackets.BOUNTY_REFRESH, "", 0, 0, 0, 0, false, ""));
        c.hover(refreshX, top + 2, refreshW, 12, tr("bounty.refresh_help", q.refreshable(), q.refreshesLeft(), n(Math.max(0, q.refreshCost()))));
        String title = tr("bounty.board");
        int tw0 = text(title, 10, top + 4, refreshX - 6 - 10, PanelStyle.ACCENT);
        String[] budget = {
            tr("bounty.budget_advanced", n(q.advancedIssued()), n(q.advancedCap())),
            tr("bounty.budget_special", n(q.specialIssued()), n(q.specialCap())),
            tr("bounty.budget_uu", n(q.uuIssued()), n(q.uuCap())),
            tr("bounty.vault", q.vaultTypes(), n(q.vaultItems())),
            tr("bounty.players", q.active(), q.online()),
            tr("bounty.posted", q.postedToday(), q.dailyPosts(), q.openNormal(), q.target()),
            q.nextRefill() >= 0 ? tr("bounty.next_refill", clock(q.nextRefill())) : tr("bounty.no_refill")};
        if (sideW == 0) {
            String b = tr("bounty.budget");
            int bw = c.width(b);
            if (10 + tw0 + 12 + bw <= refreshX - 6) {
                right(b, refreshX - 6, top + 4, PanelStyle.DIM);
                c.hover(refreshX - 6 - bw, top + 3, bw, 10, String.join(" | ", budget) + " | " + tr("bounty.budget_help") + " | " + tr("bounty.help"));
            }
        }
        List<ExchangeView.BountyLine> list = v.bounties();
        if (list.isEmpty()) text(tr("bounty.none"), 10, top + 20, listW - 8, PanelStyle.DIM);
        bountyScroll = Math.max(0, Math.min(bountyScroll, list.size() - 1));
        c.wheel(6, top, listW, bottom - top, d -> bountyScroll = Math.max(0, bountyScroll + d));
        int buttonX = 6 + listW - 64;
        int y = top + 16, shown = 0;
        for (int i = bountyScroll; i < list.size(); i++) {
            int h = bountyRow(v, list.get(i), y, listW, buttonX, bottom, shown % 2 == 0);
            if (h <= 0) break;
            y += h;
            shown++;
        }
        if (bountyScroll + shown < list.size()) more(10, bottom - 11, listW - 8, list.size() - bountyScroll - shown);
        c.hidden("bounties (wheel)", shown, list.size() - bountyScroll);
        if (sideW > 0) {
            int x = W - sideW - 6;
            c.panel(x, top, sideW, bottom - top);
            text(tr("bounty.budget"), x + 4, top + 4, sideW - 8, PanelStyle.ACCENT);
            int by = top + 18;
            for (String line : budget) {
                text(line, x + 4, by, sideW - 8, PanelStyle.TEXT);
                by += 11;
            }
            c.hover(x, top + 16, sideW, budget.length * 11 + 2, tr("bounty.budget_help"));
            by += 6;
            List<String> help = c.wrap(tr("bounty.help"), sideW - 8);
            int shownHelp = 0;
            for (String line : help) {
                if (by + 8 > bottom - 3) break;
                c.text(line, x + 4, by, PanelStyle.DIM);
                by += 10;
                shownHelp++;
            }
            c.hidden("bounty help lines", shownHelp, help.size());
        }
    }

    /**
     * One bounty row from {@code y}; returns its height, or 0 when it does not fit above {@code bottom} (leaving room for
     * "+N more"). The first line (16 px: tier, info, rewards with their icons, the button) and one or two lines of needs.
     */
    int bountyRow(ExchangeView v, ExchangeView.BountyLine b, int y, int listW, int buttonX, int bottom, boolean even) {
        // needs: unfinished first, wrapped on up to two lines before the button, then "+N"
        List<ExchangeView.NeedLine> needs = new ArrayList<>();
        for (ExchangeView.NeedLine nl : b.needs()) if (nl.delivered() < nl.count()) needs.add(nl);
        for (ExchangeView.NeedLine nl : b.needs()) if (nl.delivered() >= nl.count()) needs.add(nl);
        int needEnd = buttonX - 6;
        int[] lineOf = new int[needs.size()], xOf = new int[needs.size()];
        int line = 0, nx = 10, placed = 0;
        for (int k = 0; k < needs.size(); k++) {
            ExchangeView.NeedLine nl = needs.get(k);
            int w = 18 + c.width(n(nl.delivered()) + "/" + n(nl.count()));
            int reserve = line == 1 && k < needs.size() - 1 ? 6 + c.width("+" + (needs.size() - k)) : 0;
            if (nx + w + reserve > needEnd && nx > 10) {
                if (line == 1) break;
                line++;
                nx = 10;
                reserve = k < needs.size() - 1 ? 6 + c.width("+" + (needs.size() - k)) : 0;
                if (nx + w + reserve > needEnd) break;
            }
            lineOf[k] = line;
            xOf[k] = nx;
            nx += w + 6;
            placed++;
        }
        int lines = placed == 0 ? 1 : lineOf[placed - 1] + 1;
        int rowH = 16 + lines * 18;
        if (y + rowH > bottom - 2 - 11) return 0;
        c.fill(7, y, 6 + listW - 1, y + rowH - 1, even ? 0x10FFFFFF : 0);
        int tier = Math.max(0, Math.min(2, b.tier()));
        String tierName = tr("bounty.tier." + tier);
        int tw = c.width(tierName) + 6;
        c.fill(10, y + 2, 10 + tw, y + 12, TIER_COLOR[tier]);
        c.text(tierName, 13, y + 3, 0xFFFFFFFF);
        // 0.1.10.34: the tier badge also explains the rarity and the rush bonus
        c.hover(10, y + 2, tw, 10, tr("bounty.tier_help." + tier) + " | " + tr("bounty.rarity_help")
            + (b.rush() > 0 ? " | " + tr("bounty.rush_help", b.rush()) : ""));
        long count = 0, done = 0;
        for (ExchangeView.NeedLine nl : b.needs()) { count += nl.count(); done += Math.min(nl.delivered(), nl.count()); }
        StringBuilder info = new StringBuilder(tr("days_left", Math.max(0, b.expiry() - v.day())));
        // 0.1.10.34: the rarity (its range of days), the rush bonus and the claim
        info.append(" \u00b7 ").append(tr("bounty.rarity." + Math.max(0, Math.min(3, b.rarity()))));
        if (b.rush() > 0) info.append(" \u00b7 ").append(tr("bounty.rush", b.rush()));
        if (b.claim() == ExchangeView.CLAIM_MINE) info.append(" \u00b7 ").append(tr("bounty.claimed_mine"));
        else if (b.claim() != ExchangeView.CLAIM_NONE) info.append(" \u00b7 ").append(tr("bounty.claimed_by", b.claimName()));
        info.append(" \u00b7 ").append(count <= 0 ? 0 : done * 100 / count).append('%');
        if (b.split() == 1) info.append(" \u00b7 ").append(tr("bounty.shared"));
        if (b.contributors() > 0) info.append(" \u00b7 ").append(tr("bounty.contributors", b.contributors()));
        // rewards: the right part of the first line, before the button; the info gets the rest (at least its days)
        String rl = tr("bounty.reward");
        int rewardsW = c.width(rl) + 4;
        for (ExchangeView.RewardLine r : b.rewards()) rewardsW += rewardWidth(r) + 6;
        int infoX = 16 + tw, minInfo = Math.min(c.width(info.toString()), c.width(tr("days_left", 99)) + 4);
        int rEnd = buttonX - 6;
        int rx = Math.max(infoX + minInfo + 8, rEnd - rewardsW);
        text(info.toString(), infoX, y + 4, rx - 8 - infoX, PanelStyle.DIM);
        if (b.split() == 1) c.hover(infoX, y + 3, Math.max(1, rx - 8 - infoX), 10, tr("bounty.shared_help"));
        int lx = rx;
        if (lx + c.width(rl) <= rEnd) { c.text(rl, lx, y + 4, PanelStyle.WARN); lx += c.width(rl) + 4; }
        List<String> tips = new ArrayList<>();
        for (ExchangeView.RewardLine r : b.rewards()) {
            String source = tr("bounty.source." + Math.max(0, Math.min(3, r.source())));
            String paid = r.paid() > 0 ? "  " + tr("bounty.paid", n(r.paid()), n(r.amount())) : "";
            tips.add((r.kind() == 1 ? name(r.item()) + " " : "") + rewardAmount(r) + " (" + source + ")" + paid);
        }
        int drawn = 0;
        for (ExchangeView.RewardLine r : b.rewards()) {
            int rw = rewardWidth(r);
            int rest = b.rewards().size() - drawn - 1;
            int reserve = rest > 0 ? 6 + c.width("+" + rest) : 0;
            if (lx + rw + reserve > rEnd) break;
            String amount = rewardAmount(r);
            if (r.kind() == 1) {
                c.item(r.item(), lx, y);
                c.text(amount, lx + 17, y + 4, PanelStyle.WARN);
            } else {
                c.text(amount, lx, y + 4, PanelStyle.WARN);
            }
            c.hover(lx, y, rw, 16, tips.get(drawn));
            lx += rw + 6;
            drawn++;
        }
        if (drawn < b.rewards().size()) {
            String plus = "+" + (b.rewards().size() - drawn);
            if (lx + c.width(plus) <= rEnd) {
                c.text(plus, lx, y + 4, PanelStyle.WARN);
                c.hover(lx, y + 3, c.width(plus), 10, String.join(" | ", tips.subList(drawn, tips.size())));
            }
            c.hidden("bounty rewards", drawn, b.rewards().size());
        }
        // needs
        StringBuilder all = new StringBuilder();
        for (ExchangeView.NeedLine nl : needs)
            all.append(all.length() == 0 ? "" : " | ").append(name(nl.item())).append("  ").append(n(nl.delivered())).append('/').append(n(nl.count()));
        int lastX = 10;
        for (int k = 0; k < placed; k++) {
            ExchangeView.NeedLine nl = needs.get(k);
            String cnt = n(nl.delivered()) + "/" + n(nl.count());
            int ny = y + 16 + lineOf[k] * 18;
            c.item(nl.item(), xOf[k], ny);
            c.text(cnt, xOf[k] + 18, ny + 5, nl.delivered() >= nl.count() ? PanelStyle.up() : PanelStyle.TEXT);
            c.hover(xOf[k], ny, 18 + c.width(cnt), 16, name(nl.item()) + "  " + cnt + accepts(nl));
            if (lineOf[k] == lines - 1) lastX = xOf[k] + 18 + c.width(cnt);
        }
        if (placed < needs.size()) {
            String plus = "+" + (needs.size() - placed);
            int ny = y + 16 + (lines - 1) * 18;
            int px = lastX + 6;
            c.text(plus, px, ny + 5, PanelStyle.WARN);
            c.hover(px, ny, c.width(plus), 16, all.toString());
            lastX = px + c.width(plus);
            c.hidden("bounty needs", placed, needs.size());
        }
        // deliver; this player's part at the right of the last needs line (under the button)
        final long id = b.id();
        // 0.1.10.34: another player's claim: only they and their team deliver
        boolean other = b.claim() == ExchangeView.CLAIM_OTHER;
        button(buttonX, y + 2, 58, 13, tr("deliver"), false, !other, () -> c.act(ExchangePackets.BOUNTY_DELIVER, "", id, 0, 0, 0, false, ""));
        c.hover(buttonX, y + 2, 58, 13, (other ? tr("bounty.claimed_help", b.claimName()) + " | " : "") + tr("bounty.deliver_help")
            + (all.length() > 0 ? " | " + all : ""));
        // 0.1.10.34: claim / abandon under the deliver button, or who claimed it
        boolean claimControl = false;
        if (b.claim() == ExchangeView.CLAIM_MINE) {
            danger(buttonX, y + 18, 58, 13, tr("bounty.abandon"), "bounty", id, () -> c.act(ExchangePackets.BOUNTY_ABANDON, "", id, 0, 0, 0, false, ""));
            c.hover(buttonX, y + 18, 58, 13, tr("bounty.abandon_help"));
            claimControl = true;
        } else if (b.claim() != ExchangeView.CLAIM_NONE) {
            String who = fitText(b.claimName(), 58);
            c.text(who, buttonX + 58 - c.width(who), y + 21, b.claim() == ExchangeView.CLAIM_TEAM ? PanelStyle.TEXT : PanelStyle.DIM);
            c.hover(buttonX, y + 19, 58, 10, tr(b.claim() == ExchangeView.CLAIM_TEAM ? "bounty.claimed_team_help" : "bounty.claimed_help", b.claimName()));
            claimControl = true;
        } else if (b.tier() != 2) {
            boolean may = b.claimNote().isEmpty();
            button(buttonX, y + 18, 58, 13, tr("bounty.claim"), false, may, () -> c.act(ExchangePackets.BOUNTY_CLAIM, "", id, 0, 0, 0, false, ""));
            c.hover(buttonX, y + 18, 58, 13, (may ? "" : c.tr("message.mio_icif.exchange." + b.claimNote(), b.claimName(), 1) + " | ")
                + tr("bounty.claim_help"));
            claimControl = true;
        }
        String mine = b.room() >= 0 ? tr("bounty.mine_room", n(b.mine()), n(b.room()), b.sharePermille() / 10)
            : b.mine() > 0 ? tr("bounty.mine", n(b.mine())) : "";
        if (!mine.isEmpty()) {
            int my = y + 16 + (lines - 1) * 18 + 5;
            // the claim control takes the right of the first needs line
            int end = claimControl && lines == 1 ? buttonX - 4 : 6 + listW - 4;
            String fit = fitText(mine, end - (lastX + 6));
            if (!fit.isEmpty()) {
                right(fit, end, my, PanelStyle.DIM);
                c.hover(end - c.width(fit), my - 1, c.width(fit), 10, mine + " - " + tr("bounty.value_help"));
            }
        }
        return rowH;
    }

    String rewardAmount(ExchangeView.RewardLine r) {
        if (r.kind() == 1) return "x" + n(r.amount());
        return r.kind() == 2 ? tr("bounty.uu_amount", n(r.amount())) : tr("bounty.coin_amount", n(r.amount()));
    }

    int rewardWidth(ExchangeView.RewardLine r) {
        return (r.kind() == 1 ? 17 : 0) + c.width(rewardAmount(r));
    }
}
