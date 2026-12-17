package com.miophas.singularity_iteration.common.future;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/**
 * Futures commodity manager.
 * It loads the commodity types from the configuration file and manages them.
 */
@SuppressWarnings("null")
public class FutureCommodityManager {
    /** Immutable snapshot; replaced as a whole so the render thread never sees a half-applied reload. */
    private record Snapshot(List<FutureCommodity> all, Map<CommodityCategory, List<FutureCommodity>> byCategory) { }
    private static volatile Snapshot snapshot = build(List.of());

    private static Snapshot build(List<FutureCommodity> commodities) {
        List<FutureCommodity> all = new ArrayList<>();
        Map<CommodityCategory, List<FutureCommodity>> map = new EnumMap<>(CommodityCategory.class);
        for (CommodityCategory category : CommodityCategory.values()) map.put(category, new ArrayList<>());
        for (FutureCommodity commodity : commodities) {
            if (commodity.getItem() == null || commodity.getItem() == Items.AIR) continue;
            all.add(commodity);
            map.get(commodity.getCategory()).add(commodity);
        }
        map.replaceAll((c, list) -> List.copyOf(list));
        return new Snapshot(List.copyOf(all), Map.copyOf(map));
    }

    /**
     * Commodities come from datapacks ({@code data/<namespace>/si_futures/*.json}, see
     * {@link FutureCommodityLoader}) and reach clients through {@link FutureCommoditySync}; the
     * old config list is gone. Until data arrives the list is empty.
     */
    public static void init() { }

    /** Replaces the commodity list (datapack reload on the server, sync packet on the client). */
    public static void apply(List<FutureCommodity> commodities) {
        snapshot = build(commodities);
    }

    /** Kept for callers of the old config reload: the list only changes with datapacks now. */
    public static void reload() { }

    // ------------------------------------------------------------------ unlocks
    /** Client: commodities the local player has not unlocked (sent with the sync packet). */
    private static final Set<String> CLIENT_LOCKED = ConcurrentHashMap.newKeySet();

    public static void setClientLocked(Collection<String> ids) {
        CLIENT_LOCKED.clear();
        CLIENT_LOCKED.addAll(ids);
    }

    /** Server: has {@code player} completed the commodity's unlock advancement (always true without one)? */
    public static boolean isUnlocked(ServerPlayer player, FutureCommodity commodity) {
        var id = commodity.getUnlockAdvancement();
        if (id == null) return true;
        var holder = player.server.getAdvancements().get(id);
        return holder == null || player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Either side: locked for this player (server checks advancements, client uses the synced set). */
    public static boolean isLocked(Player player, FutureCommodity commodity) {
        if (player instanceof ServerPlayer sp) return !isUnlocked(sp, commodity);
        return CLIENT_LOCKED.contains(commodity.getItemId());
    }

    public static List<FutureCommodity> getCommodities() {
        return snapshot.all();
    }

    /**
     * 根据物品ID获取货品
     */
    public static FutureCommodity getCommodityById(String itemId) {
        for (FutureCommodity commodity : getCommodities()) {
            if (commodity.getItemId().equals(itemId)) {
                return commodity;
            }
        }
        return null;
    }

    /**
     * Checks if the given commodity exists.
 */
    public static boolean hasCommodity(String itemId) {
        return getCommodityById(itemId) != null;
    }
}


