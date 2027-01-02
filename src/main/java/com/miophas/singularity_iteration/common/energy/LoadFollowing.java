package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.475: how the two kinds of reactor follow the load on a network in the smart order. A generator that burns coal stops by
 * itself when its store is full; a reactor burns its fuel whether somebody takes the energy or not. Where a player gave the
 * network to the smart order, they hold back instead of throwing energy away, each in its own way:
 * <ul>
 *   <li><b>Fission</b>: fewer feeds in a cycle, down to none: the control rods go in ({@link #feeds}). No fuel, no heat; the store
 *       carries the load meanwhile. It may stop and start freely. A reactor that is stable at its full feed is stable at a lower
 *       one: the heat grows faster than the feed.</li>
 *   <li><b>Fusion</b>: the feed goes down, and with it the density of the plasma ({@link #feed}). It never goes out: lighting it
 *       again costs 300,000,000 EU. {@link #FUSION_FLOOR} gives about 54 % of the full power. The plasma burns on by its own
 *       alpha heat down to 9 steps, but from there it needs half a minute to come back: a denser plasma is colder at first.</li>
 * </ul>
 * Under every other order they run as before. Redstone, the trip, the remote switch and the feed of the player are only ever
 * lowered by this, never raised.
 */
public final class LoadFollowing {
    private LoadFollowing() {}

    public static final int FUSION_FLOOR = 12;
    /** A pause of a fission reactor ends at this share of its store, or as soon as the store holds less than the next cycle needs. */
    static final double LOW = 0.5, NEXT_CYCLE = 1.5, EMPTY = 0.05;
    /** The fusion stores: above the first the feed goes down by a step a second, below the other up by one. */
    static final double HIGH_STORE = 0.98, LOW_STORE = 0.9;

    /**
     * How many feeds a fission reactor burns in its next cycle, 0 to {@code most}: as many as its store and the grid can take.
     *
     * @param last the feeds of the last cycle
     * @param most the feed that the player set
     * @param each what one feed gives (EU), 0 when it is not known yet
     * @param taken what the grid took in the last cycle (EU)
     */
    public static int feeds(int last, int most, double each, double stored, double capacity, double taken) {
        if (each <= 0) return most;
        if (last == 0 && stored >= Math.max(LOW * capacity, NEXT_CYCLE * taken)) return 0;
        // an empty store: the grid wanted more than it got, and nobody knows how much
        if (stored < EMPTY * capacity) return most;
        // what fits, but never less than the same load needs again: a feed can be more than the whole store
        double fit = Math.floor((capacity - stored + taken) / each), need = Math.ceil((taken - stored) / each);
        return (int) Math.min(most, Math.max(stored < NEXT_CYCLE * taken ? 1 : 0, Math.max(fit, need)));
    }

    /** The feed step of a burning fusion plasma for the next second; {@code wanted} is the step that the player set. */
    public static int feed(int now, int wanted, double fill) {
        int floor = Math.min(wanted, FUSION_FLOOR);
        int next = fill > HIGH_STORE ? now - 1 : fill < LOW_STORE ? now + 1 : now;
        return Math.max(floor, Math.min(wanted, next));
    }

    /** Whether all networks that the blocks at {@code outlets} feed are in the smart order. */
    public static boolean asked(Level level, Iterable<BlockPos> outlets) {
        if (!(level instanceof ServerLevel server)) return false;
        var engine = IndependentSiEnergy.current(server.getServer());
        return engine != null && engine.followsLoad(server, outlets);
    }
}
