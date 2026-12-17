// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Independently owned numeric state for a server-thread transaction. This is
 * storage, not a wrapper around arbitrary legacy setters. No callbacks run in
 * the write phase. Game adapters must use this state as their authoritative
 * balance before they can participate in the same transaction.
 */
public final class NetworkCell {
    private final Thread owner = Thread.currentThread();
    /** The balance. Written by the owner thread only; volatile for {@link #observe}. */
    private volatile EnergyAmount balance;
    /** Counts the balance writes: a quote of an earlier revision is stale. */
    private long revision;
    private boolean retired;
    private Quote currentQuote;
    /** 0.1.11.399: the last transaction that listed this cell (finds a cell listed twice without a map per commit). */
    private Object transaction;

    /** Opaque identity-bound snapshot; callers cannot manufacture one. */
    public static final class Quote {
        private final NetworkCell cell;
        private final long revision;
        private final EnergyAmount balance;
        private Quote(NetworkCell cell) { this.cell = cell; this.revision = cell.revision; this.balance = cell.balance; }
        public long amount() { return balance.whole(); }
        public long fraction() { return balance.fraction(); }
        public EnergyAmount exactAmount() { return balance; }
    }
    /** Include zero-delta participants to protect their demand snapshots too. */
    public record Write(Quote expected, EnergyAmount next) {
        /** An integer transfer preserves the quoted fractional remainder. */
        public Write(Quote expected, long nextAmount) { this(expected, new EnergyAmount(nextAmount, expected.fraction())); }
        public Write {
            Objects.requireNonNull(expected, "expected");
            Objects.requireNonNull(next, "next");
        }
    }

    public NetworkCell(long initialAmount) {
        this(EnergyAmount.of(initialAmount));
    }
    public NetworkCell(EnergyAmount initialAmount) {
        balance = Objects.requireNonNull(initialAmount, "initialAmount");
    }
    private void onOwner() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Wrong storage thread");
    }
    /**
     * Thread-safe read-only balance snapshot for non-transactional observers
     * (e.g. off-thread NBT inspection by client HUD mods in singleplayer).
     * Cannot be used to construct a {@link Write} or participate in {@link #commit}.
     */
    public EnergyAmount observe() {
        return balance;
    }
    public Quote quote() {
        onOwner();
        if (retired) throw new IllegalStateException("Retired storage");
        if (currentQuote == null) currentQuote = new Quote(this);
        return currentQuote;
    }
    /** Loading, local consumption and policy changes invalidate prior quotes. */
    public void replace(long nextAmount) {
        replace(EnergyAmount.of(nextAmount));
    }
    public void replace(EnergyAmount nextAmount) {
        onOwner();
        if (retired) throw new IllegalStateException("Retired storage");
        write(Objects.requireNonNull(nextAmount, "nextAmount"));
    }
    private void write(EnergyAmount next) { balance = next; revision++; currentQuote = null; }
    /** Unload/removal permanently revokes this identity; reload creates a new cell. */
    public void retire() { onOwner(); retired = true; }

    /**
     * Validate everything before assigning any balance. Capacity/packet policy
     * belongs to the planner; observed over-capacity storage is representable.
     * The world guard runs once, before the final snapshot checks, so a guard
     * which changes a participant cannot authorize a stale transaction.
     */
    public static boolean commit(List<Write> requested, long dissipated, BooleanSupplier worldGuard) {
        return commit(requested, EnergyAmount.of(dissipated), worldGuard);
    }
    public static boolean commit(List<Write> requested, EnergyAmount dissipated, BooleanSupplier worldGuard) {
        Objects.requireNonNull(worldGuard, "worldGuard");
        var writes = List.copyOf(requested);
        var transaction = new Object();
        var sum = new EnergyTally().add(dissipated);
        for (var write : writes) {
            var cell = write.expected.cell;
            cell.onOwner();
            if (cell.transaction == transaction) throw new IllegalArgumentException("Duplicate cell");
            cell.transaction = transaction;
            sum.add(write.next).subtract(write.expected.balance);
        }
        if (!sum.isZero()) throw new IllegalArgumentException("Unbalanced transaction");
        if (!worldGuard.getAsBoolean()) return false;
        for (var write : writes) {
            var q = write.expected;
            if (q.cell.retired || q.cell.revision != q.revision) return false;
        }
        // no allocation and no check that can fail from here on
        for (int i = 0; i < writes.size(); i++) writes.get(i).expected.cell.write(writes.get(i).next);
        return true;
    }
}
