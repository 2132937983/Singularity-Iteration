// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.uu;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/**
 * The prices that count now, for each server. A new set replaces all of the old one (start, /reload); its number tells the
 * machines to look again. Prices saved in crystals and patterns are never used instead.
 */
public final class UuQuoteBook {
    // read by machines each tick: no lock; the server is let go when it stops
    private static final Map<MinecraftServer, Snapshot> SERVERS = new ConcurrentHashMap<>();
    private static long nextGeneration;

    public record Quote(double buckets, long generation) { }

    private record Snapshot(long generation, Map<UuKey, Quote> prices, Set<UuKey> estimated, Map<UuKey, Long> energy) { }

    private UuQuoteBook() { }

    /**
     * Replaces all prices. Server thread only.
     *
     * @param prices    buckets of UU-matter for one copy, of all that can be copied
     * @param estimated which of them are not known from a price list or a recipe (the market does not use them)
     * @param energy    EU for one copy, where a price list gives it (0.1.10.5); the others take the rate of the replicator
     * @return the number of the new set
     */
    public static synchronized long install(MinecraftServer server, Map<UuKey, Double> prices, Set<UuKey> estimated, Map<UuKey, Long> energy) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Prices are set on the server thread");
        long generation = nextGeneration + 1;
        Map<UuKey, Quote> quotes = new HashMap<>(prices.size() * 2);
        prices.forEach((key, buckets) -> {
            if (!UuScanResult.validCosts(buckets, 0)) throw new IllegalArgumentException("Price of " + key + ": " + buckets);
            quotes.put(key, new Quote(buckets, generation));
        });
        energy.forEach((key, eu) -> {
            if (!quotes.containsKey(key) || eu == null || eu <= 0) throw new IllegalArgumentException("Energy of " + key + ": " + eu);
        });
        SERVERS.put(server, new Snapshot(generation, quotes, Set.copyOf(estimated), Map.copyOf(energy)));
        return nextGeneration = generation;
    }

    private static Snapshot of(MinecraftServer server) { return server == null || !server.isSameThread() ? null : SERVERS.get(server); }

    /** The number of the prices that count now, or -1 without any. */
    public static long generation(MinecraftServer server) {
        var now = of(server);
        return now == null ? -1 : now.generation();
    }

    /** What one copy of this form of an item costs, or null when it cannot be copied. */
    public static Quote quote(MinecraftServer server, ItemStack item) {
        var now = of(server);
        return now == null || item == null || item.isEmpty() ? null : now.prices().get(UuKey.of(item));
    }

    /** 0.1.10.36: the same without estimates: the value the market goes by. */
    public static Quote publishedQuote(MinecraftServer server, ItemStack item) {
        var now = of(server);
        if (now == null || item == null || item.isEmpty()) return null;
        var key = UuKey.of(item);
        return now.estimated().contains(key) ? null : now.prices().get(key);
    }

    /** 0.1.10.5: EU for one copy where a price list gives it, else -1 for the standard rate. */
    public static long energy(MinecraftServer server, ItemStack item) {
        var now = of(server);
        return now == null || item == null || item.isEmpty() ? -1 : now.energy().getOrDefault(UuKey.of(item), -1L);
    }

    public static void remove(MinecraftServer server) {
        if (server != null && server.isSameThread()) SERVERS.remove(server);
    }
}
