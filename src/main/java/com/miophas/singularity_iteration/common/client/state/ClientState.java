// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.state;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 0.1.11.419: how long the static state of the client lives. A class that keeps a static table, list or value names its life
 * where it declares it, and has no clean-up of its own:
 * <ul>
 *   <li>{@link #perLevel}: ends with the world on the screen (another dimension, logout). Positions, effects under way,
 *       tables by block position or by entity id.</li>
 *   <li>{@link #perSession}: ends at logout. What the server sent once and what stays true through a portal.</li>
 *   <li>{@link #perReload}: ends when the resource packs load again. Models, meshes and colours made from them.</li>
 * </ul>
 * What belongs to one entity at hand goes into {@code EntityState}. Before, about 40 classes compared the level themselves or
 * cleared at logout, and the ones that forgot drew the old effects in the next world.
 *
 * <p>For static state only: a registration is never taken back. Client thread. {@link ClientStateEvents} says when each life ends;
 * this class knows nothing of Minecraft, so that a plain unit test can run it.
 */
public final class ClientState {
    private ClientState() {}

    private static final List<Runnable> LEVEL = new CopyOnWriteArrayList<>();
    private static final List<Runnable> SESSION = new CopyOnWriteArrayList<>();
    private static final List<Runnable> RELOAD = new CopyOnWriteArrayList<>();

    public static <T extends Map<?, ?>> T perLevel(T table) { onLevelEnd(table::clear); return table; }
    public static <T extends Collection<?>> T perLevel(T list) { onLevelEnd(list::clear); return list; }
    public static <T extends Map<?, ?>> T perSession(T table) { onSessionEnd(table::clear); return table; }
    public static <T extends Collection<?>> T perSession(T list) { onSessionEnd(list::clear); return list; }
    public static <T extends Map<?, ?>> T perReload(T table) { onReload(table::clear); return table; }
    public static <T extends Collection<?>> T perReload(T list) { onReload(list::clear); return list; }

    /** A table whose values need an end of their own first (a sound to fade out, a buffer to free). */
    public static <V, T extends Map<?, V>> T perLevel(T table, Consumer<? super V> end) {
        onLevelEnd(() -> { table.values().forEach(end); table.clear(); });
        return table;
    }

    /** The same for what is made from the resource packs (a program, a texture). */
    public static <V, T extends Map<?, V>> T perReload(T table, Consumer<? super V> end) {
        onReload(() -> { table.values().forEach(end); table.clear(); });
        return table;
    }

    /** Runs {@code end} each time the world on the screen goes: single values, sounds, buffers to free. */
    public static void onLevelEnd(Runnable end) { LEVEL.add(end); }
    /** Runs {@code end} at each logout, before the level goes. */
    public static void onSessionEnd(Runnable end) { SESSION.add(end); }
    /** Runs {@code end} each time the resource packs loaded. */
    public static void onReload(Runnable end) { RELOAD.add(end); }

    public static void endLevel() { LEVEL.forEach(Runnable::run); }

    public static void endSession() { SESSION.forEach(Runnable::run); }

    public static void reloaded() { RELOAD.forEach(Runnable::run); }
}
