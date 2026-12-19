// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.state;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * 0.1.11.417: tables that belong to the running server, for the server thread. They are emptied when it stopped, so nothing of
 * one world shows up in the next one of the same game. What belongs to one entity goes into {@link EntityState}.
 */
public final class ServerState {
    private ServerState() {}

    private static final List<Runnable> ON_STOP = new CopyOnWriteArrayList<>();
    private static final List<Map<UUID, ?>> BY_PLAYER = new CopyOnWriteArrayList<>();

    /** A table emptied when the server stopped. */
    public static <K, V> Map<K, V> map() {
        Map<K, V> map = new HashMap<>();
        onStop(map::clear);
        return map;
    }

    /** A table by player: the entry of a player goes at logout, after the handlers of that event. */
    public static <V> Map<UUID, V> byPlayer() {
        Map<UUID, V> map = map();
        BY_PLAYER.add(map);
        return map;
    }

    /** A list emptied when the server stopped. */
    public static <E> List<E> list() {
        List<E> list = new ArrayList<>();
        onStop(list::clear);
        return list;
    }

    /** Runs {@code clear} each time a server stopped. */
    public static void onStop(Runnable clear) { ON_STOP.add(clear); }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (PlayerEvent.PlayerLoggedOutEvent event) -> forget(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerStoppedEvent event) -> ON_STOP.forEach(Runnable::run));
    }

    static void forget(UUID player) { BY_PLAYER.forEach(map -> map.remove(player)); }
}
