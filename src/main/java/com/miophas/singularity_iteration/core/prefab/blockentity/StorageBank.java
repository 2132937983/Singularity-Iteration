package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.268: battery boxes of one tier next to each other (on any of the six faces) work as one bank, like the solar panels'
 * grid-tie ({@code SolarGrid}):
 * <ul>
 *   <li>the bank holds what its boxes hold: each keeps its own storage and capacity, and once a tick the energy is moved,
 *       exactly, to the boxes it is drawn from (by cables, charged items or a charge pad), in proportion to what each gave
 *       (every other box keeps what it may send in a tick, so that its line can start to draw: 0.1.11.477);
 *       while nothing draws (or for {@link #FOLLOW_TICKS} after the last draw) it is spread by capacity, so a box that
 *       is fed passes it on;</li>
 *   <li>the whole bank sends as many packets a tick as there are boxes (at most the network's
 *       {@code MAX_PACKETS_PER_ROUND} from one face, far more than a bank has boxes), shared by the boxes that are sending, each packet of its own tier's
 *       size (0.1.11.275; before, each box could send that many, so a bank sent the square of its size).</li>
 * </ul>
 * Energy is moved, never made or lost; breaking a box takes only what it holds. A bank is found by a walk over joining
 * neighbours in loaded chunks and kept until a box joins (placed or loaded next to it) or leaves (broken or unloaded).
 */
public final class StorageBank {
    /** The walk stops at this many boxes. */
    public static final int MAX_MEMBERS = 1024;
    /** Ticks the energy keeps going to the boxes last drawn from when nothing drew this tick. */
    public static final int FOLLOW_TICKS = 40;

    private final List<AbstractEnergyStorageBlockEntity> members;
    private final long capacity;
    private boolean valid = true;
    private long balancedAt = Long.MIN_VALUE;
    private double[] lastDraw;
    private long lastDrawAt = Long.MIN_VALUE;
    /** What went in and out of the bank in the last balance (whole EU, for the screen). */
    private long inLast, outLast;

    private StorageBank(List<AbstractEnergyStorageBlockEntity> members) {
        this.members = members;
        long sum = 0;
        for (var m : members) sum = saturatingAdd(sum, m.ownCapacity());
        this.capacity = sum;
    }

    public int size() { return members.size(); }
    public boolean valid() { return valid; }
    public void invalidate() { valid = false; }
    public List<AbstractEnergyStorageBlockEntity> members() { return members; }
    /** The bank's capacity: the sum of its boxes'. */
    public long capacity() { return capacity; }
    /** EU that came into the bank and left it between the last two balances. */
    public long inLast() { return inLast; }
    public long outLast() { return outLast; }

    /**
     * The bank's stored EU (whole). 0.1.11.295: summed once a balance (a game tick), not on every call: the redstone
     * modes of every box asked for it once to three times a tick, which made a bank of n boxes cost n² a tick.
     */
    public long stored() {
        if (storedAt == balancedAt && balancedAt != Long.MIN_VALUE) return storedSum;
        long sum = 0;
        for (var m : members) sum = saturatingAdd(sum, m.bankStorage().getAmount());
        storedAt = balancedAt;
        storedSum = sum;
        return sum;
    }

    private long storedAt = Long.MIN_VALUE, storedSum;

    /** Whether two boxes join: both join banks and they are the same tier (a charge pad joins its plain box). */
    static boolean joins(AbstractEnergyStorageBlockEntity a, AbstractEnergyStorageBlockEntity b) {
        Object ka = a.bankKind(), kb = b.bankKind();
        return ka != null && ka == kb;
    }

    /** The bank of {@code start}: the boxes reached through their faces. Each of them is given the new bank. */
    static StorageBank build(AbstractEnergyStorageBlockEntity start) {
        Level level = start.getLevel();
        var found = new LinkedHashMap<BlockPos, AbstractEnergyStorageBlockEntity>();
        found.put(start.getBlockPos(), start);
        if (level != null && start.bankKind() != null) {
            var queue = new ArrayDeque<AbstractEnergyStorageBlockEntity>();
            queue.add(start);
            walk:
            while (!queue.isEmpty()) {
                var at = queue.poll();
                for (Direction side : Direction.values()) {
                    BlockPos next = at.getBlockPos().relative(side);
                    if (found.containsKey(next) || !level.isLoaded(next)) continue;
                    if (!(level.getBlockEntity(next) instanceof AbstractEnergyStorageBlockEntity other) || other.isRemoved()) continue;
                    if (!joins(start, other)) continue;
                    if (other.bank != null && other.bank.valid() && other.bank.size() > 1) continue;
                    found.put(next, other);
                    queue.add(other);
                    if (found.size() >= MAX_MEMBERS) break walk;
                }
            }
        }
        var bank = new StorageBank(List.copyOf(found.values()));
        for (int i = 0; i < bank.members.size(); i++) bank.members.get(i).bankIndex = i;
        for (var m : bank.members) {
            if (m.bank != null && m.bank != bank) m.bank.invalidate();
            m.bank = bank;
            var s = m.bankStorage();
            m.bankAfter = s.scexExactAmount();
        }
        return bank;
    }

    /** Packets a tick a box of the bank may send or take: one for every box, at most {@code limit}. */
    int packets(int limit) { return (int) Math.max(1, Math.min(limit, valid ? members.size() : 1)); }

    /** 0.1.11.275: the game time each box last sent power out of the bank, and last took power in. */
    private long[] outAt, inAt;

    /**
     * 0.1.11.275: the packets a tick {@code member} may send ({@code out}) or take: the bank has one packet a tick for each
     * box, shared by the boxes that sent (took) power in the last {@link #FOLLOW_TICKS} ticks; a box that did not keeps one,
     * so it can start. At most {@code limit} a face. (0.1.11.268 gave every box the whole bank's packets, so a bank with
     * cables on many boxes sent the square of its size.)
     */
    int packetsFor(AbstractEnergyStorageBlockEntity member, boolean out, int limit) {
        int n = members.size(), me = member.bankIndex;
        if (me < 0 || me >= n || members.get(me) != member) me = members.indexOf(member);
        long[] at = out ? outAt : inAt;
        if (!valid || n < 2 || me < 0 || at == null) return 1;
        // 0.1.11.295: the ranks are counted once a balance; every box asked for them two or three times a tick, each
        // time walking the whole bank (a bank of 1,024 boxes took 0.74 ms a tick, standing idle)
        if (ranksAt != balancedAt || outRank == null || outRank.length != n) countRanks(n);
        int rank = (out ? outRank : inRank)[me], active = out ? outActive : inActive;
        if (rank < 0) return 1;
        int share = n / active + (rank < n % active ? 1 : 0);
        return Math.max(1, Math.min(limit, share));
    }

    private long ranksAt = Long.MIN_VALUE;
    private int[] outRank, inRank;
    private int outActive, inActive;

    /** Each box's place among the boxes that sent (took) power in the last {@link #FOLLOW_TICKS} ticks, -1 if it did not. */
    private void countRanks(int n) {
        if (outRank == null || outRank.length != n) { outRank = new int[n]; inRank = new int[n]; }
        long now = balancedAt;
        int o = 0, in = 0;
        for (int i = 0; i < n; i++) {
            outRank[i] = now - outAt[i] > FOLLOW_TICKS ? -1 : o++;
            inRank[i] = now - inAt[i] > FOLLOW_TICKS ? -1 : in++;
        }
        outActive = o;
        inActive = in;
        ranksAt = now;
    }

    private static long saturatingAdd(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }

    /**
     * Moves the bank's energy to where it is drawn, once a game tick (the first box to tick does it). What some boxes give,
     * the others take.
     */
    void balance(long gameTime) {
        if (outAt == null || outAt.length != members.size()) {
            outAt = new long[members.size()];
            inAt = new long[members.size()];
            Arrays.fill(outAt, Long.MIN_VALUE / 2);
            Arrays.fill(inAt, Long.MIN_VALUE / 2);
        }
        if (balancedAt == gameTime) return;
        balancedAt = gameTime;
        int n = members.size();
        for (var m : members) if (m.isRemoved()) { valid = false; return; }
        // in units of 2^-52 EU (0.1.11.272: the old grid's whole-EU path is gone)
        int shift = EnergyAmount.FRACTION_BITS;
        BigInteger[] have = new BigInteger[n], room = new BigInteger[n], weight = new BigInteger[n];
        double[] draw = new double[n];
        BigInteger total = BigInteger.ZERO;
        boolean drawn = false;
        double in = 0, out = 0;
        for (int i = 0; i < n; i++) {
            var m = members.get(i);
            CustomEUEnergyStorage s = m.bankStorage();
            EnergyAmount amount = s.scexExactAmount();
            have[i] = amount.isZero() ? BigInteger.ZERO : amount.units();
            total = total.add(have[i]);
            // 0.1.11.471: the exact difference; the difference of two doubles was wrong by up to 128 EU at 10^18 EU
            double change = amount.compareTo(m.bankAfter) >= 0 ? amount.subtract(m.bankAfter).toDouble() : -m.bankAfter.subtract(amount).toDouble();
            if (change < -1e-6) outAt[i] = gameTime;
            else if (change > 1e-6) inAt[i] = gameTime;
            draw[i] = Math.max(0, -change);
            if (change > 0) in += change; else out -= change;
            if (draw[i] > 1e-6) drawn = true;
        }
        inLast = Math.round(in);
        outLast = Math.round(out);
        if (n < 2) { remember(have, shift); return; }
        if (drawn) { lastDraw = draw; lastDrawAt = gameTime; }
        else if (lastDraw != null && lastDraw.length == n && gameTime - lastDrawAt <= FOLLOW_TICKS) draw = lastDraw;
        else draw = null;
        if (total.signum() == 0) { remember(have, shift); return; }
        BigInteger roomTotal = BigInteger.ZERO;
        for (int i = 0; i < n; i++) {
            room[i] = BigInteger.valueOf(members.get(i).bankStorage().getCapacity()).shiftLeft(shift);
            roomTotal = roomTotal.add(room[i]);
        }
        if (roomTotal.signum() <= 0 || total.compareTo(roomTotal) > 0) { remember(have, shift); return; }
        // the weights: what each box gave (to the boxes drawn from), else each box's own capacity
        BigInteger[] ready = new BigInteger[n];
        for (int i = 0; i < n; i++) {
            var m = members.get(i);
            weight[i] = draw != null ? BigInteger.valueOf(draw[i] > 1e-6 ? Math.max(1, Math.round(draw[i] * 1024)) : 0)
                : BigInteger.valueOf(m.ownCapacity());
            ready[i] = draw == null ? BigInteger.ZERO : BigInteger.valueOf(m.getPacketSize()).multiply(BigInteger.valueOf(m.getPacketCount())).shiftLeft(shift);
        }
        BigInteger[] target = shares(total, room, weight, ready);
        if (target == null) { remember(have, shift); return; }
        // take first, then give: every write stays within the box's capacity
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                int c = target[i].compareTo(have[i]);
                if (pass == 0 ? c >= 0 : c <= 0) continue;
                CustomEUEnergyStorage s = members.get(i).bankStorage();
                BigInteger diff = target[i].subtract(have[i]).abs();
                if (pass == 0) s.scexConsumeEnergy(EnergyAmount.fromUnits(diff), false);
                else s.scexGenerateEnergy(EnergyAmount.fromUnits(diff), false);
            }
        }
        remember(target, shift);
    }

    /**
     * 0.1.11.477: how {@code total} is spread over the boxes. Each first gets what it may send in a tick ({@code ready}), all of them
     * together at most half of the total, the rest goes by {@code weight}. Before, a box that did not give held nothing while another one
     * gave, so the line on it could never start to draw. {@code null} when it does not fit or nothing has a weight.
     */
    static BigInteger @Nullable [] shares(BigInteger total, BigInteger[] room, BigInteger[] weight, BigInteger[] ready) {
        int n = room.length;
        BigInteger weights = BigInteger.ZERO, asked = BigInteger.ZERO, half = total.shiftRight(1);
        for (int i = 0; i < n; i++) {
            weights = weights.add(weight[i]);
            asked = asked.add(ready[i].min(room[i]));
        }
        if (weights.signum() <= 0) return null;
        var out = new BigInteger[n];
        BigInteger rest = total;
        for (int i = 0; i < n; i++) {
            out[i] = ready[i].min(room[i]);
            if (asked.compareTo(half) > 0) out[i] = out[i].multiply(half).divide(asked);
            rest = rest.subtract(out[i]);
        }
        BigInteger left = rest;
        for (int i = 0; i < n; i++) {
            BigInteger put = rest.multiply(weight[i]).divide(weights).min(room[i].subtract(out[i]));
            out[i] = out[i].add(put);
            left = left.subtract(put);
        }
        // what is left (rounding, or more than a box holds) goes to boxes with room, the weighted ones first
        for (int pass = 0; pass < 2 && left.signum() > 0; pass++) {
            for (int i = 0; i < n && left.signum() > 0; i++) {
                if (pass == 0 && weight[i].signum() == 0) continue;
                BigInteger put = room[i].subtract(out[i]).min(left);
                if (put.signum() <= 0) continue;
                out[i] = out[i].add(put);
                left = left.subtract(put);
            }
        }
        return left.signum() == 0 ? out : null;
    }

    /** What each box holds after the balance, to see next tick what was drawn from it. */
    private void remember(BigInteger[] held, int shift) {
        for (int i = 0; i < members.size(); i++) members.get(i).bankAfter = EnergyAmount.fromUnits(held[i]);
    }
}
