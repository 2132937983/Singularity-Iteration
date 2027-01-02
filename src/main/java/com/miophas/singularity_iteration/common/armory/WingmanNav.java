// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.222 (cave overhaul G2): the navigator of one Wingman. Every steer asks it where to fly this tick ({@link #aim}).
 *
 * <ul>
 *   <li>When the body fits all along the straight line to the goal (a body sweep, kept {@link #DIRECT_TICKS} ticks), the
 *       answer is the goal: in the open nothing changes.</li>
 *   <li>0.1.11.228: the budgets come from the config ({@code Wingmen.pathNodesPerTick}, 256 by default; the server's is 8
 *       times that).</li>
 *   <li>Otherwise it searches a path ({@link WingmanPathing}) to the goal's cell, a slice of at most {@link #TICK_BUDGET}
 *       nodes per tick and {@link #SERVER_BUDGET} for all Wingmen of a server tick, and follows it: the answer is the
 *       farthest of the next {@link #LOOK_AHEAD} waypoints that the body reaches in a straight line (the path pulled tight).
 *       Under a ceiling the search makes every block of air under the feet cost {@link #HEIGHT_COST}, so the path keeps to
 *       the floor.</li>
 *   <li>A path is kept while the goal stays within {@link #GOAL_SLACK} cells of its end and for at most {@link #PATH_TICKS}
 *       ticks (a moving goal, such as the approach point of a melee pass, shifts by a block or two all the time). When it is
 *       stale a new search starts and the old path is flown on until the new one is found; a Wingman that cannot reach any
 *       of its next waypoints drops its path and searches again.</li>
 *   <li>A goal without a path (the search failed) is remembered as unreachable for {@link #UNREACHABLE_TICKS} ticks, so it
 *       is not searched again every tick; meanwhile the answer is the goal itself (the avoidance takes over), and
 *       {@link #unreachable} tells the target choice (G4).</li>
 * </ul>
 */
public final class WingmanNav {
    public static final int TICK_BUDGET = 256, SERVER_BUDGET = 2048;
    public static final int DIRECT_TICKS = 3, PATH_TICKS = 100, UNREACHABLE_TICKS = 40, LOOK_AHEAD = 8;
    /** Cosine of the turn at a waypoint beyond which the Wingman brakes for it (about 45 degrees). */
    public static final double CORNER = 0.7;
    /** Near enough to a goal at the end of its path not to search again (blocks). */
    public static final double ARRIVED = 2.0;
    public static final double GOAL_SLACK = 3.0, HEIGHT_COST = 0.6, REACHED = 0.8, DIRECT_MAX = 32;

    private static long budgetTick = Long.MIN_VALUE;
    private static int budgetLeft;

    private final WingmanEntity w;
    @Nullable private Vec3 directGoal;
    private boolean direct;
    private int directAt = Integer.MIN_VALUE;
    @Nullable private WingmanPathing.Search search;
    @Nullable private List<Vec3> path;
    @Nullable private BlockPos pathGoal;
    private int index, pathAt, aimed = -1;
    private double pathCost;
    @Nullable private BlockPos lostGoal;
    private int lostAt;
    /** Searches started, found and failed (for tests and the debug view). */
    int searches, found, failed;

    WingmanNav(WingmanEntity w) { this.w = w; }

    /** The current path (feet places), or null when flying straight or without one. */
    @Nullable public List<Vec3> path() { return path; }

    /** The index of the next waypoint on {@link #path}. */
    public int index() { return index; }

    /**
     * Distance left to fly to {@code goal} along the current path from the waypoint the last {@link #aim} gave (the steer
     * brakes by it, not by the distance to that waypoint), or -1 when flying straight.
     */
    public double remaining(Vec3 goal) {
        if (path == null || aimed < 0) return -1;
        // a turn at the waypoint: brake for the corner
        if (aimed < path.size() - 1) {
            Vec3 in = path.get(aimed).subtract(w.position()), out = path.get(aimed + 1).subtract(path.get(aimed));
            if (in.lengthSqr() > 1.0E-4 && out.lengthSqr() > 1.0E-4 && in.normalize().dot(out.normalize()) < CORNER) return in.length();
        }
        return way(goal);
    }

    /** Blocks of way left to {@code goal} along the current path, round every corner (no brake for them as in {@link #remaining}), or -1 when flying straight. */
    double way(Vec3 goal) {
        if (path == null || aimed < 0) return -1;
        double d = w.position().distanceTo(path.get(aimed));
        for (int i = aimed; i < path.size() - 1; i++) d += path.get(i).distanceTo(path.get(i + 1));
        return d + path.get(path.size() - 1).distanceTo(goal);
    }

    /** 0.1.11.484: the corners that are still before it on the way it goes now; empty: it flies straight. */
    List<Vec3> ahead() { return path == null || aimed < 0 ? List.of() : List.copyOf(path.subList(aimed, path.size())); }

    /** The cost of the current path (length plus height cost), or -1. */
    public double pathCost() { return path == null ? -1 : pathCost; }

    /** True when the last search for a goal near {@code goal} failed within the last {@link #UNREACHABLE_TICKS} ticks. */
    public boolean unreachable(Vec3 goal) {
        return lostGoal != null && w.tickCount - lostAt < UNREACHABLE_TICKS && lostGoal.distToCenterSqr(goal) < 2.5 * 2.5;
    }

    /** 0.1.11.224 (G5): extra path cost of the cells round a stall, and for how many ticks. */
    public static final double STALL_COST = 6;
    public static final int STALL_COST_TICKS = 200;
    private final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap penalties = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();

    /** 0.1.11.224 (G5): the cells round {@code at} cost {@link #STALL_COST} more for {@link #STALL_COST_TICKS} ticks; the path is searched again. */
    void penalize(BlockPos at) {
        long until = w.level().getGameTime() + STALL_COST_TICKS;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
            penalties.put(BlockPos.asLong(at.getX() + dx, at.getY() + dy, at.getZ() + dz), until);
        reset();
        lostGoal = null;
    }

    private double penalty(long cell) {
        if (penalties.isEmpty()) return 0;
        long until = penalties.get(cell);
        return until > w.level().getGameTime() ? STALL_COST : 0;
    }

    /** Drops the path and the search (a new order, a teleport). */
    void reset() {
        path = null;
        search = null;
        pathGoal = null;
        directGoal = null;
    }

    private static int take(Level level, int want) {
        long now = level.getGameTime();
        if (now != budgetTick) { budgetTick = now; budgetLeft = WingmanConfig.pathNodesPerTick() * 8; }   // 0.1.11.228: from the config
        int n = Math.min(want, budgetLeft);
        budgetLeft -= n;
        return n;
    }

    /** Where to fly this tick on the way to {@code goal}. */
    Vec3 aim(Vec3 goal) {
        Level level = w.level();
        int now = w.tickCount;
        // 0.1.11.316 (N9): kept while the goal stays in its cell (a melee goal moves a little every tick); (N1) a line over lava
        // or fire is no straight way
        if (directGoal == null || now - directAt >= DIRECT_TICKS || now < directAt || !sameCell(directGoal, goal)) {
            direct = goal.distanceToSqr(w.position()) <= DIRECT_MAX * DIRECT_MAX && WingmanSpace.safeLine(level, w, goal);
            directGoal = goal;
            directAt = now;
        }
        if (direct) {
            path = null;
            search = null;
            aimed = -1;
            return goal;
        }
        BlockPos goalCell = BlockPos.containing(goal.x, goal.y + 1.0E-3, goal.z);
        boolean stale = path == null || pathGoal == null || pathGoal.distSqr(goalCell) > GOAL_SLACK * GOAL_SLACK
            || now - pathAt > PATH_TICKS || now < pathAt
            || index >= path.size() - 1 && goal.distanceToSqr(w.position()) > ARRIVED * ARRIVED;   // at the end, near the goal: done
        if (stale && !unreachable(goal)) {
            if (search == null || search.goal.distSqr(goalCell) > GOAL_SLACK * GOAL_SLACK) {
                double heightCost = WingmanSpace.of(w).kind().confined() ? HEIGHT_COST : 0;
                long now0 = level.getGameTime();
                penalties.long2LongEntrySet().removeIf(en -> en.getLongValue() <= now0);
                search = WingmanPathing.search(level, w, goal, heightCost, this::penalty, WingmanPathing.FLIGHT_WEIGHT);
                searches++;
                if (search == null) { lose(goalCell); return goal; }
            }
            int budget = take(level, WingmanConfig.pathNodesPerTick());
            if (budget > 0) {
                WingmanPathing.Status s = search.step(budget);
                if (s == WingmanPathing.Status.FOUND || s == WingmanPathing.Status.PARTIAL) {
                    path = WingmanPathing.waypoints(search);
                    lastAim = -1;
                    pathCost = search.cost();
                    pathGoal = goalCell;
                    pathAt = now;
                    index = 0;
                    search = null;
                    found++;
                    // 0.1.11.316 (N6): only part of the way: it flies there, and the goal counts as unreachable meanwhile
                    if (s == WingmanPathing.Status.PARTIAL) lose(goalCell);
                } else if (s == WingmanPathing.Status.FAILED) {
                    lose(goalCell);
                    search = null;
                }
            }
        }
        aimed = -1;
        if (path == null) return goal;
        return follow(level);
    }

    private static boolean sameCell(Vec3 a, Vec3 b) {
        return Math.floor(a.x) == Math.floor(b.x) && Math.floor(a.y) == Math.floor(b.y) && Math.floor(a.z) == Math.floor(b.z);
    }

    /** 0.1.11.316 (N9): nodes another search spent (the reach checks of the target choice) come off this tick's server budget. */
    static void charge(Level level, int nodes) { take(level, nodes); }

    private void lose(BlockPos goalCell) {
        lostGoal = goalCell;
        lostAt = w.tickCount;
        failed++;
    }

    /** 0.1.11.297: ticks a full look at the path ahead is kept; the waypoint it chose and when. */
    static final int AIM_KEEP = 3;
    private int lastAim = -1, lastAimAt;

    private Vec3 follow(Level level) {
        List<Vec3> p = path;
        // progress: the nearest waypoint ahead (a fast Wingman passes the early ones without touching them)
        int near = index;
        double nearD = Double.MAX_VALUE;
        for (int i = index; i < Math.min(p.size(), index + 2 * LOOK_AHEAD); i++) {
            double d = p.get(i).distanceToSqr(w.position());
            if (d < nearD) { nearD = d; near = i; }
        }
        index = near;
        if (index < p.size() - 1 && nearD < REACHED * REACHED) index++;
        int last = Math.min(p.size() - 1, index + LOOK_AHEAD);
        // 0.1.11.297: for AIM_KEEP ticks after a full look the waypoint aimed at and the two after it are tried first (the
        // full look sweeps the body to up to nine waypoints, about 180 collision checks, every tick)
        int now = w.tickCount;
        if (lastAim >= index && lastAim <= last && now >= lastAimAt && now - lastAimAt <= AIM_KEEP) {
            for (int i = Math.min(last, lastAim + 2); i >= lastAim; i--) {
                if (WingmanSpace.safeLine(level, w, p.get(i))) { aimed = i; return p.get(i); }
            }
        }
        for (int i = last; i >= index; i--) {
            if (WingmanSpace.safeLine(level, w, p.get(i))) { aimed = i; lastAim = i; lastAimAt = now; return p.get(i); }
        }
        lastAim = -1;
        // off the path (pushed, knocked back): search again next tick
        path = null;
        return p.get(index);
    }
}
