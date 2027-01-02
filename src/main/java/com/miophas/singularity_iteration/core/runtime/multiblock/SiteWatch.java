// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.multiblock;

import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaSite;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * 0.1.11.473: tells the large buildings of a dimension about changed blocks and about chunks that come and go. A chunk without a
 * building costs one map lookup.
 */
public final class SiteWatch {
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<List<MegaSite>>> SITES = ServerState.map();
    private static boolean installed;
    private SiteWatch() { }

    /** Call once, during mod setup. */
    public static synchronized void install() {
        if (installed) return;
        installed = true;
        NeoForge.EVENT_BUS.addListener((BlockEvent.NeighborNotifyEvent event) -> {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            var at = event.getPos();
            var sites = at(level, ChunkPos.asLong(at));
            for (int i = 0; i < sites.size(); i++) sites.get(i).blockChanged(at);
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load event) -> chunk(event, true));
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload event) -> chunk(event, false));
    }

    private static void chunk(ChunkEvent event, boolean loaded) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var chunk = event.getChunk().getPos();
        for (var site : at(level, chunk.toLong())) site.chunk(chunk, loaded);
    }

    private static List<MegaSite> at(ServerLevel level, long chunk) {
        var chunks = SITES.get(level);
        var sites = chunks == null ? null : chunks.get(chunk);
        return sites == null ? List.of() : sites;
    }

    /** From now on {@code site} hears about its chunks; it is told at once which of them are loaded. */
    public static void add(ServerLevel level, MegaSite site) {
        var chunks = SITES.computeIfAbsent(level, ignored -> new Long2ObjectOpenHashMap<>());
        for (var chunk : site.chunks()) {
            // a new list each time: an event can come while the old one is walked through
            var sites = new ArrayList<>(chunks.getOrDefault(chunk.toLong(), List.of()));
            if (!sites.contains(site)) sites.add(site);
            chunks.put(chunk.toLong(), sites);
            site.chunk(chunk, level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null);
        }
    }

    public static void remove(ServerLevel level, MegaSite site) {
        var chunks = SITES.get(level);
        if (chunks == null) return;
        for (var chunk : site.chunks()) {
            var sites = new ArrayList<>(chunks.getOrDefault(chunk.toLong(), List.of()));
            sites.remove(site);
            if (sites.isEmpty()) chunks.remove(chunk.toLong()); else chunks.put(chunk.toLong(), sites);
        }
        if (chunks.isEmpty()) SITES.remove(level);
    }
}
