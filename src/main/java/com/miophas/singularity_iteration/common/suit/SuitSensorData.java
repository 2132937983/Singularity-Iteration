// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import java.util.ArrayList;
import java.util.List;

/**
 * Client-side store of the suit data that the server sends with {@link SuitPackets}: the threat
 * list, the deflector hits, the chunk grid summary and the maneuver states of other flyers.
 *
 * <p>This class uses no client-only classes. Thus the packet handlers in common code can
 * reference it, and a dedicated server can load it.
 *
 * <p>Threading: the payload handlers write on the client main thread. The HUD and the renderers
 * read on the client main thread. Most methods are {@code synchronized}, so a read from a
 * different thread also gets a consistent copy.
 *
 * <p>Expiry: all times are wall-clock milliseconds ({@link System#currentTimeMillis()}). Each
 * kind of data has a time limit. A read after the limit returns "no data". Thus the HUD stops
 * showing old data when the server stops sending.
 *
 * <p>Memory cleanup: {@code FcsClient} calls {@link #clear()} at client logout.
 */
public final class SuitSensorData {
    private SuitSensorData() {}

    /**
     * Time limit of the threat list, in ms. The server sends a new list every 5 ticks (250 ms).
     * After 1500 ms without a list, the client shows no threats.
     */
    public static final long THREAT_TTL_MS = 1500;
    /** Display time of one deflector hit, in ms. */
    public static final long SHIELD_HIT_MS = 700;

    /** Entity id to threat level (1 or 2) of the last received threat list. */
    private static final Int2ByteOpenHashMap threats = new Int2ByteOpenHashMap();
    /** Wall-clock time (ms) of the last received threat list. */
    private static long threatsAt;
    /** Active deflector hits, oldest first. At most 32 entries. */
    private static final List<Hit> hits = new ArrayList<>();
    /** Last received chunk grid summary, or null. */
    private static volatile SuitPackets.ChunkGrid chunkGrid;
    /** Wall-clock time (ms) of the last received chunk grid summary. */
    private static long chunkGridAt;

    /**
     * A deflector hit as the client stores it.
     *
     * @param entityId network entity id of the wearer
     * @param dx       x of the unit vector from the wearer's centre to the hit source
     * @param dy       y of the unit vector
     * @param dz       z of the unit vector
     * @param strength effect size, 0.25..1
     * @param startMs  wall-clock time (ms) at which the client received the hit
     * @param charge   0.1.10.1: stored share 0..1 of the wearer's suit at the hit
     */
    public record Hit(int entityId, float dx, float dy, float dz, float strength, long startMs, float charge) {
        /** Age as a fraction of {@link #SHIELD_HIT_MS}: 0 at the start, 1 or more when the hit expired. */
        public float age(long now) { return (now - startMs) / (float) SHIELD_HIT_MS; }
    }

    /**
     * Replaces the threat list with a new list from {@link SuitPackets.Threats}.
     * The arrays must have the same length.
     */
    public static synchronized void acceptThreats(int[] ids, byte[] levels) {
        threats.clear();
        for (int i = 0; i < ids.length; i++) threats.put(ids[i], levels[i]);
        threatsAt = System.currentTimeMillis();
    }

    /**
     * Threat level of one entity: 0 = no threat, 1 = watches the wearer (yellow),
     * 2 = targets the wearer (red). Returns 0 when the list is older than {@link #THREAT_TTL_MS}.
     */
    public static synchronized int threatLevel(int entityId) {
        if (System.currentTimeMillis() - threatsAt > THREAT_TTL_MS) return 0;
        return threats.getOrDefault(entityId, (byte) 0);
    }

    /** A copy of the threat list. Empty when the list is older than {@link #THREAT_TTL_MS}. */
    public static synchronized Int2ByteOpenHashMap threats() {
        if (System.currentTimeMillis() - threatsAt > THREAT_TTL_MS) return new Int2ByteOpenHashMap();
        return new Int2ByteOpenHashMap(threats);
    }

    /**
     * Adds one deflector hit from {@link SuitPackets.ShieldHit}.
     * Removes the expired hits first. When 32 hits are active, removes the oldest hit.
     * Thus the list never holds more than 32 entries, also when the server sends many hits.
     */
    public static synchronized void acceptShieldHit(SuitPackets.ShieldHit hit) {
        long now = System.currentTimeMillis();
        hits.removeIf(h -> h.age(now) >= 1);
        if (hits.size() >= 32) hits.remove(0);
        hits.add(new Hit(hit.entityId(), hit.dx(), hit.dy(), hit.dz(), hit.strength(), now, hit.charge()));
    }

    /**
     * 0.1.11.288: the own shield points from {@link SuitPackets.ShieldState}: points, max (0: no online deflector),
     * booting, and the wall time (ms) of the last state.
     */
    private static float shieldPoints, shieldPrevPoints;
    private static int shieldMax;
    private static boolean shieldBooting;

    /** Stores the own shield state; {@code ShieldHud} reads the change (break, refill start) from it. */
    public static synchronized void acceptShieldState(SuitPackets.ShieldState state) {
        shieldPrevPoints = shieldPoints;
        shieldPoints = Math.max(0F, state.points());
        shieldMax = Math.max(0, state.max());
        shieldBooting = state.booting();
        Runnable hook = SHIELD_HOOK;
        if (hook != null) hook.run();
    }

