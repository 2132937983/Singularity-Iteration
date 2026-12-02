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

/**
 * 0.1.11.268: battery boxes of one tier next to each other (on any of the six faces) work as one bank, like the solar panels'
 * grid-tie ({@code SolarGrid}):
 * <ul>
 *   <li>the bank holds what its boxes hold: each keeps its own storage and capacity, and once a tick the energy is moved,
 *       exactly, to the boxes it is drawn from (by cables, charged items or a charge pad), in proportion to what each gave;
 *       while nothing draws (or for {@link #FOLLOW_TICKS} after the last draw) it is spread by capacity, so a box that
 *       is fed passes it on;</li>
 *   <li>each box may send and take as many packets a tick as there are boxes (at most the network's
 *       {@code MAX_PACKETS_PER_ROUND}), each of its own tier's size.</li>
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

    /** The bank's stored EU (whole). */
    public long stored() {
        long sum = 0;
        for (var m : members) sum = saturatingAdd(sum, m.bankStorage().getAmount());
        return sum;
    }

    /** Whether two boxes join: both join banks and they are the same tier (a charge pad joins its plain box). */
    static boolean joins(AbstractEnergyStorageBlockEntity a, AbstractEnergyStorageBlockEntity b) {
        Class<?> ka = a.bankKind(), kb = b.bankKind();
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
        for (var m : bank.members) {
            if (m.bank != null && m.bank != bank) m.bank.invalidate();
            m.bank = bank;
            var s = m.bankStorage();
            m.bankAfter = s.scexNetworkControlled() ? s.scexExactAmount().toDouble() : s.getAmount();
        }
        return bank;
    }

    /** Packets a tick a box of the bank may send or take: one for every box, at most {@code limit}. */
    int packets(int limit) { return (int) Math.max(1, Math.min(limit, valid ? members.size() : 1)); }

    private static long saturatingAdd(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }

    /**
     * Moves the bank's energy to where it is drawn, once a game tick (the first box to tick does it). What some boxes give,
     * the others take.
     */
    void balance(long gameTime) {
        if (balancedAt == gameTime) return;
        balancedAt = gameTime;
        int n = members.size();
        boolean exact = true;
        for (var m : members) {
            if (m.isRemoved()) { valid = false; return; }
            exact &= m.bankStorage().scexNetworkControlled();
        }
        int shift = exact ? EnergyAmount.FRACTION_BITS : 0;
        BigInteger[] have = new BigInteger[n], room = new BigInteger[n], target = new BigInteger[n], weight = new BigInteger[n];
        double[] draw = new double[n];
        BigInteger total = BigInteger.ZERO;
        boolean drawn = false;
        double in = 0, out = 0;
        for (int i = 0; i < n; i++) {
            var m = members.get(i);
            CustomEUEnergyStorage s = m.bankStorage();
            double held;
            if (exact) {
                EnergyAmount amount = s.scexExactAmount();
                have[i] = amount.isZero() ? BigInteger.ZERO : amount.units();
                held = amount.toDouble();
            } else {
                long whole = s.getAmount();
                have[i] = BigInteger.valueOf(whole);
                held = whole;
            }
            total = total.add(have[i]);
            double change = held - m.bankAfter;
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
        BigInteger weights = BigInteger.ZERO;
        for (int i = 0; i < n; i++) {
            weight[i] = draw != null ? BigInteger.valueOf(draw[i] > 1e-6 ? Math.max(1, Math.round(draw[i] * 1024)) : 0)
                : BigInteger.valueOf(members.get(i).ownCapacity());
            weights = weights.add(weight[i]);
        }
        if (weights.signum() <= 0) { remember(have, shift); return; }
        BigInteger given = BigInteger.ZERO;
        for (int i = 0; i < n; i++) {
            target[i] = total.multiply(weight[i]).divide(weights).min(room[i]);
            given = given.add(target[i]);
        }
        // what is left (rounding, or more than a box holds) goes to boxes with room, the weighted ones first
        BigInteger left = total.subtract(given);
        for (int pass = 0; pass < 2 && left.signum() > 0; pass++) {
            for (int i = 0; i < n && left.signum() > 0; i++) {
                if (pass == 0 && weight[i].signum() == 0) continue;
                BigInteger space = room[i].subtract(target[i]);
                if (space.signum() <= 0) continue;
                BigInteger put = space.min(left);
                target[i] = target[i].add(put);
                left = left.subtract(put);
            }
        }
        if (left.signum() != 0) { remember(have, shift); return; }
        // take first, then give: every write stays within the box's capacity
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                int c = target[i].compareTo(have[i]);
                if (pass == 0 ? c >= 0 : c <= 0) continue;
                CustomEUEnergyStorage s = members.get(i).bankStorage();
                BigInteger diff = target[i].subtract(have[i]).abs();
                if (!exact) s.setEnergy(target[i].longValueExact());
                else if (pass == 0) s.scexConsumeEnergy(EnergyAmount.fromUnits(diff), false);
                else s.scexGenerateEnergy(EnergyAmount.fromUnits(diff), false);
            }
        }
        remember(target, shift);
    }

    /** What each box holds after the balance, to see next tick what was drawn from it. */
    private void remember(BigInteger[] held, int shift) {
        double scale = Math.scalb(1.0, -shift);
        for (int i = 0; i < members.size(); i++) members.get(i).bankAfter = held[i].doubleValue() * scale;
    }
}
