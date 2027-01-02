// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.LineLoss;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.Receiver;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.Source;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * 0.1.11.472: settles all sources and receivers of one cable island at once. {@link FairShareDistributor} settles a window of
 * at most 32 sources and 128 receivers and weighs every pair of them; an island with more needs many windows a tick, and the
 * receivers of the first ones are served first. This class gives the same answer for any number of them, in two steps:
 *
 * <ol>
 *   <li><b>Shares.</b> Who gets how much, by the rules of {@link FairShareDistributor}: the tiers, the four stages, max-min
 *       water filling, the charge limits, the leveling of storage on one bus. Sources with the same rights act as one pool
 *       with the sum of their budgets, and each gives the same part of what it has (not one after the other).</li>
 *   <li><b>Ways.</b> Which source sends to which receiver. From the leaves of the cable tree to its root, every node first
 *       sets the supply below it against the demand below it; only what is left goes on. So a cable carries energy in one
 *       direction only, no energy passes another on its way, and in an island without loops the loss is the smallest
 *       possible for those shares. It makes at most sources + receivers - 1 deliveries.</li>
 * </ol>
 *
 * <p>The loss is known only after the second step, and the first needs it: a plan keeps what each receiver lost last time, and
 * what an estimate leaves over is shared again ({@link #PASSES}). The sum of the debits is the sum of the credits plus the
 * losses, to the last grid step.
 */
public final class IslandClearing {
    private IslandClearing() { }

    /** How often what is left is shared again, as in the window ({@link FairShareDistributor}). */
    static final int PASSES = 3;
    /** Rounds of the quick water filling before it sorts. */
    private static final int FILL_ROUNDS = 24;
    private static final int[] STAGES = {0, 2, 1, 3};
    private static final int NONE = -1;

    /** What does not change from tick to tick while the cables and the endpoints stay. Not thread-safe. */
    public static final class Plan {
        final FlowTree tree;
        /** The node of each source and receiver, -1 for one that touches no cable of the island. */
        final int[] sourceNode, receiverNode;
        /** Per source: the receiver that is the same block, or -1. */
        final int[] own;
        /** Per receiver: the source that is the same block, or -1. */
        final int[] giver;
        /** Per source: the receivers that it touches without a cable, or null. Those without a node get energy only from them. */
        final int[][] touching;
        /** A source that reaches a receiver nobody else does: a pool of its own. */
        final boolean[] alone;
        /** Per receiver: what was lost on the way to it for each EU it got. */
        private final double[] lossShare;
        private boolean measured;
        // the lists of the second step, kept to save their allocation
        private final int[] supplyHead, supplyTail, demandHead, demandTail, nextSupply, nextDemand;

        public Plan(FlowTree tree, int[] sourceNode, int[] receiverNode, int[] own, int[][] touching) {
            this.tree = Objects.requireNonNull(tree, "tree");
            this.sourceNode = sourceNode; this.receiverNode = receiverNode; this.own = own; this.touching = touching;
            if (own.length != sourceNode.length || touching.length != sourceNode.length) throw new IllegalArgumentException("Source vector lengths");
            giver = new int[receiverNode.length];
            Arrays.fill(giver, NONE);
            for (int s = 0; s < own.length; s++) if (own[s] >= 0) giver[own[s]] = s;
            alone = new boolean[sourceNode.length];
            for (int s = 0; s < alone.length; s++) if (touching[s] != null) for (int r : touching[s]) alone[s] |= receiverNode[r] < 0;
            lossShare = new double[receiverNode.length];
            int nodes = tree.nodes();
            supplyHead = new int[nodes]; supplyTail = new int[nodes]; demandHead = new int[nodes]; demandTail = new int[nodes];
            nextSupply = new int[sourceNode.length]; nextDemand = new int[receiverNode.length];
        }

        public FlowTree tree() { return tree; }
        /** Per source: the receiver that is the same block, or -1. Not to be changed. */
        public int[] own() { return own; }
        /** Per receiver: the source that is the same block, or -1. Not to be changed. */
        public int[] giver() { return giver; }
    }

    /** The answer: indexes as in the lists of {@link #settle}. Amounts are in grid steps, see {@link #amount}. */
    public static final class Result {
        private final int bits;
        final long[] debit, credit, lost;
        /** The deliveries: source, receiver, the node where the way turns (-1 for two blocks that touch), what arrived and what was lost. */
        private int[] from = new int[64], to = new int[64], meeting = new int[64];
        private long[] arrived = new long[64], loss = new long[64];
        private int count;
        private final boolean[] lossCut;
        private long lossTotal;

        private Result(int bits, int sources, int receivers) {
            this.bits = bits; debit = new long[sources]; credit = new long[receivers]; lost = new long[receivers]; lossCut = new boolean[receivers];
        }
        private void add(int source, int receiver, int node, long credited, long lostHere) {
            if (count == from.length) {
                int n = count * 2;
                from = Arrays.copyOf(from, n); to = Arrays.copyOf(to, n); meeting = Arrays.copyOf(meeting, n);
                arrived = Arrays.copyOf(arrived, n); loss = Arrays.copyOf(loss, n);
            }
            from[count] = source; to[count] = receiver; meeting[count] = node; arrived[count] = credited; loss[count++] = lostHere;
            debit[source] += credited + lostHere; credit[receiver] += credited; lost[receiver] += lostHere; lossTotal += lostHere;
        }

        private EnergyAmount amount(long steps) { return steps == 0 ? EnergyAmount.ZERO : FairShareDistributor.fromGrid(steps, bits); }
        private double eu(long steps) { return Math.scalb((double) steps, -bits); }
        public EnergyAmount debit(int source) { return amount(debit[source]); }
        public EnergyAmount credit(int receiver) { return amount(credit[receiver]); }
        public EnergyAmount dissipated() { return amount(lossTotal); }
        public boolean isEmpty() { return count == 0; }
        /** A way to this receiver was given up because its loss takes the whole packet. */
        public boolean lossCut(int receiver) { return lossCut[receiver]; }
        public int deliveries() { return count; }
        public int source(int delivery) { return from[delivery]; }
        public int receiver(int delivery) { return to[delivery]; }
        public int meeting(int delivery) { return meeting[delivery]; }
        public double arrived(int delivery) { return eu(arrived[delivery]); }
        public double lostOn(int delivery) { return eu(loss[delivery]); }
    }

    /**
     * One settlement of the island.
     *
     * @param rotation changes every tick: who gets the steps that do not divide evenly
     */
    public static Result settle(Plan plan, List<Source> sources, List<Receiver> receivers, LineLoss loss, long rotation) {
        if (sources.size() != plan.sourceNode.length || receivers.size() != plan.receiverNode.length) throw new IllegalArgumentException("Endpoint vector lengths");
        if (loss == LineLoss.PROPORTIONAL && !plan.measured) {
            // the first time nothing is known about the losses: one round on paper
            new Round(plan, sources, receivers, loss, rotation).run();
            plan.measured = true;
        }
        return new Round(plan, sources, receivers, loss, rotation).run();
    }

    /** Sources with the same rights in a stage. */
    private record Pool(int lead, int rank, boolean charges, int[] members) { }

    private record Rights(int rank, int sourceClass, boolean charges, int chargeLimit, int lastTier, boolean hub, int bus, int fill, int group, int alone) { }

    /** The work of one settlement. */
    private static final class Round {
        private final Plan plan;
        private final List<Source> sources;
        private final List<Receiver> receivers;
        private final boolean lossy;
        private final long rotation;
        private final int count;
        private final long[] budget, room, rate, relay, offered;
        /** 0.1.11.477: what a substation does not give to storage. */
        private final long[] keep;
        private final double[] perMilli;
        private final Result result;
        /** What the first step wants: to each receiver, from each source (with the loss it expects). */
        private final long[] wanted, pledged;
        // receivers by tier and class
        private final int[][][] groups = new int[FairShareDistributor.TIERS][2][];
        private List<Pool> loadPools, relayPools, storagePools;
        // one water filling
        private final int[] cells;
        private final long[] want, share;
        private final double[] weight;

        Round(Plan plan, List<Source> sources, List<Receiver> receivers, LineLoss loss, long rotation) {
            this.plan = plan; this.sources = sources; this.receivers = receivers; this.rotation = rotation;
            lossy = loss == LineLoss.PROPORTIONAL;
            count = sources.size();
            int n = receivers.size();
            long offer = 0;
            for (var source : sources) offer = saturatingAdd(offer, source.budget().fraction() == 0 ? source.budget().whole() : saturatingAdd(source.budget().whole(), 1));
            int bits = FairShareDistributor.gridBits(offer);
            long all = 1L << FairShareDistributor.SUM_BITS - bits, most = offer <= all ? offer : all / Math.max(1, count), mostRoom = Math.min(offer, all);
            budget = new long[count]; offered = new long[count]; perMilli = new double[count]; keep = new long[count];
            for (int s = 0; s < count; s++) {
                var source = sources.get(s);
                offered[s] = budget[s] = FairShareDistributor.toGrid(source.budget(), bits, most);
                perMilli[s] = 1 / (1000.0 * source.packet());
                if (source.hub()) keep[s] = FairShareDistributor.toGrid(source.keep(), bits, most);
            }
            room = new long[n]; rate = new long[n]; relay = new long[n];
            int[][] sizes = new int[FairShareDistributor.TIERS][2];
            for (int r = 0; r < n; r++) {
                var receiver = receivers.get(r);
                room[r] = FairShareDistributor.toGrid(receiver.room(), bits, mostRoom);
                rate[r] = receiver.rated() == null ? NONE : FairShareDistributor.toGrid(receiver.rated(), bits, mostRoom);
                relay[r] = receiver.receiverClass() == 1 ? FairShareDistributor.toGrid(receiver.relay(), bits, mostRoom) : 0;
                sizes[receiver.tier()][receiver.receiverClass()]++;
            }
            for (int t = 0; t < groups.length; t++) for (int k = 0; k < 2; k++) { groups[t][k] = new int[sizes[t][k]]; sizes[t][k] = 0; }
            for (int r = 0; r < n; r++) { var x = receivers.get(r); groups[x.tier()][x.receiverClass()][sizes[x.tier()][x.receiverClass()]++] = r; }
            result = new Result(bits, count, n);
            wanted = new long[n]; pledged = new long[count];
            cells = new int[n]; want = new long[n]; share = new long[n]; weight = new double[n];
        }

        Result run() {
            for (int pass = 0; pass < PASSES; pass++) {
                if (!shares()) break;
                int before = result.count;
                ways();
                measure();
                if (result.count == before || !lossy) break;
            }
            for (int s = 0; s < count; s++) if (budget[s] < 0) throw new IllegalStateException("Island source overspent");
            return result;
        }

        // ---- the first step ----

        /** Plans {@link #wanted} and {@link #pledged} from what is left; false when nothing can move. */
        private boolean shares() {
            Arrays.fill(wanted, 0); Arrays.fill(pledged, 0);
            boolean any = false;
            for (int tier = 0; tier < groups.length; tier++) {
                int[] loads = groups[tier][0], stores = groups[tier][1];
                if (loads.length == 0 && stores.length == 0) continue;
                boolean relaying = false;
                for (int r : stores) relaying |= relay[r] - wanted[r] > 0 && room[r] - wanted[r] > 0;
                for (int stage : STAGES) {
                    boolean storage = stage >= 2, relays = stage == 0 && relaying;
                    if (storage ? stores.length == 0 : loads.length == 0 && !relays) continue;
                    for (var pool : storage ? storagePools() : relays ? relayPools() : loadPools()) {
                        if (storage && !pool.charges || tier > sources.get(pool.lead).lastTier()) continue;
                        any |= give(pool, stage, loads, stores, relays);
                    }
                }
            }
            return any;
        }

        private boolean give(Pool pool, int stage, int[] loads, int[] stores, boolean relays) {
            long left = 0;
            for (int s : pool.members) left = saturatingAdd(left, free(s, stage));
            if (left <= 0) return false;
            int n = 0;
            if (stage < 2) for (int r : loads) n = candidate(n, pool.lead, r, stage);
            if (stage >= 2 || relays) for (int r : stores) n = candidate(n, pool.lead, r, stage);
            if (n == 0) return false;
            double cost = lossy ? fillWeighted(n, left) : fillEvenly(n, left);
            long planned = 0;
            for (int i = 0; i < n; i++) { wanted[cells[i]] += share[i]; planned |= share[i]; }
            if (planned == 0) return false;
            pledge(pool, stage, left, Math.min(left, (long) Math.ceil(cost)));
            return true;
        }

        private long free(int s, int stage) { return stage < 2 ? budget[s] - pledged[s] : Math.max(0, budget[s] - pledged[s] - keep[s]); }

        /** Notes receiver {@code r} for a water filling when the sources of {@code lead} may serve it in this stage. */
        private int candidate(int n, int lead, int r, int stage) {
            long taken = wanted[r], space = room[r] - taken;
            if (space <= 0 || result.lossCut[r]) return n;
            var source = sources.get(lead);
            var receiver = receivers.get(r);
            long rated = rate[r] < 0 ? space : Math.min(space, Math.max(0, rate[r] - taken));
            long demand = switch (stage) {
                case 0 -> receiver.receiverClass() == 0 ? rated : Math.min(rated, Math.max(0, relay[r] - taken));
                case 2 -> rated;
                default -> space;
            };
            if (demand <= 0) return n;
            if (stage >= 2 && receiver.chargeFill() >= source.chargeLimit()) return n;
            if (source.sourceClass() == 1 && !receiver.fromStorage()) return n;
            if (source.group() >= 0 && source.group() == receiver.group()) return n;
            if (source.bus() >= 0 && source.bus() == receiver.bus() && source.fill() < receiver.fill() + FairShareDistributor.LEVEL_MARGIN) return n;
            if (plan.own[lead] == r) return n;
            if (plan.receiverNode[r] < 0 || plan.sourceNode[lead] < 0) {   // only for what touches it
                boolean touches = false;
                if (plan.touching[lead] != null) for (int t : plan.touching[lead]) touches |= t == r;
                if (!touches) return n;
            }
            cells[n] = r; want[n] = demand; weight[n] = 1 + plan.lossShare[r];
            return n + 1;
        }

        /** Every receiver gets the same, up to what it wants; exact. Returns what it costs. */
        private double fillEvenly(int n, long left) {
            long total = 0;
            for (int i = 0; i < n; i++) total = saturatingAdd(total, want[i]);
            if (total <= left) { System.arraycopy(want, 0, share, 0, n); return total; }
            long level = evenLevel(n, left), spent = 0;
            int above = 0;
            for (int i = 0; i < n; i++) { share[i] = Math.min(want[i], level); spent += share[i]; if (want[i] > level) above++; }
            // less than one step for each that wants more: to one after the other, from another one every tick
            long extra = Math.min(left - spent, above);
            for (int k = 0, i = above == 0 ? 0 : (int) Math.floorMod(rotation, (long) n); k < n && extra > 0; k++, i = i + 1 == n ? 0 : i + 1)
                if (want[i] > level) { share[i]++; extra--; spent++; }
            return spent;
        }

        private long evenLevel(int n, long left) {
            long rest = left, level = rest / n;
            int open = n;
            for (int round = 0; round < FILL_ROUNDS; round++) {
                long small = 0; int fits = 0;
                for (int i = 0; i < n; i++) if (want[i] <= level) { small += want[i]; fits++; }
                if (fits == n - open) return level;
                open = n - fits; rest = left - small;
                level = rest / open;
            }
            long[] sorted = Arrays.copyOf(want, n);
            Arrays.sort(sorted);
            rest = left; open = n;
            for (long w : sorted) { if (w > rest / open) break; rest -= w; open--; }
            return rest / open;
        }

        /** The same with the expected loss: a receiver costs {@code share * weight}. Returns what it costs. */
        private double fillWeighted(int n, long left) {
            double cost = 0, weights = 0;
            for (int i = 0; i < n; i++) { cost += want[i] * weight[i]; weights += weight[i]; }
            if (cost <= left) { System.arraycopy(want, 0, share, 0, n); return cost; }
            double level = left / weights;
            int fitted = 0;
            for (int round = 0; round < FILL_ROUNDS; round++) {
                double small = 0, open = 0; int fits = 0;
                for (int i = 0; i < n; i++) if (want[i] <= level) { small += want[i] * weight[i]; fits++; } else open += weight[i];
                if (fits == fitted || open <= 0) break;
                fitted = fits;
                level = Math.max(level, (left - small) / open);
            }
            // the level only rises and never passes the exact one, so what it leaves (if anything) goes to the next pass
            cost = 0;
            for (int i = 0; i < n; i++) { share[i] = Math.min(want[i], (long) Math.floor(level)); cost += share[i] * weight[i]; }
            return cost;
        }

        /** Every source of the pool pledges the same part of what it has left. */
        private void pledge(Pool pool, int stage, long left, long cost) {
            long open = cost;
            double part = cost / (double) left;
            for (int s : pool.members) {
                long has = free(s, stage), gives = cost == left ? has : Math.min(Math.min(has, open), (long) Math.floor(has * part));
                pledge(s, gives);
                open -= gives;
            }
            int n = pool.members.length;
            for (int k = 0, i = (int) Math.floorMod(rotation, (long) n); k < n && open > 0; k++, i = i + 1 == n ? 0 : i + 1) {
                int s = pool.members[i];
                long gives = Math.min(free(s, stage), Math.max(1, open / n));
                pledge(s, gives);
                open -= gives;
            }
            for (int s : pool.members) { if (open <= 0) break; long gives = Math.min(free(s, stage), open); pledge(s, gives); open -= gives; }
        }

        private void pledge(int s, long gives) { pledged[s] += gives; }

        private List<Pool> loadPools() { return loadPools != null ? loadPools : (loadPools = pools(false, false)); }
        private List<Pool> relayPools() { return relayPools != null ? relayPools : (relayPools = pools(false, true)); }
        private List<Pool> storagePools() { return storagePools != null ? storagePools : (storagePools = pools(true, true)); }

        /**
         * The pools in the order they give: by rank, and within a rank from another one every tick. To loads only the class
         * counts; the bank, the bus and the fill of a storage block count for other storage.
         */
        private List<Pool> pools(boolean charging, boolean toStorage) {
            var found = new HashMap<Rights, ArrayList<Integer>>();
            var order = new ArrayList<Rights>();
            Rights last = null; ArrayList<Integer> lastMembers = null;
            for (int s = 0; s < count; s++) {
                if (budget[s] <= 0) continue;
                var x = sources.get(s);
                boolean full = toStorage && (x.sourceClass() == 1 || x.hub());
                boolean single = plan.alone[s] || plan.sourceNode[s] < 0 || toStorage && plan.own[s] >= 0 && x.bus() < 0;
                int bus = full ? x.bus() : NONE, fill = full && x.bus() >= 0 ? x.fill() : 0, group = full ? x.group() : NONE, limit = charging ? x.chargeLimit() : 0;
                boolean charges = charging && x.chargesStorage();
                if (last == null || last.rank != x.rank() || last.sourceClass != x.sourceClass() || last.charges != charges || last.chargeLimit != limit || last.lastTier != x.lastTier() || last.hub != x.hub()
                        || last.bus != bus || last.fill != fill || last.group != group || last.alone != (single ? s : NONE)) {
                    last = new Rights(x.rank(), x.sourceClass(), charges, limit, x.lastTier(), x.hub(), bus, fill, group, single ? s : NONE);
                    lastMembers = found.get(last);
                    if (lastMembers == null) { found.put(last, lastMembers = new ArrayList<>()); order.add(last); }
                }
                lastMembers.add(s);
            }
            var pools = new ArrayList<Pool>(order.size());
            // 0.1.11.475: of one rank, a store that keeps its last energy for critical loads gives after the fuller ones
            // 0.1.11.477: and a substation after the generators of the line
            for (int rank = 0; rank <= FairShareDistributor.MAX_RANK; rank++) for (int late = 0; late < 2; late++) for (int served = FairShareDistributor.TIERS - 1; served >= 0; served--) {
                var same = new ArrayList<Pool>();
                for (var rights : order) if (rights.rank == rank && rights.hub == (late == 1) && rights.lastTier == served) {
                    int[] members = found.get(rights).stream().mapToInt(Integer::intValue).toArray();
                    same.add(new Pool(members[0], rank, rights.charges, members));
                }
                for (int i = 0, n = same.size(); i < n; i++) pools.add(same.get((int) Math.floorMod(rotation + i, (long) n)));
            }
            return pools;
        }

        // ---- the second step ----

        private void ways() {
            var tree = plan.tree;
            int nodes = tree.nodes();
            int[] supplyHead = plan.supplyHead, supplyTail = plan.supplyTail, demandHead = plan.demandHead, demandTail = plan.demandTail;
            Arrays.fill(supplyHead, NONE); Arrays.fill(demandHead, NONE);
            // a storage block that gives and takes in one tick: only the difference leaves or enters it
            for (int s = 0; s < count; s++) {
                int own = plan.own[s];
                if (own < 0 || pledged[s] <= 0 || wanted[own] <= 0) continue;
                long both = Math.min(pledged[s], wanted[own]);
                pledged[s] -= both; wanted[own] -= both;
            }
            // blocks that touch each other first: no cable, no loss (and the only way to a receiver without a cable)
            for (int s = 0; s < count; s++) if (pledged[s] > 0 && plan.touching[s] != null)
                for (int only = 1; only >= 0; only--) for (int r : plan.touching[s]) {
                    if (pledged[s] <= 0) break;
                    if (wanted[r] <= 0 || plan.receiverNode[r] < 0 != (only == 1) || !mayTouch(s, r)) continue;
                    move(s, r, NONE, Math.min(pledged[s], wanted[r]), 0);
                }
            for (int s = count - 1; s >= 0; s--) if (pledged[s] > 0 && plan.sourceNode[s] >= 0) {
                int node = plan.sourceNode[s];
                plan.nextSupply[s] = supplyHead[node];
                if (supplyHead[node] == NONE) supplyTail[node] = s;
                supplyHead[node] = s;
            }
            for (int r = wanted.length - 1; r >= 0; r--) if (wanted[r] > 0 && plan.receiverNode[r] >= 0) {
                int node = plan.receiverNode[r];
                plan.nextDemand[r] = demandHead[node];
                if (demandHead[node] == NONE) demandTail[node] = r;
                demandHead[node] = r;
            }
            for (int node = 0; node < nodes; node++) {
                match(tree, node);
                int up = tree.parent[node];
                if (up < 0) continue;
                if (supplyHead[node] != NONE) {
                    if (supplyHead[up] == NONE) supplyHead[up] = supplyHead[node]; else plan.nextSupply[supplyTail[up]] = supplyHead[node];
                    supplyTail[up] = supplyTail[node];
                }
                if (demandHead[node] != NONE) {
                    if (demandHead[up] == NONE) demandHead[up] = demandHead[node]; else plan.nextDemand[demandTail[up]] = demandHead[node];
                    demandTail[up] = demandTail[node];
                }
            }
        }

        /** A storage block never serves itself, its bank, or a fuller one on its bus by touching it. */
        private boolean mayTouch(int s, int r) {
            var source = sources.get(s);
            var receiver = receivers.get(r);
            return plan.own[s] != r && (source.sourceClass() == 0 || receiver.fromStorage())
                && (source.group() < 0 || source.group() != receiver.group());
        }

        /** Sets the supply that reached {@code node} against the demand that did, until one of them is used up. */
        private void match(FlowTree tree, int node) {
            int s = plan.supplyHead[node], r = plan.demandHead[node];
            while (s != NONE && r != NONE) {
                long milli = lossy ? tree.between(plan.sourceNode[s], plan.receiverNode[r], node) : 0;
                double part = milli * perMilli[s];
                if (part >= 1) {
                    // the way takes the whole packet, and it only gets longer toward the root: the farther one is out
                    if (tree.prefix[plan.receiverNode[r]] >= tree.prefix[plan.sourceNode[s]]) { result.lossCut[r] = true; r = plan.nextDemand[r]; }
                    else s = plan.nextSupply[s];
                    continue;
                }
                long most = part == 0 ? pledged[s] : Math.min(pledged[s], (long) Math.floor(pledged[s] / (1 + part)));
                long credit = Math.min(wanted[r], most);
                if (credit <= 0) { s = plan.nextSupply[s]; continue; }
                move(s, r, node, credit, part == 0 ? 0 : Math.min(pledged[s] - credit, (long) Math.floor(credit * part)));
                if (wanted[r] <= 0) r = plan.nextDemand[r]; else s = plan.nextSupply[s];
            }
            plan.supplyHead[node] = s; plan.demandHead[node] = r;
        }

        private void move(int s, int r, int node, long credit, long lost) {
            result.add(s, r, node, credit, lost);
            pledged[s] -= credit + lost; budget[s] -= credit + lost;
            wanted[r] -= credit; room[r] -= credit;
            if (rate[r] >= 0) rate[r] = Math.max(0, rate[r] - credit);
            relay[r] = Math.max(0, relay[r] - credit);
            int own = plan.own[s];
            if (own >= 0) room[own] += credit + lost;   // it made room in itself
        }

        /** What was lost on the way to each receiver, for the next plan. */
        private void measure() {
            if (!lossy) return;
            for (int r = 0; r < wanted.length; r++) if (result.credit[r] > 0) plan.lossShare[r] = result.lost[r] / (double) result.credit[r];
        }
    }

    private static long saturatingAdd(long a, long b) { long sum = a + b; return sum < 0 ? Long.MAX_VALUE : sum; }
}