    /** 0.1.11.288: the client shield HUD listens here (common code cannot name client classes). */
    public static volatile Runnable SHIELD_HOOK;

    public static synchronized float shieldPoints() { return shieldPoints; }
    public static synchronized float shieldPrevPoints() { return shieldPrevPoints; }
    public static synchronized int shieldMax() { return shieldMax; }
    public static synchronized boolean shieldBooting() { return shieldBooting; }

    /** A copy of the hits that did not expire. Removes the expired hits. */
    public static synchronized List<Hit> shieldHits() {
        long now = System.currentTimeMillis();
        hits.removeIf(h -> h.age(now) >= 1);
        return List.copyOf(hits);
    }

    /** Stores the chunk grid summary from {@link SuitPackets.ChunkGrid}. */
    public static void acceptChunkGrid(SuitPackets.ChunkGrid grid) {
        chunkGrid = grid;
        chunkGridAt = System.currentTimeMillis();
    }

    /** Last chunk grid summary, or null when it is older than 3000 ms. */
    public static SuitPackets.ChunkGrid chunkGrid() {
        return System.currentTimeMillis() - chunkGridAt > 3000 ? null : chunkGrid;
    }

    /** Entity id of a different flyer to its last received maneuver state. */
    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<SuitPackets.ManeuverState> maneuver = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
    /**
     * Entity id to wall-clock time (ms) of the last received state. Entries stay until
     * {@link #clear()}. Reads ignore entries that are older than 3000 ms.
     */
    private static final it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap maneuverAt = new it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap();

    /** Stores the maneuver state of a different flyer from {@link SuitPackets.ManeuverState}. */
    public static synchronized void acceptManeuver(SuitPackets.ManeuverState state) {
        maneuver.put(state.entityId(), state);
        maneuverAt.put(state.entityId(), System.currentTimeMillis());
    }

    /** Last relayed maneuver state of a different player. Null when unknown or older than 3000 ms. */
    public static synchronized SuitPackets.ManeuverState maneuver(int entityId) {
        long at = maneuverAt.getOrDefault(entityId, 0L);
        return System.currentTimeMillis() - at > 3000 ? null : maneuver.get(entityId);
    }

    /** Special Maneuver V2 validated state per entity id. */
    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<SuitPackets.ManeuverV2State> maneuverV2 =
        new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
    private static final it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap maneuverV2At =
        new it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap();
    /** Client listener for 512-block {@link SuitPackets.PhaseTransitCue} broadcasts (kept free of client imports). */
    public static volatile java.util.function.Consumer<SuitPackets.PhaseTransitCue> TRANSIT_HOOK;
    /** Client listener for validated {@link SuitPackets.ManeuverV2State} updates (e.g. server slipstream collapse). */
    public static volatile java.util.function.Consumer<SuitPackets.ManeuverV2State> MANEUVER_V2_HOOK;

    public static synchronized void acceptManeuverV2(SuitPackets.ManeuverV2State state) {
        maneuverV2.put(state.entityId(), state);
        maneuverV2At.put(state.entityId(), System.currentTimeMillis());
        var hook = MANEUVER_V2_HOOK;
        if (hook != null) hook.accept(state);
    }

    public static synchronized SuitPackets.ManeuverV2State maneuverV2(int entityId) {
        long at = maneuverV2At.getOrDefault(entityId, 0L);
        return System.currentTimeMillis() - at > 3000 ? null : maneuverV2.get(entityId);
    }

    public static void acceptTransitCue(SuitPackets.PhaseTransitCue cue) {
        var hook = TRANSIT_HOOK;
        if (hook != null) hook.accept(cue);
    }

    /** 0.1.10.23 (P2): entity id to its next path nodes (x, y, z of the bottom centres), from {@link SuitPackets.PathNodes}. */
    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<double[]> pathNodes = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
    private static long pathNodesAt;

    /** 0.1.10.23: replaces the path node list with a new list from {@link SuitPackets.PathNodes}. */
    public static synchronized void acceptPathNodes(int[] ids, int[][] nodes) {
        pathNodes.clear();
        for (int i = 0; i < Math.min(ids.length, nodes.length); i++) {
            int[] n = nodes[i];
            if (n.length < 3) continue;
            double[] centres = new double[n.length];
            for (int k = 0; k + 2 < n.length; k += 3) { centres[k] = n[k] + 0.5; centres[k + 1] = n[k + 1]; centres[k + 2] = n[k + 2] + 0.5; }
            pathNodes.put(ids[i], centres);
        }
        pathNodesAt = System.currentTimeMillis();
    }

    /** 0.1.10.23: the next path nodes of an entity, or null (none, or the list is older than {@link #THREAT_TTL_MS}). */
    public static synchronized double[] pathNodes(int entityId) {
        if (System.currentTimeMillis() - pathNodesAt > THREAT_TTL_MS) return null;
        return pathNodes.get(entityId);
    }

    /**
     * Removes all stored data. {@code FcsClient} calls this method at client logout, so no data
     * of one server stays for the next server. Entity ids are not valid across connections.
     */
    public static synchronized void clear() {
        maneuver.clear();
        maneuverAt.clear();
        maneuverV2.clear();
        maneuverV2At.clear();
        threats.clear();
        hits.clear();
        shieldPoints = shieldPrevPoints = 0F;
        shieldMax = 0;
        shieldBooting = false;
        chunkGrid = null;
        pathNodes.clear();
    }
}
