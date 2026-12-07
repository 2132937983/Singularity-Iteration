package com.miophas.singularity_iteration.common;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Mod configuration file.
 * It contains the settings for the futures machine and other features. */
@SuppressWarnings("null")
public class Singularity_Iteration_Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // ==================== Futures machine settings ====================
    private static final ModConfigSpec.Builder FUTURE_BUILDER = BUILDER.push("FutureMarket");

    // Futures commodities moved to datapacks in 0.1.7.32: data/<namespace>/si_futures/*.json
    // (see FutureCommodityLoader). The old "commodities" list here is ignored and removed.

    // 0.1.10.25 (X1): buying and selling have separate limits. Buying from the market burns coins and is limited by the
    // market's stock; selling is limited by the sell depth (below). Before, both shared "maxDailyItems" (100 items a day).
    public static final ModConfigSpec.IntValue FUTURE_BUY_ITEMS_PER_DAY = FUTURE_BUILDER
            .comment("Items a player can buy from the market each day, all commodities together (0.1.10.25). 0 = no limit (the market's stock limits it).",
                     "Before 0.1.10.25 \"maxDailyItems\" (100) counted buying and selling together.")
            .defineInRange("buyItemsPerDay", 0, 0, 1_000_000);

    // 每页显示货品数量
    public static final ModConfigSpec.IntValue FUTURE_ITEMS_PER_PAGE = FUTURE_BUILDER
            .comment("每页显示货品数量")
            .defineInRange("itemsPerPage", 5, 1, 20);

    // Energy that each trade uses.
    public static final ModConfigSpec.IntValue FUTURE_ENERGY_PER_TRADE = FUTURE_BUILDER
            .comment("Energy that each trade uses (EU)")
            .defineInRange("energyPerTrade", 10, 0, 10000);

    // Energy capacity of the futures machine.
public static final ModConfigSpec.IntValue FUTURE_ENERGY_CAPACITY = FUTURE_BUILDER
            .comment("Energy capacity of the futures machine (EU)")
            .defineInRange("energyCapacity", 10000, 1000, 1000000);

    // Maximum energy input of the futures machine.
public static final ModConfigSpec.IntValue FUTURE_MAX_RECEIVE = FUTURE_BUILDER
            .comment("Maximum energy input of the futures machine (EU/t)")
            .defineInRange("maxReceive", 100, 1, 10000);

    // Minimum price multiplier, relative to the base price.
public static final ModConfigSpec.DoubleValue FUTURE_MIN_PRICE_MULTIPLIER = FUTURE_BUILDER
            .comment("Minimum price multiplier", "The lowest price, as a multiple of the base price", "Example: 0.1 sets the lowest price to 10% of the base price")
            .defineInRange("minPriceMultiplier", 0.1, 0.01, 1.0);

    // Maximum price multiplier, relative to the base price.
