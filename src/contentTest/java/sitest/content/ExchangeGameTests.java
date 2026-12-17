package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.producer.TradeBoxBlockEntity;
import com.miophas.singularity_iteration.common.exchange.BondFundView;
import com.miophas.singularity_iteration.common.exchange.BondRules;
import com.miophas.singularity_iteration.common.exchange.BondsFund;
import com.miophas.singularity_iteration.common.exchange.Bounties;
import com.miophas.singularity_iteration.common.exchange.BountyBoard;
import com.miophas.singularity_iteration.common.exchange.BountyMath;
import com.miophas.singularity_iteration.common.exchange.BountyTables;
import com.miophas.singularity_iteration.common.exchange.EconomySettings;
import com.miophas.singularity_iteration.common.exchange.ExchangeData;
import com.miophas.singularity_iteration.common.exchange.ExchangePackets;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.exchange.ExchangeView;
import com.miophas.singularity_iteration.common.exchange.ExchangeViews;
import com.miophas.singularity_iteration.common.exchange.FundRules;
import com.miophas.singularity_iteration.common.exchange.FuturesLimits;
import com.miophas.singularity_iteration.common.exchange.MarketRecords;
import com.miophas.singularity_iteration.common.exchange.RankingView;
import com.miophas.singularity_iteration.common.exchange.ShopRules;
import com.miophas.singularity_iteration.common.exchange.Shops;
import com.miophas.singularity_iteration.common.exchange.TradeBoxRules;
import com.miophas.singularity_iteration.common.exchange.WealthRanking;
import com.miophas.singularity_iteration.common.exchange.WealthRules;
import com.miophas.singularity_iteration.common.future.FutureCommodity;
import com.miophas.singularity_iteration.common.future.FutureCommodityManager;
import com.miophas.singularity_iteration.common.future.MarketQuote;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The exchange: the Basic and Advanced Trade Box, the futures limits on a live server, the wealth ranking, the shop upkeep,
 * the recipes, treasury bonds and the treasury fund, the treasury's realised profit and loss, the commands, settings and
 * packet ids. Every test puts back what it changed in the exchange's data. Moved from the reflective
 * Round1142ExchangeGameTests and Round1143ExchangeGameTests in 0.1.11.370.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ExchangeGameTests {
    private ExchangeGameTests() {}

    /** Calls a package-private static method of the mod (no overloads: found by name and argument count). */
    private static Object hidden(Class<?> type, String name, Object... args) {
        for (Method m : type.getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            try {
                m.setAccessible(true);
                return m.invoke(null, args);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(name, e.getCause() != null ? e.getCause() : e);
            }
        }
        throw new AssertionError("no method " + name + "/" + args.length + " on " + type);
    }

    private static long l(Object o) { return ((Number) o).longValue(); }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(id(path)); }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }

    private static ExchangeData data(MinecraftServer server) { return ExchangeService.data(server); }

    private static long today(MinecraftServer server) { return ExchangeService.today(server); }

    private static long coins(ExchangeData d, UUID player) { return d.mailbox(player).coins; }

    private static void setCoins(ExchangeData d, UUID player, long coins) { d.mailbox(player).coins = coins; }

    private static boolean ok(ExchangeService.Result result) { return result.ok(); }

    private static String key(ExchangeService.Result result) { return String.valueOf(result.key()); }

    /** The first {@code n} commodities anyone trades (no unlock advancement; {@code buyable}: not sell-only) sold as their item. */
    private static List<String> commodities(int n, boolean buyable) {
        List<String> out = new ArrayList<>();
        for (FutureCommodity c : FutureCommodityManager.getCommodities()) {
            if (c.getUnlockAdvancement() != null || (buyable && c.sellOnly())) continue;
            String id = c.getItemId();
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) continue;
            if (!id.equals(ExchangeService.sellableAs(new ItemStack(item(id))))) continue;
            out.add(id);
            if (out.size() == n) break;
        }
        if (out.size() < n) throw new AssertionError("only " + out.size() + " plain commodities");
        return out;
    }

    /** The first plain commodity anyone may buy, sold as its item. */
    private static String commodity() {
        for (FutureCommodity c : FutureCommodityManager.getCommodities()) {
            if (c.getUnlockAdvancement() != null || c.sellOnly()) continue;
            String id = c.getItemId();
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) continue;
            if (id.equals(ExchangeService.sellableAs(new ItemStack(BuiltInRegistries.ITEM.get(rl))))) return id;
        }
        throw new AssertionError("no plain commodity");
    }

    /** The mailbox of {@code owner} (null when none). */
    private static ExchangeData.Mailbox mailbox(ExchangeData d, UUID owner) { return d.mail.get(owner); }

    /** The quantity of the owner's auction order of {@code item} (0 = none). */
    private static long auctioned(ExchangeData d, UUID owner, String item) {
        for (ExchangeData.AuctionOrder a : d.auction)
            if (owner.equals(a.owner) && item.equals(a.item)) return a.quantity;
        return 0;
    }

    /** Removes what a trading test player left in the exchange: auction orders, futures, the mailbox. */
    private static void forget(ExchangeData d, UUID owner) {
        for (Iterator<ExchangeData.AuctionOrder> it = d.auction.iterator(); it.hasNext(); ) if (owner.equals(it.next().owner)) it.remove();
        for (Iterator<ExchangeData.Position> it = d.positions.iterator(); it.hasNext(); ) if (owner.equals(it.next().owner)) it.remove();
        d.mail.remove(owner);
    }

    /** Removes what a bonds or fund test player left: bonds, the fund investor, the mailbox. */
    private static void forgetBondsAndFund(ExchangeData d, UUID player) {
        d.bonds.removeIf(b -> player.equals(b.owner));
        d.fund.investors.remove(player);
        d.mail.remove(player);
    }

    static final String[] COLUMNS = {"minted", "burned", "reserveIn", "reserveOut", "frozenIn", "frozenOut", "bondInterest", "bondReserve",
        "fundDividend", "fundLoss"};

    private static long column(ExchangeData.LedgerDay l, String column) {
        return switch (column) {
            case "minted" -> l.minted;
            case "burned" -> l.burned;
            case "reserveIn" -> l.reserveIn;
            case "reserveOut" -> l.reserveOut;
            case "frozenIn" -> l.frozenIn;
            case "frozenOut" -> l.frozenOut;
            case "bondInterest" -> l.bondInterest;
            case "bondReserve" -> l.bondReserve;
            case "fundDividend" -> l.fundDividend;
            case "fundLoss" -> l.fundLoss;
            default -> throw new AssertionError(column);
        };
    }

    private static void setColumn(ExchangeData.LedgerDay l, String column, long v) {
        switch (column) {
            case "minted" -> l.minted = v;
            case "burned" -> l.burned = v;
            case "reserveIn" -> l.reserveIn = v;
            case "reserveOut" -> l.reserveOut = v;
            case "frozenIn" -> l.frozenIn = v;
            case "frozenOut" -> l.frozenOut = v;
            case "bondInterest" -> l.bondInterest = v;
            case "bondReserve" -> l.bondReserve = v;
            case "fundDividend" -> l.fundDividend = v;
            case "fundLoss" -> l.fundLoss = v;
            default -> throw new AssertionError(column);
        }
    }

    /** Today's ledger columns (to put them back after a test). */
    private static long[] columns(ExchangeData d, long day) {
        ExchangeData.LedgerDay l = d.ledger(day);
        long[] v = new long[COLUMNS.length];
        for (int k = 0; k < v.length; k++) v[k] = column(l, COLUMNS[k]);
        return v;
    }

    private static void restore(ExchangeData d, long day, long[] v) {
        ExchangeData.LedgerDay l = d.ledger(day);
        for (int k = 0; k < v.length; k++) setColumn(l, COLUMNS[k], v[k]);
    }

    /** The change of one column since {@code before}. */
    private static long delta(ExchangeData d, long day, long[] before, String column) {
        for (int k = 0; k < COLUMNS.length; k++) if (COLUMNS[k].equals(column)) return column(d.ledger(day), column) - before[k];
        throw new AssertionError(column);
    }

    private static List<BondRules.Bond> holdings(ExchangeData d, UUID player) { return BondRules.of(d.bonds, player); }

    // ------------------------------------------------------------------ Trade Boxes

    /** A basic box takes commodities from pipes (nothing else, nothing out) and puts them into its owner's daily auction. */
    @GameTest(batch = "round1142_exchange", template = "empty", timeoutTicks = 20)
    public static void basicTradeBoxAuctionsForItsOwner(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        ExchangeData d = data(server);
        String id = commodities(1, false).get(0);
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, block("producer/block_trade_box"));
        TradeBoxBlockEntity box = h.getBlockEntity(pos);
        box.setOwnerFromPlacer(owner);
        IItemHandler in = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(pos), Direction.UP);
        h.assertTrue(in != null && in.getSlots() == 27, "27 slots for hoppers and pipes");
        h.assertTrue(in.insertItem(0, new ItemStack(item(id), 40), false).isEmpty(), "a commodity goes in");
        h.assertTrue(ExchangeService.sellableAs(new ItemStack(Items.BARRIER)) == null
            && in.insertItem(1, new ItemStack(Items.BARRIER), false).getCount() == 1, "an item that is no commodity stays out");
        h.assertTrue(in.extractItem(0, 64, false).isEmpty(), "nothing comes out of a basic box");
        box.run(h.getLevel());
        h.assertTrue(box.sellContainer().isEmpty(), "the box is empty after its run");
        h.assertTrue(auctioned(d, owner.getUUID(), id) == 40, "the 40 items joined the owner's auction order: " + auctioned(d, owner.getUUID(), id));
        for (ExchangeData.AuctionOrder a : d.auction)
            if (owner.getUUID().equals(a.owner)) h.assertTrue(a.minPercent == 50, "at the box's minimum of 50 %");
        h.assertTrue("OK".equals(String.valueOf(box.lastStatus())), "status " + box.lastStatus());
        forget(d, owner.getUUID());
        h.succeed();
    }

    /** The upgrade kit turns a placed basic box into an advanced one with its contents, owner and settings. */
    @GameTest(batch = "round1142_exchange", template = "empty", timeoutTicks = 20)
    public static void upgradeKitKeepsTheBox(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        ExchangeData d = data(server);
        String id = commodities(1, false).get(0);
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, block("producer/block_trade_box"));
        TradeBoxBlockEntity box = h.getBlockEntity(pos);
        box.setOwnerFromPlacer(owner);
        box.setSettings(new TradeBoxRules.Settings(0, 35, 1L, false, false, true));
        box.sellContainer().setItem(3, new ItemStack(item(id), 17));
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(id("normal/item_trade_box_upgrade"))));
        h.useBlock(pos, owner);
        h.assertBlockPresent(block("producer/block_trade_box_advanced"), pos);
        TradeBoxBlockEntity up = h.getBlockEntity(pos);
        SimpleContainer sell = up.sellContainer();
        h.assertTrue(up.advanced() && sell.getContainerSize() == 54, "an advanced box of 54 slots");
        h.assertTrue(sell.getItem(3).is(item(id)) && sell.getItem(3).getCount() == 17, "the contents stay in their slot");
        h.assertTrue(owner.getUUID().equals(up.owner().uuid()), "the owner stays");
        TradeBoxRules.Settings s = up.settings();
        h.assertTrue(s.percent() == 35 && !s.autoDeliver(), "the settings stay");
        ExchangeData.Mailbox mail = mailbox(d, owner.getUUID());
        h.assertTrue(mail == null || mail.items.isEmpty(), "nothing went to the mailbox");
        forget(d, owner.getUUID());
        h.succeed();
    }

    /** The advanced box: the filter, the return slots (pipes take them out), the auction, its contents to the mailbox when broken. */
    @GameTest(batch = "round1142_exchange", template = "empty", timeoutTicks = 20)
    public static void advancedTradeBoxFilterReturnsMailbox(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        ExchangeData d = data(server);
        List<String> ids = commodities(2, false);
        String a = ids.get(0), b = ids.get(1);
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, block("producer/block_trade_box_advanced"));
        TradeBoxBlockEntity box = h.getBlockEntity(pos);
        box.setOwnerFromPlacer(owner);
        box.setSettings(new TradeBoxRules.Settings(0, 50, 1L, false, false, true));
        box.setFilter(0, a);
        IItemHandler io = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(pos), Direction.NORTH);
        h.assertTrue(io != null && io.getSlots() == 63, "54 slots and 9 return slots");
        h.assertTrue(io.insertItem(0, new ItemStack(item(b), 5), true).getCount() == 5, "the filter keeps " + b + " out");
        h.assertTrue(io.insertItem(0, new ItemStack(item(a), 20), false).isEmpty(), a + " goes in");
        SimpleContainer sell = box.sellContainer();
        sell.setItem(5, new ItemStack(item(b), 9));
        box.run(h.getLevel());
        h.assertTrue(auctioned(d, owner.getUUID(), a) == 20, "the filtered commodity joined the auction");
        ItemStack back = io.extractItem(54, 64, false);
        h.assertTrue(back.is(item(b)) && back.getCount() == 9 && sell.isEmpty(), "the rest went to the return slots, pipes take it");
        sell.setItem(0, new ItemStack(item(a), 4));
        h.destroyBlock(pos);
        ExchangeData.Mailbox mail = mailbox(d, owner.getUUID());
        h.assertTrue(mail != null && l(mail.items.get(a)) == 4, "the contents of a broken box go to the owner's mailbox");
        forget(d, owner.getUUID());
        h.succeed();
    }

    // ------------------------------------------------------------------ futures

    /** 16 rows; an order joining a row; the cap of one order; the open collateral cap of a multiplayer server. */
    @GameTest(batch = "round1142_exchange", template = "empty", timeoutTicks = 20)
    public static void futuresRowsAndCaps(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UUID me = player.getUUID();
        ExchangeData d = data(server);
        h.assertTrue(FuturesLimits.MAX_ROWS == 16 && ExchangeService.MAX_POSITIONS == 16, "16 rows");
        h.assertTrue(FuturesLimits.maxQuantity(70L) == 14_285 && FuturesLimits.maxQuantity(976L) == 1_024
            && FuturesLimits.maxQuantity(975L) == 1_025 && FuturesLimits.maxQuantity(10L) == 65_536, "max(1,024, 1,000,000 / price), at most 65,536");
        d.mailbox(me).coins = 100_000_000L;
        List<String> ids = commodities(5, true);
        int rows = 0;
        for (int c = 0; c < 4; c++)
            for (boolean isLong : new boolean[] {true, false})
                for (int days : new int[] {3, 7}) {
                    ExchangeService.Result r = ExchangeService.openFuture(player, ids.get(c), isLong, 1, days);
                    h.assertTrue(r.ok(), ids.get(c) + " " + isLong + " " + days + ": " + r.key());
                    rows++;
                }
        ExchangeService.Result r = ExchangeService.openFuture(player, ids.get(4), true, 1, 3);
        h.assertTrue(!r.ok() && String.valueOf(r.key()).endsWith("too_many_positions"), rows + " rows: the 17th is refused");
        r = ExchangeService.openFuture(player, ids.get(0), true, 1, 3);
        h.assertTrue(r.ok(), "an order joining a row is taken: " + r.key());
        ExchangeService.Market m = ExchangeService.market(server, ids.get(0));
        long price = ExchangeService.futuresPrice(server, m, true, 3);
        int cap = FuturesLimits.maxQuantity(price);
        r = ExchangeService.openFuture(player, ids.get(0), true, cap + 1, 3);
        String over = cap < 65_536 ? "future_quantity_cap" : "bad_quantity";
        h.assertTrue(!r.ok() && String.valueOf(r.key()).endsWith(over), "above the cap of " + cap + " at " + price + ": " + r.key());
        long collateralCap = ExchangeService.futuresCollateralCap(server);
        boolean multiplayer = Bounties.multiplayer(server);
        h.assertTrue(collateralCap == (multiplayer ? 5_000_000L : -1L), "collateral cap " + collateralCap + " (multiplayer " + multiplayer + ")");
        if (collateralCap > 0) {
            String last = "";
            for (int k = 0; k < 64; k++) {   // 0.1.11.14: until refused (12 orders fell short of the cap at lower prices)
                r = ExchangeService.openFuture(player, ids.get(0), true, cap, 3);
                last = String.valueOf(r.key());
                if (!r.ok()) break;
            }
            long open = FuturesLimits.openCollateral(ExchangeService.lots(d, me));
            h.assertTrue(last.endsWith("future_collateral_cap") && open <= collateralCap, "the open collateral stops at the cap: " + open + ", " + last);
        }
        forget(d, me);
        h.succeed();
    }

    // ------------------------------------------------------------------ wealth ranking

    /** Places by total assets, a hidden name, a weekly category, the command. */
    @GameTest(batch = "round1142_exchange", template = "empty", timeoutTicks = 20)
    public static void wealthRanking(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ExchangeData d = data(server);
        UUID a = new UUID(1142, 1), b = new UUID(1142, 2);
        Map<UUID, String> names = d.names;
        Set<UUID> hidden = d.rankingHidden;
        names.put(a, "Alpha1142");
        names.put(b, "Beta1142");
        d.mailbox(a).coins = 4_000_000_000_000L;
        d.mailbox(b).coins = 3_000_000_000_000L;
        hidden.add(b);
        WealthRanking.invalidate();
        try {
            RankingView va = WealthRanking.view(server, a, 0);
            List<RankingView.Entry> top = va.top();
            h.assertTrue(va.enabled() && va.myRank() == 1 && va.myValue() == 4_000_000_000_000L, "Alpha first");
            h.assertTrue(top.size() >= 2 && "Alpha1142".equals(top.get(0).name()) && "".equals(top.get(1).name())
                && top.get(1).rank() == 2, "Beta second, name hidden from others");
            h.assertTrue(l(va.parts().get(0)) == 4_000_000_000_000L, "the coins part");
            RankingView vb = WealthRanking.view(server, b, 0);
            RankingView.Entry own = vb.top().get(1);
            h.assertTrue("Beta1142".equals(own.name()) && own.me() && vb.hidden(), "a hidden player sees their own name");
            long day = ExchangeService.today(server);
            d.records.add(a, day, MarketRecords.BOUNTY, 777L);
            WealthRules.Ranked ranked = WealthRanking.rank(server, a, WealthRules.BOUNTY, 10);
            h.assertTrue(ranked.myValue() == 777 && ranked.myRank() >= 1, "this week's bounty value");
            CommandNode<CommandSourceStack> wealth = server.getCommands().getDispatcher().getRoot().getChild("mio_icif").getChild("market").getChild("wealth");
            h.assertTrue(wealth != null, "/mio_icif market wealth");
            for (String sub : new String[] {"total", "trade", "futures", "bounty", "hide", "show", "player", "refresh"})
                h.assertTrue(wealth.getChild(sub) != null, "/mio_icif market wealth " + sub);
        } finally {
            names.remove(a);
            names.remove(b);
            hidden.remove(b);
            d.mail.remove(a);
            d.mail.remove(b);
            d.records.thisWeek.remove(a);
            WealthRanking.invalidate();
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ shop upkeep

    /** A shop pays its upkeep once a period (24 h), at most 60 coins shared by its offers; a shop of an older version waits. */
    @GameTest(batch = "round1142_exchange", template = "empty", timeoutTicks = 20)
    public static void shopUpkeepPerPeriod(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        h.assertTrue(EconomySettings.shopUpkeepHours() == 24 && EconomySettings.shopUpkeepMaxPerShop() == 60 && EconomySettings.shopUpkeepPerWeek() == 10,
            "defaults: 24 h, 60 a shop, 10 an offer");
        ExchangeData d = data(server);
        Map<UUID, ShopRules.Shop> shops = d.shops;
        UUID twelve = new UUID(1142, 12), seven = new UUID(1142, 7), old = new UUID(1142, 41);
        long now = server.overworld().getGameTime(), period = ShopRules.upkeepPeriod(24);
        h.assertTrue(period == 1_728_000L, "24 h = 1,728,000 ticks");
        long day = ExchangeService.today(server);
        try {
            for (Object[] spec : new Object[][] {{twelve, 12, 100L, now - 1}, {seven, 7, 20L, now - 1}, {old, 3, 100L, Long.MIN_VALUE}}) {
                UUID owner = (UUID) spec[0];
                ShopRules.Shop shop = new ShopRules.Shop();
                shop.owner = owner;
                shop.ownerName = "shop1142";
                shop.seenRunDay = d.runDays;
                shop.upkeepDue = (Long) spec[3];
                List<ShopRules.Offer> offers = shop.offers;
                for (int k = 0; k < (int) spec[1]; k++) {
                    ShopRules.Offer o = new ShopRules.Offer();
                    o.id = 1_142_000L + k;
                    offers.add(o);
                }
                shops.put(owner, shop);
                d.mailbox(owner).coins = (Long) spec[2];
            }
            hidden(Shops.class, "tick", server, d, day);
            long[] paid = new long[3];
            int[] unpaid = new int[3];
            UUID[] owners = {twelve, seven, old};
            for (int k = 0; k < 3; k++) {
                paid[k] = d.mailbox(owners[k]).coins;
                for (ShopRules.Offer o : shops.get(owners[k]).offers) if (o.unpaid) unpaid[k]++;
            }
            h.assertTrue(paid[0] == 40 && unpaid[0] == 0, "12 offers pay 60 (the cap), not 120: left " + paid[0]);
            h.assertTrue(paid[1] == 2 && unpaid[1] == 5, "7 offers share 60 (9, 9, 9, 9, 8, 8, 8): 20 coins pay two, five pause: " + paid[1] + ", " + unpaid[1]);
            h.assertTrue(paid[2] == 100 && unpaid[2] == 0, "a shop of an older version pays nothing yet");
            for (UUID owner : owners)
                h.assertTrue(shops.get(owner).upkeepDue == now + period, "the next payment one period later");
        } finally {
            for (UUID owner : new UUID[] {twelve, seven, old}) {
                shops.remove(owner);
                d.mail.remove(owner);
            }
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ recipes

    /** The boxes, the kit and the Trade Terminal made of an Advanced Trade Box. */
    @GameTest(batch = "round1142_recipes", template = "empty", timeoutTicks = 20)
    public static void tradeBoxRecipes(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        var registries = h.getLevel().registryAccess();
        String[][] expect = {
            {"shaped_360_trade_box", "producer/block_trade_box"},
            {"shaped_361_trade_box_advanced", "producer/block_trade_box_advanced"},
            {"shaped_362_trade_box_upgrade", "normal/item_trade_box_upgrade"},
            {"shaped_359_trade_terminal", "producer/block_trade_terminal"}};
        for (String[] e : expect) {
            var holder = manager.byKey(id(e[0])).orElse(null);
            h.assertTrue(holder != null && holder.value().getType() == RecipeType.CRAFTING, e[0]);
            ItemStack result = holder.value().getResultItem(registries);
            h.assertTrue(result.is(BuiltInRegistries.ITEM.get(id(e[1]))), e[0] + " makes " + e[1]);
        }
        Item advanced = BuiltInRegistries.ITEM.get(id("producer/block_trade_box_advanced"));
        boolean terminal = false, upgrade = false;
        for (Ingredient in : manager.byKey(id("shaped_359_trade_terminal")).orElseThrow().value().getIngredients()) terminal |= in.test(new ItemStack(advanced));
        for (Ingredient in : manager.byKey(id("shaped_361_trade_box_advanced")).orElseThrow().value().getIngredients())
            upgrade |= in.test(new ItemStack(BuiltInRegistries.ITEM.get(id("producer/block_trade_box"))));
        h.assertTrue(terminal, "the Trade Terminal takes an Advanced Trade Box");
        h.assertTrue(upgrade, "the Advanced Trade Box is made of a basic one");
        h.succeed();
    }

    // ------------------------------------------------------------------ bonds

    /** A purchase freezes its principal; an early exit pays it less 2 %; at maturity the interest comes from the reserve first. */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    public static void bondPurchaseExitAndMaturity(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UUID me = player.getUUID();
        ExchangeData d = data(server);
        long day = today(server), supply = d.supply, reserve = d.reserve;
        long[] ledger = columns(d, day);
        try {
            d.supply = 40_000_000L;
            d.reserve = 1_500L;
            setCoins(d, me, 1_000_000L);
            h.assertTrue(BondsFund.serverCap(d) == 10_000_000L, "the server's cap: 25 % of 40,000,000: " + BondsFund.serverCap(d));
            ExchangeService.Result r = BondsFund.buy(player, 14, 1L);
            h.assertTrue(!ok(r) && key(r).endsWith("bad_quantity"), "a term of 14 days is refused: " + key(r));
            r = BondsFund.buy(player, 7, 0L);
            h.assertTrue(!ok(r) && key(r).endsWith("bad_quantity"), "0 units are refused: " + key(r));
            int rate = BondsFund.rateNow(d, day);
            long[] before = columns(d, day);
            r = BondsFund.buy(player, 7, 100L);
            h.assertTrue(ok(r), "100 units for 7 days: " + key(r));
            h.assertTrue(coins(d, me) == 900_000L && delta(d, day, before, "frozenIn") == 100_000L, "100,000 paid and frozen: " + coins(d, me));
            List<BondRules.Bond> mine = holdings(d, me);
            h.assertTrue(mine.size() == 1 && mine.get(0).units == 100 && mine.get(0).ratePpm == rate
                && mine.get(0).maturity == day + 7, "one holding at today's rate (" + rate + " ppm) maturing in 7 market days");
            BondFundView view = BondsFund.view(player, d, day, (ExchangeView.StabilizerLine) hidden(ExchangeViews.class, "stabilizerLine", d, day));
            BondFundView.Bonds vb = view.bonds();
            h.assertTrue(vb.mine() == 100_000L && vb.holdings().size() == 1 && vb.ratePpm() == rate
                && vb.serverCap() == 10_000_000L, "the view: the holding, the rate, the caps");
            // early exit
            before = columns(d, day);
            r = BondsFund.exit(player, mine.get(0).id);
            h.assertTrue(ok(r) && coins(d, me) == 998_000L, "ended early: 98,000 back: " + coins(d, me));
            h.assertTrue(delta(d, day, before, "frozenOut") == 100_000L && delta(d, day, before, "reserveIn") + delta(d, day, before, "burned") == 2_000L,
                "100,000 unfrozen; the 2,000 penalty into the reserve (above its cap destroyed)");
            h.assertTrue(holdings(d, me).isEmpty() && !ok(BondsFund.exit(player, 123_456_789L)), "the holding is gone; an unknown one is refused");
            // maturity
            r = BondsFund.buy(player, 28, 10L);
            h.assertTrue(ok(r), "10 units for 28 days: " + key(r));
            BondRules.Bond b = holdings(d, me).get(0);
            long interest = b.interest();
            h.assertTrue(interest == BondRules.interest(10_000L, b.ratePpm, 28) && interest >= 80 && interest <= 800,
                "the interest of 10,000 for 4 weeks at 0.2 .. 2.0 % a week: " + interest);
            b.maturity = day;
            long c0 = coins(d, me), reserveNow = d.reserve;
            before = columns(d, day);
            hidden(BondsFund.class, "maturities", server, d, day);
            long fromReserve = Math.min(reserveNow, interest);
            h.assertTrue(coins(d, me) - c0 == 10_000L + interest, "principal and interest paid: " + (coins(d, me) - c0));
            h.assertTrue(delta(d, day, before, "bondInterest") == interest && delta(d, day, before, "bondReserve") == fromReserve
                && delta(d, day, before, "reserveOut") == fromReserve && delta(d, day, before, "minted") == interest - fromReserve
                && delta(d, day, before, "frozenOut") == 10_000L, "the ledger: " + interest + " interest, " + fromReserve + " of it from the reserve");
            h.assertTrue(holdings(d, me).isEmpty(), "the matured holding is gone");
        } finally {
            d.supply = supply;
            d.reserve = reserve;
            restore(d, day, ledger);
            forgetBondsAndFund(d, me);
        }
        h.succeed();
    }

    /** The player's cap, the server's cap (none sold before the money supply has an estimate), coins missing. */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    public static void bondCaps(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer a = h.makeMockServerPlayerInLevel(), b = h.makeMockServerPlayerInLevel();
        ExchangeData d = data(server);
        long day = today(server), supply = d.supply;
        long[] ledger = columns(d, day);
        try {
            h.assertTrue(EconomySettings.bondMaxPerPlayer() == 1_000_000L && EconomySettings.bondMaxSupplyPercent() == 25.0, "the default caps");
            d.supply = 40_000_000L;
            setCoins(d, a.getUUID(), 5_000_000L);
            ExchangeService.Result r = BondsFund.buy(a, 7, 1_001L);
            h.assertTrue(!ok(r) && key(r).endsWith("bond_player_cap"), "1,001 units: above the player's cap of 1,000,000: " + key(r));
            r = BondsFund.buy(a, 7, 1_000L);
            h.assertTrue(ok(r) && coins(d, a.getUUID()) == 4_000_000L, "1,000 units: the cap exactly: " + key(r));
            r = BondsFund.buy(a, 28, 1L);
            h.assertTrue(!ok(r) && key(r).endsWith("bond_player_cap"), "one more unit: refused: " + key(r));
            d.supply = 400_000L;
            setCoins(d, b.getUUID(), 5_000_000L);
            r = BondsFund.buy(b, 7, 1L);
            h.assertTrue(!ok(r) && key(r).endsWith("bond_server_cap"), "all bonds above 25 % of the supply: no new ones: " + key(r));
            d.supply = 0L;
            d.bonds.removeIf(x -> a.getUUID().equals(x.owner));
            r = BondsFund.buy(b, 7, 1L);
            h.assertTrue(!ok(r) && key(r).endsWith("bond_server_cap"), "no supply estimate yet: none sold: " + key(r));
            d.supply = 40_000_000L;
            setCoins(d, b.getUUID(), 999L);
            r = BondsFund.buy(b, 7, 1L);
            h.assertTrue(!ok(r) && key(r).endsWith("not_enough_coins") && coins(d, b.getUUID()) == 999L, "999 coins buy no unit: " + key(r));
        } finally {
            d.supply = supply;
            restore(d, day, ledger);
            forgetBondsAndFund(d, a.getUUID());
            forgetBondsAndFund(d, b.getUUID());
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ fund

    /** Subscription (paid at once, a lot at the next market day), cancel, redemption booked 7 days ahead and paid less 1 %. */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    public static void fundSubscribeCancelRedeem(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UUID me = player.getUUID();
        ExchangeData d = data(server);
        FundRules.Fund fund = d.fund;
        long day = today(server);
        long[] ledger = columns(d, day);
        long weightWeek = fund.weightWeek;
        int weightDays = fund.weightDays;
        try {
            setCoins(d, me, 1_000_000L);
            ExchangeService.Result r = BondsFund.subscribe(player, 0L);
            h.assertTrue(!ok(r) && key(r).endsWith("bad_quantity"), "0 units: " + key(r));
            long[] before = columns(d, day);
            r = BondsFund.subscribe(player, 50L);
            FundRules.Investor inv = fund.investors.get(me);
            h.assertTrue(ok(r) && coins(d, me) == 950_000L && inv != null && inv.pending == 50 && delta(d, day, before, "frozenIn") == 50_000L,
                "50 units: 50,000 paid and frozen, waiting for the next market day: " + key(r));
            before = columns(d, day);
            r = BondsFund.cancel(player);
            h.assertTrue(ok(r) && coins(d, me) == 1_000_000L && delta(d, day, before, "frozenOut") == 50_000L, "cancelled: the coins back");
            h.assertTrue(!ok(BondsFund.cancel(player)), "nothing left to cancel");
            h.assertTrue(ok(BondsFund.subscribe(player, 50L)), "50 units again");
            inv = fund.investors.get(me);
            r = BondsFund.redeem(player, 1L);
            h.assertTrue(!ok(r) && key(r).endsWith("fund_not_enough"), "units waiting cannot be redeemed: " + key(r));
            FundRules.settle(fund, day);
            List<FundRules.Lot> lots = inv.lots;
            h.assertTrue(lots.size() == 1 && lots.get(0).units == 50 && lots.get(0).principal == 50_000L && inv.pending == 0,
                "settled: one lot of 50 units");
            r = BondsFund.redeem(player, 20L);
            h.assertTrue(ok(r) && lots.size() == 2 && inv.free() == 30, "20 of 50 booked (the lot split): " + key(r));
            FundRules.Lot booked = null;
            for (FundRules.Lot x : lots) if (x.redeemDay >= 0) booked = x;
            h.assertTrue(booked != null && booked.redeemDay == day + 7 && booked.principal == 20_000L, "paid in 7 market days");
            r = BondsFund.redeem(player, 31L);
            h.assertTrue(!ok(r) && key(r).endsWith("fund_not_enough"), "more than the free units: " + key(r));
            // the pay day: 20,000 less the 1 % fee
            booked.redeemDay = day;
            before = columns(d, day);
            hidden(BondsFund.class, "fundDay", server, d, day, day);
            h.assertTrue(coins(d, me) == 950_000L + 19_800L && lots.size() == 1 && inv.units() == 30, "paid 19,800: " + coins(d, me));
            h.assertTrue(delta(d, day, before, "frozenOut") == 20_000L && delta(d, day, before, "reserveIn") + delta(d, day, before, "burned") == 200L,
                "20,000 unfrozen, the 200 fee into the reserve (above its cap destroyed)");
        } finally {
            fund.weightWeek = weightWeek;
            fund.weightDays = weightDays;
            restore(d, day, ledger);
            forgetBondsAndFund(d, me);
        }
        h.succeed();
    }

    /** A loss week takes the investors' share from the principal; a profit week pays half of it as new coins. */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void fundLossAndProfitWeeks(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UUID me = player.getUUID();
        ExchangeData d = data(server);
        FundRules.Fund fund = d.fund;
        long day = today(server);
        long[] ledger = columns(d, day);
        Map<UUID, FundRules.Investor> investors = fund.investors;
        Map<UUID, FundRules.Investor> others = new LinkedHashMap<>(investors);
        TreeMap<Long, double[]> pl = fund.pl;
        TreeMap<Long, double[]> plBefore = new TreeMap<>();
        pl.forEach((k, v) -> plBefore.put(k, v.clone()));
        ArrayDeque<FundRules.Week> history = fund.history;
        List<FundRules.Week> historyBefore = new ArrayList<>(history);
        long weightWeek = fund.weightWeek;
        int weightDays = fund.weightDays;
        try {
            investors.clear();
            pl.clear();
            fund.weightWeek = Long.MIN_VALUE;
            setCoins(d, me, 0L);
            FundRules.Investor inv = fund.investor(me);
            FundRules.Lot lot = new FundRules.Lot();
            lot.units = 100L;
            lot.principal = 100_000L;
            lot.settled = day - 20;
            inv.lots.add(lot);
            int sale = FundRules.SALE_PROFIT, loss = FundRules.SALE_LOSS;
            FundRules.record(fund, day - 14, loss, 4_000.0);
            FundRules.record(fund, day - 7, sale, 10_000.0);
            double stockCost = d.records.totalCost();
            // the loss week (closing day - 14)
            double share = FundRules.share(100_000L, 1, stockCost);
            long taken = (long) Math.ceil(4_000 * share);
            long[] before = columns(d, day);
            hidden(BondsFund.class, "fundDay", server, d, day, day - 14);
            h.assertTrue(taken > 0 && lot.principal == 100_000L - taken && inv.lost == taken && delta(d, day, before, "fundLoss") == taken,
                "a loss of 4,000 at a share of " + share + ": " + taken + " taken from the principal (" + lot.principal + ")");
            h.assertTrue(coins(d, me) == 0 && delta(d, day, before, "minted") == 0, "a loss pays nothing");
            // the profit week (closing day - 7)
            long principal = lot.principal;
            double share2 = FundRules.share(principal, 1, stockCost);
            long dividend = (long) Math.floor(10_000 * share2 * 0.5);
            before = columns(d, day);
            hidden(BondsFund.class, "fundDay", server, d, day, day - 7);
            h.assertTrue(dividend > 0 && coins(d, me) == dividend && delta(d, day, before, "minted") == dividend && delta(d, day, before, "fundDividend") == dividend
                && inv.paid == dividend && lot.principal == principal,
                "a profit of 10,000 at a share of " + share2 + ": a dividend of " + dividend + " (new coins), the principal unchanged");
            h.assertTrue(history.size() >= 2 && pl.isEmpty(), "both weeks recorded and their results removed");
        } finally {
            investors.clear();
            investors.putAll(others);
            pl.clear();
            pl.putAll(plBefore);
            history.clear();
            history.addAll(historyBefore);
            fund.weightWeek = weightWeek;
            fund.weightDays = weightDays;
            restore(d, day, ledger);
            d.mail.remove(me);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ the treasury's realised profit and loss

    /** Stock sold above / below its cost, the import premium, treasury items paid as bounty rewards, reservations back unpaid. */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void treasuryResults(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ExchangeData d = data(server);
        FundRules.Fund fund = d.fund;
        MarketRecords records = d.records;
        long day = today(server);
        String id = commodity();
        Map<String, double[]> cost = records.cost;
        double[] costBefore = cost.get(id) == null ? null : cost.get(id).clone();
        Map<String, Long> treasury = d.treasury;
        Long stockBefore = treasury.get(id);
        TreeMap<Long, double[]> pl = fund.pl;
        TreeMap<Long, double[]> plBefore = new TreeMap<>();
        pl.forEach((k, v) -> plBefore.put(k, v.clone()));
        List<BountyBoard.Payout> returned = d.board.returned;
        try {
            pl.clear();
            cost.remove(id);
            ExchangeService.Market m = ExchangeService.market(server, id);
            long price = m.price();
            double spread = EconomySettings.spread();
            long sb2 = MarketQuote.buyCost((int) price, 2, spread), b5 = MarketQuote.buyCost((int) price, 5, spread);
            // a cost of u an item, above what the market sells it for
            long u = 10 * Math.max(1, price) + 1;
            records.costIn(id, 0L, 10L, (double) (10 * u));
            long week = BountyMath.week(day);
            hidden(BondsFund.class, "recordSale", server, d, m, id, 10L, 4, 4, 4 * u + 500, day);
            double[] w = pl.get(week);
            h.assertTrue(w != null && w[FundRules.SALE_PROFIT] == 500 && records.costOf(id) == 6 * u,
                "4 items that cost " + 4 * u + " sold for 500 more: +500, the record keeps 6 items");
            hidden(BondsFund.class, "recordSale", server, d, m, id, 6L, 2, 2, sb2, day);
            h.assertTrue(w[FundRules.SALE_LOSS] == 2 * u - sb2 && records.costOf(id) == 4 * u,
                "2 items that cost " + 2 * u + " sold at the price for " + sb2 + ": a loss");
            hidden(BondsFund.class, "recordSale", server, d, m, id, 4L, 0, 5, b5 + 33, day);
            h.assertTrue(w[FundRules.IMPORT_FEE] == 33 && records.costOf(id) == 4 * u, "5 items imported for 33 above the price: +33");
            BountyTables.Kind item = BountyTables.Kind.ITEM;
            BountyTables.Source source = BountyTables.Source.TREASURY;
            hidden(BondsFund.class, "bountyCost", d, new BountyBoard.Payout(null, item, source, id, 5L, 12.5), day);
            hidden(BondsFund.class, "bountyCost", d, new BountyBoard.Payout(null, item, source, id, 2L, 0.0), day);
            h.assertTrue(w[FundRules.BOUNTY_COST] == 62.5 + 2 * u, "bounty rewards: 5 at 12.5 and 2 at the record's average of " + u);
            treasury.put(id, 7L);
            returned.add(new BountyBoard.Payout(null, item, source, id, 3L, 7.0));
            hidden(BondsFund.class, "restoreCost", d);
            h.assertTrue(returned.isEmpty() && records.costOf(id) == 4 * u + 21
                && Math.abs((double) hidden(BondsFund.class, "unitCost", server, d, id) - (4 * u + 21) / 7.0) < 1e-9, "3 reserved items back unpaid at 7: the record holds 7");
        } finally {
            pl.clear();
            pl.putAll(plBefore);
            if (costBefore == null) cost.remove(id); else cost.put(id, costBefore);
            if (stockBefore == null) treasury.remove(id); else treasury.put(id, stockBefore);
            returned.clear();
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ ranking, commands, settings, packets

    /** The ranking's sixth part, the two commands, the settings' defaults, the packet ids. */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void rankingCommandsSettings(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ExchangeData d = data(server);
        FundRules.Fund fund = d.fund;
        UUID a = new UUID(1143, 1);
        long day = today(server);
        Map<UUID, String> names = d.names;
        try {
            names.put(a, "Gamma1143");
            setCoins(d, a, 5_000L);
            BondRules.add(d.bonds, 991_143L, a, "Gamma1143", 7L, 7, 5_000, day);
            FundRules.Investor inv = fund.investor(a);
            inv.pending = 2L;
            FundRules.Lot lot = new FundRules.Lot();
            lot.units = 3L;
            lot.principal = 2_900L;
            lot.settled = day;
            inv.lots.add(lot);
            WealthRanking.invalidate();
            RankingView va = WealthRanking.view(server, a, 0);
            List<Long> parts = va.parts();
            h.assertTrue(WealthRules.PARTS == 6 && parts.size() == 6 && l(parts.get(WealthRules.PART_BONDS)) == 7_000L + 2_900L + 2_000L
                && va.myValue() == 5_000L + 11_900L, "assets: 5,000 coins + bonds 7,000 + fund 2,900 + 2 units waiting = 16,900: " + parts);
            CommandNode<CommandSourceStack> market = server.getCommands().getDispatcher().getRoot().getChild("mio_icif").getChild("market");
            for (String c : new String[] {"bonds", "fund"})
                h.assertTrue(market.getChild(c) != null && market.getChild(c).getChild("all") != null, "/mio_icif market " + c + " [all]");
            CommandSourceStack op = server.createCommandSourceStack().withSuppressedOutput().withPermission(4);
            try {
                int bonds = server.getCommands().getDispatcher().execute("mio_icif market bonds all", op);
                int investors = server.getCommands().getDispatcher().execute("mio_icif market fund all", op);
                h.assertTrue(bonds >= 1 && investors >= 1, "bonds all: " + bonds + " holdings, fund all: " + investors + " investors");
                h.assertTrue(server.getCommands().getDispatcher().execute("mio_icif market bonds", op) == 1
                    && server.getCommands().getDispatcher().execute("mio_icif market fund", op) == 1, "bonds and fund from the console");
            } catch (CommandSyntaxException e) {
                throw new AssertionError(e.getMessage(), e);
            }
            h.assertTrue(EconomySettings.bondsEnabled() && EconomySettings.treasuryFund(), "bonds and the fund on by default");
            h.assertTrue(ExchangePackets.BOND_BUY == 36 && ExchangePackets.BOND_EXIT == 37 && ExchangePackets.FUND_SUBSCRIBE == 38
                && ExchangePackets.FUND_CANCEL == 39 && ExchangePackets.FUND_REDEEM == 40, "packet ids 36 .. 40");
        } finally {
            names.remove(a);
            forgetBondsAndFund(d, a);
            WealthRanking.invalidate();
        }
        h.succeed();
    }

    /**
     * {@code bonds all}: "maturing in the next 7 market days" are the 7 days after today (the bonds due today were paid when the
     * day began) and "the interest of the last 7 days" is today and the 6 days before it (before the fix: 6 and 8 days).
     */
    @GameTest(batch = "round1143_exchange", template = "empty", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void bondsAllWindows(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ExchangeData d = data(server);
        UUID a = new UUID(1143, 7);
        long day = today(server);
        ArrayDeque<ExchangeData.LedgerDay> ledger = d.ledger;
        ExchangeData.LedgerDay sixAgo = new ExchangeData.LedgerDay(), sevenAgo = new ExchangeData.LedgerDay();
        try {
            long[] before = bondsAll(server);
            List<BondRules.Bond> bonds = d.bonds;
            BondRules.add(bonds, 1_143_071L, a, "Delta1143", 2L, 7, 5_000, day - 6);   // due tomorrow
            BondRules.add(bonds, 1_143_072L, a, "Delta1143", 3L, 7, 5_000, day);       // due in 7 market days
            BondRules.add(bonds, 1_143_073L, a, "Delta1143", 5L, 7, 5_000, day + 1);   // due in 8 market days
            sixAgo.day = day - 6;
            sixAgo.bondInterest = 100L;
            sixAgo.bondReserve = 40L;
            sevenAgo.day = day - 7;
            sevenAgo.bondInterest = 1_000L;
            sevenAgo.bondReserve = 400L;
            ledger.addFirst(sixAgo);
            ledger.addFirst(sevenAgo);
            long[] after = bondsAll(server);
            h.assertTrue(after[0] - before[0] == 5_000L, "maturing in the next 7 market days: day + 1 and day + 7, not day + 8: " + (after[0] - before[0]));
            h.assertTrue(after[2] - before[2] == 100L && after[3] - before[3] == 40L,
                "interest of the last 7 days: 6 days ago counts, 7 days ago does not: " + (after[2] - before[2]) + " / " + (after[3] - before[3]));
        } finally {
            ledger.remove(sixAgo);
            ledger.remove(sevenAgo);
            forgetBondsAndFund(d, a);
        }
        h.succeed();
    }

    /** The numbers of {@code bonds all}: principal and interest maturing, interest paid and its part from the reserve. */
    private static long[] bondsAll(MinecraftServer server) {
        List<Component> got = new ArrayList<>();
        CommandSource rec = new CommandSource() {
            @Override public void sendSystemMessage(Component c) { got.add(c); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        };
        try {
            server.getCommands().getDispatcher().execute("mio_icif market bonds all", server.createCommandSourceStack().withSource(rec).withPermission(4));
        } catch (CommandSyntaxException e) {
            throw new AssertionError(e.getMessage(), e);
        }
        long[] out = {-1, -1, -1, -1};
        for (Component c : got) {
            if (!(c.getContents() instanceof TranslatableContents t)) continue;
            int at = t.getKey().equals("command.mio_icif.bonds.all_due") ? 0 : t.getKey().equals("command.mio_icif.bonds.all_paid") ? 2 : -1;
            if (at < 0) continue;
            out[at] = Long.parseLong(String.valueOf(t.getArgs()[0]).replace(",", ""));
            out[at + 1] = Long.parseLong(String.valueOf(t.getArgs()[1]).replace(",", ""));
        }
        if (out[0] < 0 || out[2] < 0) throw new AssertionError("bonds all: no maturing / paid line in " + got);
        return out;
    }
}
