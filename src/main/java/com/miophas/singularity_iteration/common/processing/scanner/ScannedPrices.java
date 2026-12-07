// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import com.miophas.singularity_iteration.common.util.SavedDataTypes;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.10.36: the prices the Scanner worked out, saved with the world (item id, buckets, recipe or estimate). A scanned price
 * stays fixed, so crystals and patterns keep their price; a datapack price added later wins (the quote book only answers a
 * Scanner price for an item the published generation neither prices nor denies). Loaded into {@link UuQuoteBook} at start.
 * <p>0.1.11.218: the saved prices carry a pricing version. Saves from before the 0.1.11.218 pricing fix (EESU and TESU
 * Energy Cell at 0.33 mB, priced as natural blocks) are priced again once, at the first start with published prices.
 * <p>0.1.11.258: version 3 drops what has no price any more (it kept its old one: a UU-matter cell for 100 mB). A saved
 * price counts only while the item still has one: checked at each start and data pack reload.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class ScannedPrices extends SavedData {
    private static final SavedDataType<ScannedPrices> TYPE = SavedDataTypes.type("si_scanned_uu_prices", ScannedPrices::new, ScannedPrices::load, ScannedPrices::save);
    public record Entry(double buckets, ScannerPricing.Source source) { }

    /** The pricing the saved entries were made with (2: 0.1.11.218, 3: 0.1.11.258, 4: 0.1.11.259 with the
     * machine recipes, 5: 0.1.11.260, where a minimum does not raise itself); a save without one is version 1.
     */
    public static final int VERSION = 5;

    private final Map<Identifier, Entry> entries = new LinkedHashMap<>();
    private int version = VERSION;

    public static ScannedPrices get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void put(ItemStack item, ScannerPricing.Price price) {
        entries.put(BuiltInRegistries.ITEM.getKey(item.getItem()), new Entry(price.buckets(), price.source()));
        setDirty();
    }

    public @Nullable Entry get(ItemStack item) {
        return entries.get(BuiltInRegistries.ITEM.getKey(item.getItem()));
    }

    public boolean remove(ItemStack item) {
        boolean removed = entries.remove(BuiltInRegistries.ITEM.getKey(item.getItem())) != null;
        if (removed) setDirty();
        return removed;
    }

    public int size() { return entries.size(); }

    public int version() { return version; }

    /**
     * 0.1.11.218: prices every saved entry again with the current Scanner pricing and marks the data current. 0.1.11.258:
     * an entry the Scanner does not price any more is dropped (that of an absent mod stays, it may come back; without
     * one it has no price either). Returns how many entries changed. Server thread only.
     */
    public int reprice(MinecraftServer server) {
        int changed = 0;
        for (var rows = entries.entrySet().iterator(); rows.hasNext(); ) {
            var row = rows.next();
            var item = BuiltInRegistries.ITEM.getOptional(row.getKey());
            if (item.isEmpty()) continue;
            var price = ScannerPricing.price(server, item.get().getDefaultInstance());
            if (price == null) {
                rows.remove();
                changed++;
                continue;
            }
            Entry old = row.getValue();
            if (Math.abs(price.buckets() - old.buckets()) > old.buckets() * 1e-9 || price.source() != old.source()) {
                row.setValue(new Entry(price.buckets(), price.source()));
                changed++;
            }
        }
        version = VERSION;
        setDirty();
        return changed;
    }

    private static ScannedPrices load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new ScannedPrices();
        data.version = com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "version", Tag.TAG_INT) ? tag.getIntOr("version", 0) : 1;
        for (Tag value : tag.getListOrEmpty("prices")) {
            var row = (CompoundTag) value;
            var id = Identifier.tryParse(row.getStringOr("item", ""));
            double buckets = row.getDoubleOr("buckets", 0.0D);
            if (id == null || !(buckets > 0) || !Double.isFinite(buckets)) continue;
            var source = "recipe".equals(row.getStringOr("source", "")) ? ScannerPricing.Source.RECIPE : ScannerPricing.Source.ESTIMATE;
            data.entries.put(id, new Entry(buckets, source));
        }
        return data;
    }

        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        entries.forEach((id, entry) -> {
            var row = new CompoundTag();
            row.putString("item", id.toString());
            row.putDouble("buckets", entry.buckets());
            row.putString("source", entry.source() == ScannerPricing.Source.RECIPE ? "recipe" : "estimate");
            list.add(row);
        });
        tag.put("prices", list);
        tag.putInt("version", version);
        return tag;
    }

    /** After the published prices (UuPricingLifecycle, normal priority): the saved Scanner prices join the quote book. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void started(ServerStartedEvent event) {
        get(event.getServer()).publish(event.getServer());
    }

    /** 0.1.11.258: after the new published prices of a data pack reload. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void reloaded(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) get(event.getPlayerList().getServer()).publish(event.getPlayerList().getServer());
    }

    /**
     * 0.1.11.258: puts the saved prices of the items that still have one into the quote book, and only those. Without
     * published prices there are none to check against (and nothing is copied): the quote book gets none. Server thread only.
     * Returns how many there are.
     */
    public int publish(MinecraftServer server) {
        UuQuoteBook.removeScanned(server);
        if (entries.isEmpty() && version >= VERSION || UuQuoteBook.generation(server) <= 0) return 0;
        if (version < VERSION) {
            int before = entries.size(), changed = reprice(server);
            Singularity_Iteration.LOGGER.info("[UU Scanner] {} of {} saved prices changed, {} of them dropped (pricing version {})",
                changed, before, before - entries.size(), VERSION);
        }
        int loaded = 0;
        for (var row : entries.entrySet()) {
            var item = BuiltInRegistries.ITEM.getOptional(row.getKey());
            if (item.isEmpty()) continue;
            ItemStack stack = item.get().getDefaultInstance();
            if (ScannerPricing.price(server, stack) != null && UuQuoteBook.registerScanned(server, stack, row.getValue().buckets())) loaded++;
        }
        if (!entries.isEmpty()) Singularity_Iteration.LOGGER.info("[UU Scanner] {} of {} scanned prices loaded", loaded, entries.size());
        return loaded;
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        UuQuoteBook.removeScanned(event.getServer());
        ScannerPricing.forget(event.getServer());
    }
}