public static final ModConfigSpec.DoubleValue FUTURE_MAX_PRICE_MULTIPLIER = FUTURE_BUILDER
            .comment("Maximum price multiplier", "The highest price, as a multiple of the base price", "Example: 10.0 sets the highest price to 10 times the base price")
            .defineInRange("maxPriceMultiplier", 10.0, 1.0, 100.0);

    // 0.1.10.20 (M1): the market quotes two prices, and buys only a limited amount of each commodity per day.
    public static final ModConfigSpec.DoubleValue FUTURE_SPREAD = FUTURE_BUILDER
            .comment("Bid-ask spread as a fraction of the price (0.1.10.20)",
                     "A purchase costs price x (1 + spread / 2); a sale pays price x (1 - spread / 2).",
                     "Before 0.1.10.20 both were the price (0), so buying low and selling after the price came back made coins without risk.")
            .defineInRange("spread", 0.06, 0.0, 0.5);
    // 0.1.10.25 (X1): the sell depth replaces "systemBuyPerDay" (256 items of a commodity a day for all players, 30 % fall).
    public static final ModConfigSpec.IntValue EXCHANGE_SELL_DEPTH_PLAYER = FUTURE_BUILDER
            .comment("Personal sell depth in items (0.1.10.25): each item a player sold of a commodity today lowers that player's bid by the factor exp(-1/depth).",
                     "One player can never take more than price x 0.97 / (1/player + 1/server) coins of one commodity in a day. A datapack commodity can set its own depth.")
            .defineInRange("sellDepthPlayer", 256, 1, 1_000_000);
    public static final ModConfigSpec.IntValue EXCHANGE_SELL_DEPTH_SERVER = FUTURE_BUILDER
            .comment("Server sell depth in items (0.1.10.25): every item sold of a commodity by anyone, not yet exported, lowers all bids by exp(-1/depth).",
                     "All players together (any number of accounts) can take at most price x 0.97 x depth coins of one commodity on the first day,",
                     "and about a quarter of that every day while the export share is 0.5.")
            .defineInRange("sellDepthServer", 1024, 1, 10_000_000);
    public static final ModConfigSpec.DoubleValue EXCHANGE_SELL_EXPORT = FUTURE_BUILDER
            .comment("Share of the sell pressure that the market passes on (exports) each game day (0.1.10.25); the bids recover by this share each day")
            .defineInRange("sellExportPerDay", 0.5, 0.05, 1.0);
    public static final ModConfigSpec.IntValue EXCHANGE_SELL_ALLOWANCE = FUTURE_BUILDER
            .comment("Coins a player can receive from the market for sales each day (0.1.10.25); unused coins carry over up to sellAllowanceDays days. 0 = no limit.",
                     "Coins from trades between players do not count.")
            .defineInRange("sellAllowancePerDay", 50_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue EXCHANGE_SELL_ALLOWANCE_DAYS = FUTURE_BUILDER
            .comment("Days of sellAllowancePerDay that a player can keep (0.1.10.25)")
            .defineInRange("sellAllowanceDays", 3, 1, 30);
    public static final ModConfigSpec.BooleanValue EXCHANGE_SELL_ALLOWANCE_SINGLEPLAYER = FUTURE_BUILDER
            .comment("Use sellAllowancePerDay in single player as well (0.1.10.25). Off by default: the depths alone limit a single player.")
            .define("sellAllowanceInSingleplayer", false);

    // 0.1.10.21 (M2-M5): the SI exchange.
    public static final ModConfigSpec.DoubleValue EXCHANGE_FEE = FUTURE_BUILDER
            .comment("Fee on trades between players, as a fraction of the price; the seller pays it and it is destroyed (0.1.10.21)")
            .defineInRange("exchangeFee", 0.01, 0.0, 0.2);
    public static final ModConfigSpec.IntValue EXCHANGE_IMPORT_PER_DAY = FUTURE_BUILDER
            .comment("Items of one commodity that the market can import each day when its treasury is empty (0.1.10.21)",
                     "The market sells its treasury stock (the items it bought) first. 0 = the market sells only what it owns.")
            .defineInRange("importPerDay", 64, 0, 100_000);
    public static final ModConfigSpec.DoubleValue EXCHANGE_IMPORT_PREMIUM = FUTURE_BUILDER
            .comment("Extra price of imported items over the purchase price (0.1.10.21)")
            .defineInRange("importPremium", 0.1, 0.0, 2.0);
    public static final ModConfigSpec.IntValue EXCHANGE_LISTING_REQUESTERS = FUTURE_BUILDER
            .comment("Different players whose commissions for an item are needed to list it on the exchange (multiplayer, 0.1.10.21)")
            .defineInRange("listingRequesters", 3, 1, 100);
    public static final ModConfigSpec.IntValue EXCHANGE_LISTING_FULFILLED = FUTURE_BUILDER
            .comment("Delivered commissions for an item within 7 days that list it (single player: on different days, 0.1.10.21)")
            .defineInRange("listingFulfilled", 3, 1, 100);
    public static final ModConfigSpec.IntValue EXCHANGE_LISTING_MIN_PLAY_MINUTES = FUTURE_BUILDER
            .comment("Play time a requester needs before their commissions count as demand for a listing (0.1.10.21)")
            .defineInRange("listingMinPlayMinutes", 120, 0, 100_000);
    public static final ModConfigSpec.IntValue EXCHANGE_UU_DEPTH = FUTURE_BUILDER
            .comment("Crafting depth from which a player listing is traded in UU-matter instead of coins (0.1.10.21)",
                     "Depth 0: no recipe makes the item; each processing step adds 1. 0 = always UU-matter, 99 = always coins.")
            .defineInRange("uuDepth", 3, 0, 99);
    // 0.1.10.26 (X3): the system bounties in three tiers replace "systemCommissionsPerDay" (3 market commissions a day, the
    // reward 1.15 x the ask paid in new coins). A datapack can set all of these in data/<ns>/si_exchange/economy.json; a
    // value changed here wins over the datapack.
    public static final ModConfigSpec.IntValue BOUNTY_NORMAL_MIN = FUTURE_BUILDER
            .comment("NORMAL bounties the board keeps open: at least this many on a day (0.1.10.26). The number for a day is drawn from bountyNormalMin..bountyNormalMax.")
            .defineInRange("bountyNormalMin", 3, 0, 20);
    public static final ModConfigSpec.IntValue BOUNTY_NORMAL_MAX = FUTURE_BUILDER
            .comment("NORMAL bounties the board keeps open: at most this many on a day (0.1.10.26)")
            .defineInRange("bountyNormalMax", 5, 0, 20);
    public static final ModConfigSpec.IntValue BOUNTY_NORMAL_VALUE = FUTURE_BUILDER
            .comment("Value in coins of a generated NORMAL request (0.1.10.26): each one asks for value x 0.5..1.5 at the market's ask,",
                     "bountyNormalMinQuantity..bountyNormalMaxQuantity items (a commodity outside that range is not asked for).")
            .defineInRange("bountyNormalValue", 4000, 10, 100_000_000);
    public static final ModConfigSpec.IntValue BOUNTY_NORMAL_DAYS = FUTURE_BUILDER
            .comment("Days a NORMAL bounty stays open (0.1.10.26)")
            .defineInRange("bountyNormalDays", 3, 1, 30);
    public static final ModConfigSpec.DoubleValue BOUNTY_NORMAL_MULTIPLIER = FUTURE_BUILDER
            .comment("Reward of a NORMAL bounty as a multiple of the value of what it asks for (0.1.10.26)")
            .defineInRange("bountyNormalMultiplier", 1.15, 0.1, 10.0);
    public static final ModConfigSpec.IntValue BOUNTY_NORMAL_MIN_QUANTITY = FUTURE_BUILDER
            .comment("Fewest items a generated NORMAL request asks for (0.1.10.26)")
            .defineInRange("bountyNormalMinQuantity", 16, 1, 100_000);
    public static final ModConfigSpec.IntValue BOUNTY_NORMAL_MAX_QUANTITY = FUTURE_BUILDER
            .comment("Most items a generated NORMAL request asks for (0.1.10.26)")
            .defineInRange("bountyNormalMaxQuantity", 256, 1, 100_000);
    public static final ModConfigSpec.IntValue BOUNTY_ADVANCED_MIN = FUTURE_BUILDER
            .comment("ADVANCED bounties posted in a market week (7 days): at least (0.1.10.26). They come from the datapack tables (si_exchange/bounties).")
            .defineInRange("bountyAdvancedPerWeekMin", 2, 0, 21);
    public static final ModConfigSpec.IntValue BOUNTY_ADVANCED_MAX = FUTURE_BUILDER
            .comment("ADVANCED bounties posted in a market week: at most (0.1.10.26)")
            .defineInRange("bountyAdvancedPerWeekMax", 3, 0, 21);
    public static final ModConfigSpec.IntValue BOUNTY_ADVANCED_DAYS = FUTURE_BUILDER
            .comment("Days an ADVANCED bounty stays open (0.1.10.26)")
            .defineInRange("bountyAdvancedDays", 7, 1, 60);
    public static final ModConfigSpec.DoubleValue BOUNTY_ADVANCED_MULTIPLIER = FUTURE_BUILDER
            .comment("Reward of an ADVANCED bounty as a multiple of the value of what it asks for (0.1.10.26)")
            .defineInRange("bountyAdvancedMultiplier", 1.3, 0.1, 10.0);
    public static final ModConfigSpec.DoubleValue BOUNTY_ADVANCED_SHARE = FUTURE_BUILDER
            .comment("Share of an ADVANCED bounty's value one player may deliver in multiplayer, until its last day (0.1.10.26). 1 = no limit.")
            .defineInRange("bountyAdvancedPlayerShare", 0.5, 0.05, 1.0);
    public static final ModConfigSpec.DoubleValue BOUNTY_SPECIAL_CHANCE = FUTURE_BUILDER
            .comment("Chance per market day that a SPECIAL bounty is posted (0.1.10.26)")
            .defineInRange("bountySpecialChancePerDay", 0.05, 0.0, 1.0);
    public static final ModConfigSpec.IntValue BOUNTY_SPECIAL_MAX_OPEN = FUTURE_BUILDER
            .comment("SPECIAL bounties open at the same time, at most (0.1.10.26)")
            .defineInRange("bountySpecialMaxOpen", 1, 0, 8);
    public static final ModConfigSpec.IntValue BOUNTY_SPECIAL_DAYS = FUTURE_BUILDER
            .comment("Days a SPECIAL bounty stays open (0.1.10.26)")
            .defineInRange("bountySpecialDays", 7, 1, 60);
    public static final ModConfigSpec.IntValue BOUNTY_ISSUE_NORMAL = FUTURE_BUILDER
            .comment("Items that NORMAL bounties may create as rewards in a market week (reward source \"issue\", counted when posted; 0.1.10.26)")
            .defineInRange("bountyIssuePerWeekNormal", 0, 0, 1_000_000);
    public static final ModConfigSpec.IntValue BOUNTY_ISSUE_ADVANCED = FUTURE_BUILDER
            .comment("Items that ADVANCED bounties may create as rewards in a market week (0.1.10.26)")
            .defineInRange("bountyIssuePerWeekAdvanced", 16, 0, 1_000_000);
    public static final ModConfigSpec.IntValue BOUNTY_ISSUE_SPECIAL = FUTURE_BUILDER
            .comment("Items that SPECIAL bounties may create as rewards in a market week (0.1.10.26)")
            .defineInRange("bountyIssuePerWeekSpecial", 1, 0, 1_000_000);
    public static final ModConfigSpec.IntValue BOUNTY_UU_PER_WEEK = FUTURE_BUILDER
            .comment("UU-matter (mB) that bounties of all tiers may pay as rewards in a market week (0.1.10.26)")
            .defineInRange("bountyUuPerWeek", 4000, 0, 1_000_000_000);
    public static final ModConfigSpec.IntValue BOUNTY_TREASURY_LOW = FUTURE_BUILDER
            .comment("A generated NORMAL request asks only for commodities of which the market owns fewer than this many items (0.1.10.26)")
            .defineInRange("bountyTreasuryLow", 64, 0, 1_000_000);
    // 0.1.10.34: the pace of the bounties
    public static final ModConfigSpec.BooleanValue BOUNTY_RANDOM_DAYS = FUTURE_BUILDER
            .comment("Bounties stay open a random number of days by their rarity (common 3-7, uncommon 2-5, rare 1-4, legendary 1-3; at least",
                     "1 + log2(value / 4,000) days for a large one); fewer than 4 days pay a rush bonus of 5 % a day (0.1.10.34).",
                     "Off: the fixed days of the tiers (bountyNormalDays, bountyAdvancedDays, bountySpecialDays). A table's duration_days always wins.")
            .define("bountyRandomDays", true);
    public static final ModConfigSpec.IntValue BOUNTY_MIN_DAYS = FUTURE_BUILDER
            .comment("Fewest days a bounty with random days stays open (0.1.10.34)")
            .defineInRange("bountyMinDays", 1, 1, 60);
    public static final ModConfigSpec.IntValue BOUNTY_MAX_DAYS = FUTURE_BUILDER
            .comment("Most days a bounty with random days stays open (0.1.10.34)")
            .defineInRange("bountyMaxDays", 7, 1, 60);
    public static final ModConfigSpec.IntValue BOUNTY_ACCEPT_MAX = FUTURE_BUILDER
            .comment("NORMAL and ADVANCED bounties one player may claim at the same time (0.1.10.34). Only the claimant and their team deliver to a claimed bounty.")
            .defineInRange("bountyAcceptMax", 1, 1, 16);
    // 0.1.10.35: commissions and orders in hours of the server running, the treasury reserve, player shops
    public static final ModConfigSpec.IntValue COMMISSION_DEFAULT_HOURS = FUTURE_BUILDER
            .comment("Hours a new commission lasts unless the poster picks others (0.1.10.35). The clock is the world's game time: it",
                     "runs while the server runs and does not move with /time set.")
            .defineInRange("commissionDefaultHours", 24, 1, 168);
    public static final ModConfigSpec.IntValue COMMISSION_MAX_HOURS = FUTURE_BUILDER
            .comment("Most hours a commission may last (0.1.10.35)")
            .defineInRange("commissionMaxHours", 168, 1, 168);
    public static final ModConfigSpec.IntValue ORDER_HOURS = FUTURE_BUILDER
            .comment("Hours a resting order of the order book lasts (0.1.10.35; before: 7 market days)")
            .defineInRange("orderHours", 72, 1, 168);
    public static final ModConfigSpec.IntValue RESERVE_WEEKS = FUTURE_BUILDER
            .comment("Treasury reserve (0.1.10.35): fees go into a coin reserve instead of being destroyed, and bounty coin rewards come",
                     "from it first. Its cap is this many market weeks of NORMAL bounty rewards; above the cap fees are destroyed.",
                     "0 = no reserve (every fee destroyed, as before).")
            .defineInRange("reserveWeeks", 4, 0, 52);
    public static final ModConfigSpec.BooleanValue SHOPS_ENABLED = FUTURE_BUILDER
            .comment("Player shops on the commission board (0.1.10.35)")
            .define("shopsEnabled", true);
    public static final ModConfigSpec.IntValue SHOP_MAX_OFFERS = FUTURE_BUILDER
            .comment("Offers of one player's shop (0.1.10.35)")
            .defineInRange("shopMaxOffers", 12, 1, 54);
    public static final ModConfigSpec.IntValue SHOP_STACKS = FUTURE_BUILDER
            .comment("Storage of one shop in stacks: the goods in stock and the items customers gave (0.1.10.35)")
            .defineInRange("shopStacks", 54, 9, 270);
    public static final ModConfigSpec.IntValue SHOP_OFFER_FEE = FUTURE_BUILDER
            .comment("Coins a new shop offer costs; they go to the treasury reserve (0.1.10.35)")
            .defineInRange("shopOfferFee", 50, 0, 1_000_000);
    public static final ModConfigSpec.IntValue SHOP_UPKEEP = FUTURE_BUILDER
            .comment("Coins each shop offer costs per upkeep period (shopUpkeepHours; the name is that of 0.1.10.35, when the period was a",
                     "market week), from the owner's coin account; an offer whose upkeep is not paid pauses (0.1.10.35)",
                     "每个商店出售项每个维护周期（shopUpkeepHours）的维护费，从店主的货币账户扣除；付不起的出售项暂停")
            .defineInRange("shopUpkeepPerWeek", 10, 0, 1_000_000);
    // 0.1.10.42: the upkeep period of the shops, the futures collateral cap, the wealth ranking
    public static final ModConfigSpec.IntValue SHOP_UPKEEP_HOURS = FUTURE_BUILDER
            .comment("Hours of the server running between two upkeep payments of a shop (0.1.10.42; before: a market week, about 2 h 20 min)",
                     "商店两次缴纳维护费之间的服务器运行小时数（0.1.10.42；此前为一个市场周，约 2 小时 20 分钟）")
            .defineInRange("shopUpkeepHours", 24, 1, 168);
    public static final ModConfigSpec.IntValue SHOP_UPKEEP_MAX = FUTURE_BUILDER
            .comment("Most coins one shop pays per upkeep period, however many offers it has (0 = no cap) (0.1.10.42)",
                     "一个商店每个维护周期最多缴纳的维护费，无论出售项多少（0 = 不限）（0.1.10.42）")
            .defineInRange("shopUpkeepMaxPerShop", 60, 0, 1_000_000);
    public static final ModConfigSpec.IntValue FUTURES_MAX_OPEN_COLLATERAL = FUTURE_BUILDER
            .comment("Most coins of collateral one player's open futures hold in multiplayer (0 = no cap; single player has no cap) (0.1.10.42)",
                     "多人游戏中一名玩家未到期期货的保证金合计上限（0 = 不限；单人游戏不限）（0.1.10.42）")
            .defineInRange("futuresMaxOpenCollateral", 5_000_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.BooleanValue WEALTH_RANKING = FUTURE_BUILDER
            .comment("The wealth ranking of the exchange: total assets per player on the treasury page and /siteration market wealth (0.1.10.42)",
                     "交易所的资产排行：国库页与 /siteration market wealth 显示每名玩家的总资产（0.1.10.42）")
            .define("wealthRanking", true);
    // 0.1.10.43: treasury bonds and the treasury fund
    public static final ModConfigSpec.BooleanValue BONDS_ENABLED = FUTURE_BUILDER
            .comment("Treasury bonds on the treasury page: 7 or 28 market days, 1,000 coins a unit, a weekly rate that follows the stabiliser (0.1.10.43)",
                     "国库页的国债：7 或 28 个市场日，每单位 1,000 货币，周利率随稳定器变化（0.1.10.43）")
            .define("bondsEnabled", true);
    public static final ModConfigSpec.IntValue BOND_MAX_PER_PLAYER = FUTURE_BUILDER
            .comment("Most coins of bond principal one player holds (0 = no cap) (0.1.10.43)",
                     "一名玩家持有的国债本金上限（0 = 不限）（0.1.10.43）")
            .defineInRange("bondMaxPerPlayer", 1_000_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.DoubleValue BOND_MAX_SUPPLY_PERCENT = FUTURE_BUILDER
            .comment("All bonds together hold at most this percent of the stabiliser's money supply estimate; above it no new bonds are sold (0 = no cap) (0.1.10.43)",
                     "全部国债本金合计不超过稳定器货币量估算的此百分比；超过后停止发行新国债（0 = 不限）（0.1.10.43）")
            .defineInRange("bondMaxSupplyPercent", 25.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue TREASURY_FUND = FUTURE_BUILDER
            .comment("The treasury fund: units of 1,000 coins share the treasury's realised profit and loss of each market week (0.1.10.43)",
                     "国库运用基金：每单位 1,000 货币，分享国库每个市场周的已实现盈亏（0.1.10.43）")
            .define("treasuryFund", true);
    // 0.1.10.38: the data plan of the Portable Futures Trader
    public static final ModConfigSpec.IntValue PORTABLE_TRADER_PLAN_COINS = FUTURE_BUILDER
            .comment("Industrial Coins the Portable Futures Trader's data plan costs per period, from the coin account and the inventory (0 = free) (0.1.10.38)",
                    "便携期货交易终端的流量套餐每期费用（工业货币，从货币账户与物品栏扣除；0 = 免费）")
            .defineInRange("portableTraderPlanCoins", 200, 0, 1_000_000);
    public static final ModConfigSpec.IntValue PORTABLE_TRADER_PLAN_DAYS = FUTURE_BUILDER
            .comment("Market days one data plan period covers (a market day is one Minecraft day) (0.1.10.38)",
                    "一期流量套餐覆盖的市场日数（一个市场日 = 一个 Minecraft 日）")
            .defineInRange("portableTraderPlanDays", 30, 1, 3650);
    public static final ModConfigSpec.IntValue SHOP_IDLE_DAYS = FUTURE_BUILDER
            .comment("A shop whose owner was not online on this many days on which the server ran is idle: listed last, still trades (0.1.10.35)")
            .defineInRange("shopIdleDays", 7, 1, 365);
    public static final ModConfigSpec.IntValue SHOP_CLOSE_DAYS = FUTURE_BUILDER
            .comment("A shop whose owner was not online on this many days on which the server ran closes; its goods, coins and proceeds",
                     "go to the owner's mailbox (0.1.10.35)")
            .defineInRange("shopCloseDays", 30, 1, 3650);

    // 0.1.10.28 (X4): the coin <-> UU board, the scrap sink, the stabiliser
    public static final ModConfigSpec.BooleanValue EXCHANGE_UU_BOARD = FUTURE_BUILDER
            .comment("Players trade UU-matter for coins on an order book (lots of 100 mB; 0.1.10.28). The market never buys or sells UU-matter.")
            .define("uuBoard", true);
    public static final ModConfigSpec.DoubleValue EXCHANGE_SCRAP_THRESHOLD = FUTURE_BUILDER
            .comment("Scrap sink (0.1.10.28): with the option, the items an instant sale leaves are recycled (the SI recycler's rate, scrap 1/8)",
                     "when the next bid is below this share of the bid without pressure (and below 1 coin in any case). 0 = no sink.")
            .defineInRange("scrapThreshold", 0.05, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue EXCHANGE_STABILIZER = FUTURE_BUILDER
            .comment("Stabiliser (0.1.10.28): when the net coins the market created in the last 7 days pass the target, the sell depths and the",
                     "daily allowance shrink step by step (they grow back below 80 % of the target)")
            .define("stabilizerEnabled", false);
    public static final ModConfigSpec.IntValue EXCHANGE_STABILIZER_PER_PLAYER = FUTURE_BUILDER
            .comment("Stabiliser target: net coins a week per player who sold to the market in the last 7 days (0.1.10.28)")
            .defineInRange("stabilizerTargetPerPlayerWeek", 100_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.DoubleValue EXCHANGE_STABILIZER_PERCENT = FUTURE_BUILDER
            .comment("Stabiliser target: net coins a week in percent of the money supply (the net coins since the record began), when that is more (0.1.10.28)")
            .defineInRange("stabilizerTargetPercentPerWeek", 2.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue EXCHANGE_STABILIZER_STEP = FUTURE_BUILDER
            .comment("Stabiliser: the change of the factor per market day (0.1.10.28)")
            .defineInRange("stabilizerStep", 0.05, 0.001, 0.5);
    public static final ModConfigSpec.DoubleValue EXCHANGE_STABILIZER_MIN = FUTURE_BUILDER
            .comment("Stabiliser: the lowest factor of the sell depths and the allowance (0.1.10.28)")
            .defineInRange("stabilizerMinFactor", 0.5, 0.05, 1.0);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder FUTURE_POP = BUILDER.pop();
    // ==================== End of futures machine settings ====================

    // ==================== Nuclear explosion settings ====================
    private static final ModConfigSpec.Builder NUCLEAR_BUILDER = BUILDER.push("NuclearExplosion");

    // 核爆地形毁伤总开关；已存在的污染地形与辐射区不会被回滚。
    public static final ModConfigSpec.BooleanValue ENABLE_NUCLEAR_EXPLOSION = NUCLEAR_BUILDER
            .comment("是否启用核弹及核反应堆的核爆地形毁伤",
                     "false：新爆炸退化为局部普通爆炸，仅移除装置自身，不破坏周围地形",
                     "已排队的压力毁伤与辐射转化暂停；重新开启后继续，已有污染及辐射区不回滚")
            .define("enableNuclearExplosion", true);
    public static final ModConfigSpec.DoubleValue NUKE_EXPLOSION_MULTIPLIER = NUCLEAR_BUILDER
            .comment("核弹当量倍率，只影响核弹，不影响反应堆及采矿镭射枪",
                     "倍率作用于原装药当量；保留当量 1000000、毁伤半径 2000 的上限",
                     "0：禁用核弹的核爆部分，退化为不破坏周围地形的局部普通爆炸")
            .defineInRange("nukeExplosionMultiplier", 1.0, 0.0, 16.0);

    public static final ModConfigSpec.DoubleValue REACTOR_EXPLOSION_MULTIPLIER = NUCLEAR_BUILDER
            .comment("反应堆爆炸倍率，只影响反应堆；基础半径为 8 + 4 × 有效燃料单元数",
                     "先应用倍率与隔板减免，再受 reactorExplosionPowerLimit 限制；0 暂停事故及高温环境效果",
                     "已提交事故固定保存当时威力，调整非零倍率不会重算该次事故")
            .defineInRange("reactorExplosionMultiplier", 1.0, 0.0, 16.0);
    public static final ModConfigSpec.IntValue REACTOR_EXPLOSION_POWER_LIMIT = NUCLEAR_BUILDER
            .comment("反应堆爆炸威力上限；最大水平半径为此值的两倍",
                     "默认 45 对应最大半径 90 格；0 暂停事故及高温环境效果，已提交事故不重算")
            .defineInRange("reactorExplosionPowerLimit", 45, 0, 1000);
    // 0.1.11.94：聚变堆熔毁的核爆威力
    public static final ModConfigSpec.DoubleValue FUSION_EXPLOSION_MULTIPLIER = NUCLEAR_BUILDER
            .comment("聚变堆熔毁（包层热量到达上限）时的核爆威力倍率，相对核反应堆的爆炸威力上限 reactorExplosionPowerLimit",
                     "威力 = 此倍率 × reactorExplosionPowerLimit，默认 50 × 45 = 2250（核反应堆最强爆炸的 50 倍）",
                     "爆炸以环面中心为中心，最大水平半径为威力的两倍，但不超过 2000 格",
                     "0：聚变堆不爆炸，包层过热只使等离子体破裂；enableNuclearExplosion=false 时退化为不破坏周围地形的局部爆炸")
            .defineInRange("fusionExplosionMultiplier", 50.0, 0.0, 1000.0);
    // 0.1.11.137：聚变堆熔毁默认不再是核爆
    public static final ModConfigSpec.BooleanValue FUSION_NUCLEAR_MELTDOWN = NUCLEAR_BUILDER
            .comment("聚变堆熔毁是否按旧规则（0.1.11.94–136）引发核爆，威力由 fusionExplosionMultiplier 决定",
                     "false（默认）：熔毁为超导磁体储能释放的普通爆炸（环面中心威力 16，等离子体环上 8 个线圈旁各威力 8），并留下 48 格的放射性污染区",
                     "托卡马克里只有几克燃料，物理上不可能发生核爆；fusionExplosionMultiplier 为 0 时两种熔毁都不会发生")
            .define("fusionNuclearMeltdown", false);
    // 0.1.10.37：核爆把深层矿石转为深层铱矿石的概率
    public static final ModConfigSpec.DoubleValue NUKE_IRIDIUM_ORE_CHANCE = NUCLEAR_BUILDER
            .comment("核弹与反应堆核爆把爆炸范围内每个深层矿石（#siteration:nuke_transmutable）转为深层铱矿石的概率",
                     "默认 0.0002（0.02%）；1 为全部转换，0 关闭；每次爆炸保存爆炸时的值，调整后不影响已发生的爆炸",
                     "每个位置的结果由爆炸与坐标决定，存档重进后继续处理不会重新抽取")
            .defineInRange("nukeIridiumOreChance", 0.0002, 0.0, 1.0);

    // 蘑菇云粒子数量倍率
    public static final ModConfigSpec.BooleanValue NUCLEAR_FLASH = NUCLEAR_BUILDER
            .comment("Enable transient nuclear explosion screen flash")
            .define("nuclearExplosionFlash", true);
    public static final ModConfigSpec.BooleanValue NUCLEAR_CAMERA_SHAKE = NUCLEAR_BUILDER
            .comment("Enable transient shock-front camera shake")
            .define("nuclearExplosionCameraShake", true);

    public static final ModConfigSpec.DoubleValue MUSHROOM_CLOUD_PARTICLE_MULTIPLIER = NUCLEAR_BUILDER
            .comment("Nuclear cloud density: 1.0 = 768 parcels, 0 disables the cloud",
                     "Capped at 1536 parcels per cloud, four simultaneous clouds per client")
            .defineInRange("mushroomCloudParticleMultiplier", 1.0, 0.0, 10.0);

    // 采矿镭射枪是否启用超高能爆破模式
    public static final ModConfigSpec.BooleanValue ENABLE_LASER_NUCLEAR_EXPLOSIVE = NUCLEAR_BUILDER
            .comment("采矿镭射枪是否启用超高能爆破模式",
                    "true = 启用超高能爆破模式，玩家可以切换到该模式并使用镭射枪产生极强爆炸",
                    "false = 禁止该模式发射，已有该模式弹丸也不会引爆",
                    "超高能爆破模式会产生100倍TNT当量的爆炸，具有极大的破坏力")
            .define("enableLaserNuclearExplosive", false);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder NUCLEAR_POP = BUILDER.pop();
    // ==================== End of nuclear explosion settings ====================

    // ==================== Weapons (0.1.11.197, tool overhaul T4, decision D6) ====================
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder WEAPONS_BUILDER = BUILDER.push("Weapons");

    public static final ModConfigSpec.BooleanValue WEAPONS_DAMAGE_TERRAIN = WEAPONS_BUILDER
            .comment("Whether the blasts of player weapons (electric plasma gun, rocket launcher, plasma launcher) break blocks,",
                     "and whether the plasma launcher's bolt melts, clears and lights blocks along its path.",
                     "Claims and other protection still apply when this is on. Off: the weapons only hurt entities.",
                     "玩家武器（电力等离子枪、火箭发射器、等离子发射器）的爆炸是否破坏方块，等离子发射器的弹体是否熔化、清除、点燃沿途方块。",
                     "开启时领地保护照样生效；关闭时这些武器只伤害实体。")
            .define("weaponsDamageTerrain", true);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder WEAPONS_POP = BUILDER.pop();

    /** {@link #WEAPONS_DAMAGE_TERRAIN}, or its default (on) before the config is loaded. */
    public static boolean weaponsDamageTerrain() {
        try {
            return WEAPONS_DAMAGE_TERRAIN.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    // ==================== Terrain transformer settings ====================
    private static final ModConfigSpec.Builder TERRA_BUILDER = BUILDER.push("TerraELC");

    // Number of blocks that the terrain transformer processes each tick.
public static final ModConfigSpec.IntValue TERRA_BLOCKS_PER_TICK = TERRA_BUILDER
            .comment("Number of blocks that the terrain transformer processes each tick",
                    "A larger value makes the conversion faster, but it can cause lag",
                    "Recommended maximum: 500")
            .defineInRange("blocksPerTick", 100, 1, 1000);

    // Range (radius) of the terrain transformer.
public static final ModConfigSpec.IntValue TERRA_RANGE = TERRA_BUILDER
            .comment("Range of the terrain transformer (radius)",
                    "The radius of the sphere around the machine",
                    "Default: 128 blocks (256 blocks diameter)")
            .defineInRange("range", 128, 16, 256);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder TERRA_POP = BUILDER.pop();
    // ==================== End of terrain transformer settings ====================

    // ==================== Scanner settings ====================
    private static final ModConfigSpec.Builder SCANNER_BUILDER = BUILDER.push("Scanner");

    // UU物质消耗倍率
    public static final ModConfigSpec.DoubleValue SCANNER_UU_MULTIPLIER = SCANNER_BUILDER
            .comment("旧版扫描机 UU 倍率：兼容保留，当前独立 UU 定价与扫描流程不读取此项")
            .defineInRange("uuMultiplier", 1.0, 0.01, 10000.0);

    // EU能量消耗倍率
    public static final ModConfigSpec.DoubleValue SCANNER_EU_MULTIPLIER = SCANNER_BUILDER
            .comment("旧版扫描机 EU 倍率：兼容保留，当前扫描固定为 3300 tick × 256 EU/t，不读取此项")
            .defineInRange("euMultiplier", 1.0, 0.01, 10000.0);

    // Custom UU/EU cost overrides for items.
public static final ModConfigSpec.ConfigValue<List<? extends String>> SCANNER_CUSTOM_COSTS = SCANNER_BUILDER
            .comment("Legacy scanner cost overrides. This setting is kept for compatibility. The current UU pricing and scan process do not read it.",
                    "Format: itemID = (UU cost, EU cost)",
                    "Example: minecraft:diamond = (10000, 5000000) sets the diamond cost to 10000 mB UU and 5000000 EU",
                    "These entries override the automatically calculated costs")
            .defineListAllowEmpty("customCosts",
                    List.of(
                            // Example entries. The default list is empty. Users add their own entries.
                ),
                    () -> "minecraft:stone = (100, 10000)",
                    Singularity_Iteration_Config::validateCustomCostConfig);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder SCANNER_POP = BUILDER.pop();
    // ==================== End of scanner settings ====================

    // ==================== 电网配置 ====================
    private static final ModConfigSpec.Builder ENERGY_NET_BUILDER = BUILDER.push("EnergyNet");

    // 是否启用不同电压等级导致的过载效果（电线熔毁/机器爆炸）
    public static final ModConfigSpec.BooleanValue ENERGY_NET_ENABLE_VOLTAGE_OVERLOAD = ENERGY_NET_BUILDER
            .comment("是否启用不同电压等级导致的过载效果",
                    "true = 启用过载效果，当电线或机器接收到超过其电压等级的能量时会被熔毁或爆炸",
                    "false = 禁用过载效果，电线和机器不会因电压不匹配而损坏，但仍会正常传输能量",
                    "服务端配置重载后生效；COMMON 配置不会自动同步到客户端")
            .define("enableVoltageOverload", true);

    // 0.1.11.32: distributionMode (fair / legacy) was removed; the fair share is the only distribution.
    public static final ModConfigSpec.ConfigValue<String> ENERGY_NET_LINE_LOSS = ENERGY_NET_BUILDER
            .comment("线路损耗模型 / Line loss model",
                    "proportional = 损耗 = 能量 × 电缆损耗 / 数据包电压；电压越高损耗比例越低。新配置文件的默认值（0.1.11.279 起）。",
                    "proportional = loss = energy * cable loss / packet voltage. A higher voltage has a lower loss fraction. Default of a new config file (since 0.1.11.279).",
                    "lossless = 无线损，损耗只用来挑路线（0.1.11.279 之前的默认值，已有的配置文件保持原值）。",
                    "lossless = no cable loss; the loss only chooses between routes (the default before 0.1.11.279; an existing config file keeps its value).")
            .define("lineLossModel", "proportional", value -> "lossless".equals(value) || "proportional".equals(value));

    // 0.1.10.22 (G3): order in which the fair distribution takes energy from the sources.
    public static final ModConfigSpec.ConfigValue<String> ENERGY_NET_DISPATCH_MODE = ENERGY_NET_BUILDER
            .comment("电源调度次序 / Dispatch order of the sources (0.1.10.22)",
                    "merit = 经济次序：先用必须运行的电源（太阳能、风力、水力、核能等），再用燃料发电机，最后用储能；燃料发电机仍为储能充电。默认值。",
                    "merit = merit order: must-run sources (solar, wind, water, nuclear...) first, then fuel generators, storage last; fuel still charges storage. Default.",
                    "economic = 经济调度：必须运行的电源 → 储能 → 燃料发电机；燃料不为储能充电（储能只由盈余充电）。",
                    "economic = economic dispatch: must-run sources, then storage, then fuel; fuel never charges storage (storage charges from surplus only).",
                    "rotation = 0.1.10.21 之前：所有发电机轮流，储能最后 / before 0.1.10.22: all generators take turns, storage last")
            .define("dispatchMode", "merit", value -> "merit".equals(value) || "economic".equals(value) || "rotation".equals(value));

    // 0.1.10.38: EU a wireless power node moves per tick (it was a fixed 32768)
    public static final ModConfigSpec.LongValue WIRELESS_NODE_TRANSFER = ENERGY_NET_BUILDER
            .comment("无线输电节点每 tick 的传输量（EU）/ EU a wireless power node moves per tick (0.1.10.38)",
                    "同时是节点的输入上限与输出上限；缓存为此值的 6 倍。默认 524288 = 64 个 IV 数据包（与核反应堆的最大输出相同）",
                    "Also the node's input and output limit per tick; its buffer holds 6 times this. Default 524288 = 64 IV packets (the reactor's maximum output)",
                    "节点的输入电压等级仍为 LuV（单个数据包超过 32768 EU 会爆炸）；修改后对之后加载的节点生效",
                    "The node's input voltage tier stays LuV (a packet above 32768 EU explodes it); applies to nodes loaded after the change")
            .defineInRange("wirelessNodeTransferPerTick", 524_288L, 32_768L, Integer.MAX_VALUE);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder ENERGY_NET_POP = BUILDER.pop();
    // ==================== 电网配置结束 ====================

    // ==================== 采矿机工作范围显示配置 ====================
    private static final ModConfigSpec.Builder MINER_RANGE_BUILDER = BUILDER.push("MinerRange");

    // 是否渲染采矿机工作范围边界
    public static final ModConfigSpec.BooleanValue MINER_RANGE_DISPLAY_ENABLED = MINER_RANGE_BUILDER
            .comment("是否渲染采矿机工作范围边界",
                    "true = 需要时显示贴着地面的全息范围（手持扳手或扫描器、打开界面、刚放好或范围改变时，以及开启工作范围预览时）",
                    "false = 关闭该渲染效果",
                    "最大范围由机器内安装的扫描器决定，可以在界面里用滑块调整")
            .define("enableRangeDisplay", true);

    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder MINER_RANGE_POP = BUILDER.pop();
    // ==================== 采矿机工作范围显示配置结束 ====================

    private static final ModConfigSpec.Builder REPRESSURIZER_BUILDER = BUILDER.push("SteamRepressurizer");
    public static final ModConfigSpec.IntValue REPRESSURIZER_STEAM_OUTPUT = REPRESSURIZER_BUILDER
        .comment("Output ordinary steam (mB) per 10 mB steam + 1 HU. At most 10 since 0.1.11.11: input and output are the same",
                 "steam here, so more than went in multiplied steam (and energy) when repressurizers were chained (IC2 used 16",
                 "because it converted into another mod's steam)")
        .defineInRange("steamPerSteam", 10, 1, 10);
    public static final ModConfigSpec.IntValue REPRESSURIZER_SUPERHEATED_OUTPUT = REPRESSURIZER_BUILDER
        .comment("Output ordinary steam (mB) per 10 mB superheated steam + 1 HU. At most 20 since 0.1.11.11 (superheated steam",
                 "costs twice the heat of steam; more made energy from nothing; IC2 used 32)")
        .defineInRange("steamPerSuperSteam", 20, 1, 20);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder REPRESSURIZER_POP = BUILDER.pop();

    // ==================== 0.1.11.258: the Scanner's prices ====================
    private static final ModConfigSpec.Builder SCANNER_PRICING_BUILDER = BUILDER.push("ScannerPricing");
    public static final ModConfigSpec.BooleanValue SCANNER_ESTIMATE_OTHER_MODS = BUILDER
        .comment("Other mods' items that have no price from a data pack, a recipe or a priced item of the same material: true lets",
                 "the Scanner estimate one from rarity, stack size or hardness (often far too low, so they can be copied cheaply);",
                 "false (default): they cannot be copied. A data pack can price single items (uu_replication).",
                 "Items of this mod and of the base game, and filled fluid containers, are never estimated.")
        .translation("siteration.configuration.scanner_estimate_other_mods")
        .define("estimateOtherMods", false);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder SCANNER_PRICING_POP = BUILDER.pop();

    // ==================== 0.1.8.4: Blueprint Builder UU supply ====================
    private static final ModConfigSpec.Builder BUILDER_BUILDER = BUILDER.push("BlueprintBuilder");
    public static final ModConfigSpec.BooleanValue BUILDER_REPLICATOR_SUPPLY = BUILDER_BUILDER
        .comment("When no Material Interface has a material, the Blueprint Builder orders it from an idle Replicator",
                 "in range that has the pattern (memory crystal or adjacent Pattern Storage). The Replicator pays the copy",
                 "with its own UU matter and energy at the usual price.")
        .translation("siteration.configuration.builder_replicator_supply")
        .define("replicatorSupply", true);
    public static final ModConfigSpec.IntValue BUILDER_REPLICATOR_RANGE = BUILDER_BUILDER
        .comment("Distance in blocks in which the Blueprint Builder finds Replicators.")
        .translation("siteration.configuration.builder_replicator_range")
        .defineInRange("replicatorRange", 16, 4, 64);
    // 0.1.11.182: blueprints uploaded from the players' own computers (the builder's Upload button, as Create's Schematic Table)
    public static final ModConfigSpec.BooleanValue BUILDER_UPLOADS = BUILDER_BUILDER
        .comment("Players may upload blueprints (.nbt, .litematic) from their own computer's schematics folder to the server with",
                 "the Blueprint Builder's Upload button, as Create's Schematic Table does. They are kept in schematics/uploads/<UUID>/.")
        .translation("siteration.configuration.builder_uploads")
        .define("uploads", true);
    public static final ModConfigSpec.IntValue BUILDER_UPLOAD_MAX_KB = BUILDER_BUILDER
        .comment("Largest blueprint file a player may upload, in KB (the compressed file).")
        .translation("siteration.configuration.builder_upload_max_kb")
        .defineInRange("uploadMaxKB", 2048, 16, 16384);
    public static final ModConfigSpec.IntValue BUILDER_UPLOAD_FILES = BUILDER_BUILDER
        .comment("Uploaded blueprints kept per player; the oldest go first.")
        .translation("siteration.configuration.builder_upload_files")
        .defineInRange("uploadFilesPerPlayer", 32, 1, 1024);
    // 0.1.11.189: the drones take a block in the way out (as mined with a pickaxe) and put the blueprint's block there
    public static final ModConfigSpec.BooleanValue BUILDER_CLEAR_OBSTRUCTIONS = BUILDER_BUILDER
        .comment("The Blueprint Builder's drones take out a block that stands where the blueprint has another one (its drops go to",
                 "the nearest Armory Material Interface) and build the blueprint's block. Blocks with a block entity (machines,",
                 "chests) and unbreakable blocks are never taken out; claim and protection mods are asked first.")
        .translation("siteration.configuration.builder_clear_obstructions")
        .define("clearObstructions", true);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder BUILDER_POP = BUILDER.pop();

    // ==================== 0.1.8.4: generator output ====================
    private static final ModConfigSpec.Builder GENERATOR_BUILDER = BUILDER
        .comment("Output multiplier of each EU generator (1.0 = stock EU/t). Fuel burns at the same speed,",
                 "so the multiplier is also the EU per unit of fuel. 0 switches the generator off.")
        .push("GeneratorOutput");
    public static final java.util.Map<String, ModConfigSpec.DoubleValue> GENERATOR_OUTPUT =
        com.miophas.singularity_iteration.common.energy.GeneratorOutput.define(GENERATOR_BUILDER);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder GENERATOR_POP = BUILDER.pop();

    // ==================== 0.1.8.5: nano suit units ====================
    private static final ModConfigSpec.Builder NANO_BUILDER = BUILDER
        .comment("Nano suit units (0.1.8.5): unit switches, PvP switches, nano core and burst numbers.")
        .push("NanoSuit");
    static {
        com.miophas.singularity_iteration.common.suit.nano.NanoConfig.define(NANO_BUILDER);
    }
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder NANO_POP = BUILDER.pop();

    // ==================== 0.1.9.0: frame cores ====================
    private static final ModConfigSpec.Builder CORE_BUILDER = BUILDER
        .comment("Frame cores (0.1.9.0): core switches and the arc discharge of the advanced propulsion core.")
        .push("FrameCores");
    static {
        com.miophas.singularity_iteration.common.suit.core.CoreConfig.define(CORE_BUILDER);
    }
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder CORE_POP = BUILDER.pop();

    // ==================== 0.1.10.0: quantum suit actions ====================
    private static final ModConfigSpec.Builder QUANTUM_BUILDER = BUILDER
        .comment("Quantum suit (0.1.10.0): action switches, PvP switches, coherence and action numbers, single-player slow motion.")
        .push("QuantumSuit");
    static {
        com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig.define(QUANTUM_BUILDER);
    }
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder QUANTUM_POP = BUILDER.pop();

    // ==================== 0.1.10.7: performance ====================
    private static final ModConfigSpec.Builder PERFORMANCE_BUILDER = BUILDER
        .comment("Performance (0.1.10.7).")
        .push("Performance");
    public static final ModConfigSpec.BooleanValue AUTOMATION_PACING = PERFORMANCE_BUILDER
        .comment("Item ejector / pulling upgrades (0.1.10.8: also the fluid ones): after a run that moved nothing, wait 4, 8, 16, then 20 ticks",
                 "before the next run (a change of the machine's inventory or tanks runs them at once). false = run every tick, as before 0.1.10.7.",
                 "物品弹出／抽入升级（0.1.10.8 起也包括流体升级）：一次未移动任何东西后，依次等待 4、8、16、20 tick 再运行（机器物品栏或储罐变化时立即运行）。false = 每 tick 运行（0.1.10.7 之前的行为）。")
        .define("automationPacing", true);
    public static final ModConfigSpec.BooleanValue MACHINE_SLEEP = PERFORMANCE_BUILDER
        .comment("Idle sleep (0.1.10.8): a macerator, electric furnace, extractor, compressor, recycler or metal former that stood idle",
                 "for 1 second skips its recipe checks until its inventory, settings or stored energy change (at the latest 1 second later).",
                 "false = check every tick, as before 0.1.10.8.",
                 "空闲休眠（0.1.10.8）：粉碎机、电炉、提取机、压缩机、回收机、金属成型机空闲 1 秒后，在物品栏、设置或储电变化之前（最迟 1 秒后）不再检查配方。",
                 "false = 每 tick 检查（0.1.10.8 之前的行为）。")
        .define("machineSleep", true);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder PERFORMANCE_POP = BUILDER.pop();

    // ==================== 0.1.10.38: crops ====================
    private static final ModConfigSpec.Builder CROPS_BUILDER = BUILDER
        .comment("Crops (0.1.10.38).")
        .push("Crops");
    public static final ModConfigSpec.BooleanValue CROPS_STRICT_IC2 = CROPS_BUILDER
        .comment("false = SI rules: Resistance lowers the environment requirement (1 per point), each missing quality point costs 2.5 % of the",
                 "growth points (compounding; the crop can die below 50 missing points), Growth 24+ spreads weeds by a chance that Resistance",
                 "lowers, and Weed-EX also protects empty crop sticks.",
                 "true = IC2 Experimental exactly: Resistance raises the requirement, each missing point costs 4 % (lethal below 25), Growth 24+",
                 "makes the crop a weed source from stage 2 (not harvestable), and an empty crop stick is always taken by weeds.",
                 "false = SI 规则：抗性降低环境需求（每点 1），每缺 1 点品质使生长点减少 2.5%（复合；缺 50 点以上可能死亡），生长 24 以上按概率扩散杂草（抗性降低该概率），",
                 "除草剂也保护空作物架。true = 与 IC2 Experimental 完全一致：抗性提高需求，每缺 1 点减少 4%（缺 25 点以上致命），生长 24 以上的作物自阶段 2 起成为杂草源（无法收获），",
                 "空作物架总会被杂草占据。")
        .define("strictIc2Rules", false);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder CROPS_POP = BUILDER.pop();

    // ==================== 0.1.10.11: chunk loaders ====================
    private static final ModConfigSpec.Builder CHUNK_LOADER_BUILDER = BUILDER
        .comment("Chunk loaders (0.1.10.11): server rules. A loader that stops for one of these rules also lets its own chunk unload;",
                 "it starts again by itself when the reason is gone (owner logs in, admin re-enables it, switch on again, budget freed).",
                 "Admins: /siteration chunkloaders (list, player, disable, enable, disable_all).",
                 "区块加载器（0.1.10.11）：服务器规则。因规则停止的加载器也会让自身所在区块卸载；原因消除后（所有者上线、管理员重新启用、开关重新打开、额度释放）自动恢复。",
                 "管理员命令：/siteration chunkloaders（list、player、disable、enable、disable_all）。")
        .translation("siteration.configuration.chunk_loaders").push("ChunkLoaders");
    public static final ModConfigSpec.BooleanValue CHUNK_LOADERS_ENABLED = CHUNK_LOADER_BUILDER
        .comment("false = every SI chunk loader releases its chunks (selections are kept). 关闭后所有 SI 区块加载器释放区块（保留选择）。")
        .translation("siteration.configuration.chunk_loaders.enabled").define("enabled", true);
    public static final ModConfigSpec.IntValue CHUNK_LOADERS_MAX_PER_LOADER = CHUNK_LOADER_BUILDER
        .comment("Chunks one loader may load (1-25). Over the limit it keeps its own chunk, then the nearest selected ones.",
                 "单个加载器可加载的区块数（1-25）。超出时优先保留自身区块，其次是最近的已选区块。")
        .translation("siteration.configuration.chunk_loaders.maxChunksPerLoader").defineInRange("maxChunksPerLoader", 25, 1, 25);
    public static final ModConfigSpec.IntValue CHUNK_LOADERS_MAX_PER_PLAYER = CHUNK_LOADER_BUILDER
        .comment("Chunks all loaders of one player may load together, in all dimensions. 0 = no limit. First come, first served.",
                 "同一玩家所有加载器（所有维度）合计可加载的区块数。0 = 不限。先到先得。")
        .translation("siteration.configuration.chunk_loaders.maxChunksPerPlayer").defineInRange("maxChunksPerPlayer", 0, 0, 1_000_000);
    public static final ModConfigSpec.IntValue CHUNK_LOADERS_MAX_LOADERS_PER_PLAYER = CHUNK_LOADER_BUILDER
        .comment("Active loaders per player. 0 = no limit. 每名玩家同时工作的加载器数。0 = 不限。")
        .translation("siteration.configuration.chunk_loaders.maxLoadersPerPlayer").defineInRange("maxLoadersPerPlayer", 0, 0, 100_000);
    public static final ModConfigSpec.IntValue CHUNK_LOADERS_OFFLINE_MINUTES = CHUNK_LOADER_BUILDER
        .comment("Minutes a loader keeps working after its owner logged off. -1 = always (as before 0.1.10.11), 0 = stop at once.",
                 "Loaders placed before 0.1.10.11 have no owner and are not affected.",
                 "所有者下线后加载器继续工作的分钟数。-1 = 一直工作（0.1.10.11 之前的行为），0 = 立即停止。0.1.10.11 之前放置的加载器没有所有者，不受影响。")
        .translation("siteration.configuration.chunk_loaders.offlineOwnerMinutes").defineInRange("offlineOwnerMinutes", -1, -1, 525_600);
    public static final ModConfigSpec.DoubleValue CHUNK_LOADERS_EU_PER_CHUNK = CHUNK_LOADER_BUILDER
        .comment("EU per loaded chunk and tick. 每个已加载区块每 tick 消耗的 EU。")
        .translation("siteration.configuration.chunk_loaders.euPerChunkPerTick").defineInRange("euPerChunkPerTick", 1.0, 0.0, 1_000_000.0);
    public static final ModConfigSpec.BooleanValue CHUNK_LOADERS_RANDOM_TICKS = CHUNK_LOADER_BUILDER
        .comment("true = loaded chunks get random ticks and natural mob spawning as if a player stood there (as before 0.1.10.11).",
                 "false = machines, block entities and entities keep running, but no random ticks (crops, leaves, fire) and no natural spawning: much cheaper.",
                 "true = 已加载区块像有玩家在场一样进行随机刻和自然生成（0.1.10.11 之前的行为）。",
                 "false = 机器、方块实体和实体照常运行，但没有随机刻（作物、树叶、火）和自然生成：开销小得多。")
        .translation("siteration.configuration.chunk_loaders.randomTicks").define("randomTicks", true);
    public static final ModConfigSpec.BooleanValue CHUNK_LOADERS_OWNER_ONLY_EDIT = CHUNK_LOADER_BUILDER
        .comment("true = only the owner (and operators) may change the chunk selection. true = 仅所有者（及管理员）可修改区块选择。")
        .translation("siteration.configuration.chunk_loaders.ownerOnlyEdit").define("ownerOnlyEdit", false);
    // 0.1.11.37 (chunk loader audit D1)
    public static final ModConfigSpec.IntValue CHUNK_LOADERS_GRACE_MINUTES = CHUNK_LOADER_BUILDER
        .comment("Minutes a loader out of energy keeps its own chunk (free) and comes back with all its chunks when energy returns;",
                 "after that it stops and its chunk unloads. Also after a restart. 0 = stop at once (as before 0.1.11.37).",
                 "加载器没电时免费保持自身区块的分钟数，期间来电即恢复全部区块；超时才停下，其区块随之卸载。重启后同样适用。0 = 立即停下（0.1.11.37 之前的行为）。")
        .translation("siteration.configuration.chunk_loaders.noEnergyGraceMinutes").defineInRange("noEnergyGraceMinutes", 10, 0, 1440);
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder CHUNK_LOADER_POP = BUILDER.pop();

    // ==================== 0.1.11.39: Wingmen (Wingman audit W0) ====================
    private static final ModConfigSpec.Builder WINGMEN_BUILDER = BUILDER
        .comment("Wingmen (0.1.11.39): the limit, the upkeep and the target ranges. 僚机（0.1.11.39）：数量上限、维持费与目标范围。")
        .translation("siteration.configuration.wingmen").push("Wingmen");
    static {
        com.miophas.singularity_iteration.common.armory.WingmanConfig.define(WINGMEN_BUILDER);
    }
    @SuppressWarnings("unused")
    private static final ModConfigSpec.Builder WINGMEN_POP = BUILDER.pop();

    static final ModConfigSpec SPEC = BUILDER.build();

    static {
        com.miophas.singularity_iteration.common.energy.GeneratorOutput.bind(SPEC);
        com.miophas.singularity_iteration.common.suit.nano.NanoConfig.bind(SPEC);
        com.miophas.singularity_iteration.common.suit.core.CoreConfig.bind(SPEC);
        com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig.bind(SPEC);
        com.miophas.singularity_iteration.common.armory.WingmanConfig.bind(SPEC);
        com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity.OUTPUT_SCALE =
            com.miophas.singularity_iteration.common.energy.GeneratorOutput::multiplier;
        com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity.DISPATCH =
            com.miophas.singularity_iteration.common.energy.GeneratorOutput::dispatchClass;   // 0.1.11.13
    }

    /**
     * Validates the format of a commodity type entry.
     * Format: itemID,base price,volatility,category
     */


    /**
     * Validates one custom cost entry.
     * Format: itemID = (UU cost, EU cost)
     */
    private static boolean validateCustomCostConfig(final Object obj) {
        if (!(obj instanceof String config)) {
            return false;
        }

        // Format: minecraft:item = (1000, 500000)
        String[] parts = config.split("=");
        if (parts.length != 2) {
            return false;
        }

        // Validate the item ID.
        String itemId = parts[0].trim();
        Identifier resourceId=Identifier.tryParse(itemId);
        if (resourceId==null||!BuiltInRegistries.ITEM.containsKey(resourceId)) {
            return false;
        }

        // Validate the cost format (UU, EU).
        String costPart = parts[1].trim();
        if (!costPart.startsWith("(") || !costPart.endsWith(")")) {
            return false;
        }

        String costContent = costPart.substring(1, costPart.length() - 1);
        String[] costs = costContent.split(",");
        if (costs.length != 2) {
            return false;
        }

        try {
            long uuCost = Long.parseLong(costs[0].trim());
            long euCost = Long.parseLong(costs[1].trim());
            if (uuCost < 0 || euCost < 0) return false;
        } catch (NumberFormatException e) {
            return false;
        }

        return true;
    }

    /**
     * Gets the custom cost entries as a map.
     */
    public static java.util.Map<String, CostConfig> getCustomCostConfigs() {
        java.util.Map<String, CostConfig> configs = new java.util.HashMap<>();
        List<? extends String> configStrings = SCANNER_CUSTOM_COSTS.get();

        for (String configStr : configStrings) {
            String[] parts = configStr.split("=");
            if (parts.length == 2) {
                String itemId = parts[0].trim();
                String costPart = parts[1].trim();
                if (costPart.startsWith("(") && costPart.endsWith(")")) {
                    String costContent = costPart.substring(1, costPart.length() - 1);
                    String[] costs = costContent.split(",");
                    if (costs.length == 2) {
                        try {
                            long uuCost = Long.parseLong(costs[0].trim());
                            long euCost = Long.parseLong(costs[1].trim());
                            configs.put(itemId, new CostConfig(uuCost, euCost));
                        } catch (NumberFormatException e) {
                            // Ignore an invalid entry.
                        }
                    }
                }
            }
        }

        return configs;
    }

    /**
     * Data class for one cost entry.
     */
    public static class CostConfig {
        private final long uuCost;
        private final long euCost;

        public CostConfig(long uuCost, long euCost) {
            this.uuCost = uuCost;
            this.euCost = euCost;
        }

        public long getUuCost() {
            return uuCost;
        }

        public long getEuCost() {
            return euCost;
        }
    }
}
