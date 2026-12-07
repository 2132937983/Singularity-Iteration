// SCEX 2026-09-12: repaired malformed UTF-8 bytes in comments only.
package com.miophas.singularity_iteration.common.future;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Futures commodity.
 * A commodity type that the mod loads from the configuration file.
 */
@SuppressWarnings("null")
public class FutureCommodity {
    private final Item item;
    private final String name;
    private final String itemId;
    private final int basePrice;
    private final float volatility;
    private final CommodityCategory category;

    /** Days between price changes (datapack {@code period_days}, at least 1). */
    private final int periodDays;
    /** Advancement a player needs before trading this commodity (datapack {@code unlock.advancement}), or null. */
    @org.jetbrains.annotations.Nullable private final Identifier unlockAdvancement;

    public FutureCommodity(String itemId, int basePrice, float volatility, CommodityCategory category) {
        this(itemId, basePrice, volatility, category, 1, null);
    }

    /**
     * 0.1.10.25 (X1): the market of this commodity from the datapack ({@code depth.player}, {@code depth.server},
     * {@code export_per_day}, {@code import_per_day}, {@code import_premium}); -1 = the config value. Server side only (not
     * synced: the client gets quotes in the exchange view).
     */
    public record Market(int depthPlayer, int depthServer, double exportPerDay, int importPerDay, double importPremium) {
        public static final Market DEFAULT = new Market(-1, -1, -1, -1, -1);
    }

    private final Market market;

    /**
     * 0.1.10.26 (X3): how the sell box and the daily auction take this commodity (datapack {@code tag},
     * {@code accept_components}). {@code tag}: an item tag whose items are also bought as this commodity ("" = none);
     * {@code acceptComponents}: stacks with changed components (name, damage, enchantments) are bought too. Synced to clients.
     */
    public record Selling(String tag, boolean acceptComponents) {
        public static final Selling DEFAULT = new Selling("", false);
    }

    private Selling selling = Selling.DEFAULT;

    /**
     * 0.1.10.34: the market's bid at the base price (datapack {@code bid_price}, at most {@code base_price}; 0 = the base
     * price). The bid moves with the price: price x bid_price / base_price, less half the spread. Server side only.
     */
    private int bidPrice;

    /** 0.1.10.34: the datapack bid price (the base price when none is set). */
    public int getBidPrice() { return bidPrice > 0 ? bidPrice : basePrice; }

    /** 0.1.10.34: the bid as a share of the price ({@code bid_price / base_price}, 1 without a bid price). */
    public double bidRatio() { return bidPrice > 0 && basePrice > 0 ? Math.min(1.0, (double) bidPrice / basePrice) : 1.0; }

    /** 0.1.10.34: sets the bid price (loader only; 0 = the base price). */
    public FutureCommodity withBidPrice(int bidPrice) {
        this.bidPrice = bidPrice > 0 && bidPrice < basePrice ? bidPrice : 0;
        return this;
    }

    /**
     * 0.1.10.35: the market buys this commodity but never sells it (datapack {@code sell_only}): no treasury sales, no
     * imports. Raw ores: a macerator makes two ingots of one, so raw ore bought at the market's price paid twice. Server side.
     */
    private boolean sellOnly;

    /**
     * 0.1.10.35: what one item is made from (datapack {@code made_from}: item id to count per item); the market's bid never
     * exceeds those inputs at the market's ask ({@code BidLinks}). Empty = no cap. Server side.
     */
    private java.util.Map<String, Double> madeFrom = java.util.Map.of();

    public boolean sellOnly() { return sellOnly; }

    public java.util.Map<String, Double> madeFrom() { return madeFrom; }

    /** 0.1.10.35: sets sell_only and made_from (loader only). */
    public FutureCommodity withLinks(boolean sellOnly, java.util.Map<String, Double> madeFrom) {
        this.sellOnly = sellOnly;
        this.madeFrom = madeFrom == null ? java.util.Map.of() : java.util.Map.copyOf(madeFrom);
        return this;
    }

    /** 0.1.10.26: the sell-box settings of this commodity. */
    public Selling getSelling() { return selling; }

    /** 0.1.10.26: sets the sell-box settings (loader and sync only). */
    public FutureCommodity withSelling(Selling selling) {
        this.selling = selling == null ? Selling.DEFAULT : selling;
        return this;
    }

    public FutureCommodity(String itemId, int basePrice, float volatility, CommodityCategory category,
                           int periodDays, @org.jetbrains.annotations.Nullable Identifier unlockAdvancement) {
        this(itemId, basePrice, volatility, category, periodDays, unlockAdvancement, Market.DEFAULT);
    }

    public FutureCommodity(String itemId, int basePrice, float volatility, CommodityCategory category,
                           int periodDays, @org.jetbrains.annotations.Nullable Identifier unlockAdvancement, Market market) {
        this.itemId = itemId;
        this.item = BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId));
        this.name = item.getDescriptionId();
        this.basePrice = basePrice;
        this.volatility = volatility;
        this.category = category;
        this.periodDays = Math.max(1, periodDays);
        this.unlockAdvancement = unlockAdvancement;
        this.market = market == null ? Market.DEFAULT : market;
    }

    /** 0.1.10.25: the datapack market settings (-1 = the config value). */
    public Market getMarket() { return market; }

    public int getPeriodDays() { return periodDays; }

    @org.jetbrains.annotations.Nullable
    public Identifier getUnlockAdvancement() { return unlockAdvancement; }

    /** True on the days this commodity's price moves (every {@link #getPeriodDays()} days). */
    public boolean repricesOn(long day) { return periodDays <= 1 || Math.floorMod(day, periodDays) == 0; }

    public Item getItem() {
        return item;
    }

    public String getName() {
        return name;
    }

    public String getItemId() {
        return itemId;
    }

    public int getBasePrice() {
        return basePrice;
    }

    public float getVolatility() {
        return volatility;
    }

    public CommodityCategory getCategory() {
        return category;
    }

    /**
     * 获取显示名称（用于GUI???     */
    public String getDisplayName() {
        return item.getName(new net.minecraft.world.item.ItemStack(item)).getString();
    }
}


