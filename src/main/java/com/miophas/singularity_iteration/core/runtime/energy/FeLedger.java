// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import net.neoforged.neoforge.energy.IEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** One EU balance; output allowance is shared by native packets, items and FE. */
public final class FeLedger {
    public static final int FE_PER_EU = ILongEnergyStorage.FE_PER_EU;
    private final CustomEUEnergyStorage storage;
    private final LongSupplier clock;
    private final BooleanSupplier active;
    private long tick = Long.MIN_VALUE;
    private long received;
    private EnergyAmount extracted = EnergyAmount.ZERO;
    private long outputRevision;
    private boolean busy;
    private int uncertain;

    public FeLedger(CustomEUEnergyStorage storage, LongSupplier clock, BooleanSupplier active) {
        this.storage = storage; this.clock = clock; this.active = active;
    }
    public static EnergyAmount eu(long fe) {
        if (fe < 0) throw new IllegalArgumentException("Negative FE");
        return new EnergyAmount(fe / FE_PER_EU, (fe % FE_PER_EU) * (EnergyAmount.UNITS / FE_PER_EU));
    }
    // ------------------------------------------------------------------ 0.1.11.0 (C-1): the frame of a catch-up
    // The engine pauses the endpoints near an edit at the END of a tick and settles them at the next START. That START
    // belongs to the next tick: its transfer used the output and input budgets of that tick, which the END of the tick then
    // lacked, so every pause lost one tick of transfer. The engine now runs the catch-up in the frame of the paused tick.
    private static Thread frameThread;
    private static long frameTick;

    /**
     * 0.1.11.0 (C-1): runs {@code settlement} with the per-tick budgets of server tick {@code tick} on this thread, in
     * place of the clock's tick. A ledger that already counted a later tick has no room in an earlier frame (its count of
     * the earlier tick is gone).
     */
    public static void inFrame(long tick, Runnable settlement) {
        if (frameThread != null) throw new IllegalStateException("Nested ledger frame");
        frameThread = Thread.currentThread(); frameTick = tick;
        try { settlement.run(); } finally { frameThread = null; }
    }
    /** The tick of the budgets: the frame of a running catch-up on this thread, else the clock. */
    private long now() { return Thread.currentThread() == frameThread ? frameTick : clock.getAsLong(); }
    /** 0.1.11.0 (C-1): true in a frame earlier than the tick {@code slot} counted. */
    private static boolean pastFrame(long now, long slot) { return now < slot && Thread.currentThread() == frameThread; }

    public static int fe(EnergyAmount eu) {
        if (eu.whole() >= (Integer.MAX_VALUE / FE_PER_EU) + 1L) return Integer.MAX_VALUE;
        return (int)Math.min(Integer.MAX_VALUE, eu.whole() * FE_PER_EU + eu.fraction() / (EnergyAmount.UNITS / FE_PER_EU));
    }
    /** 0.1.11.471: the whole FE in {@code eu}, for partners that count in long. */
    public static long wideFe(EnergyAmount eu) {
        return eu.whole() >= Long.MAX_VALUE / FE_PER_EU ? Long.MAX_VALUE : eu.whole() * FE_PER_EU + eu.fraction() / (EnergyAmount.UNITS / FE_PER_EU);
    }
    private long limit(long eu) { return eu > Long.MAX_VALUE / FE_PER_EU ? Long.MAX_VALUE : Math.max(0, eu) * FE_PER_EU; }
    private long received() { return tick == now() ? received : 0; }

    // ------------------------------------------------------------------ 0.1.10.44 (I-3): one input budget
    // Native EU and FE (also whole-EU item and Joule inputs) used to have a maxReceive each per tick, so a machine
    // fed from both sides took up to twice its rated input. The engine now reports its native credits here; the FE
    // room of the tick shrinks by them (rounded up to whole FE), and the engine subtracts inputThisTick() from the
    // native room.
    private long nativeTick = Long.MIN_VALUE;
    private EnergyAmount nativeReceived = EnergyAmount.ZERO;
    /** 0.1.10.44 (I-3): the engine credited {@code amount} native EU to this storage in the current tick. */
    public void countNativeInput(EnergyAmount amount) {
        long now = now();
        if (nativeTick != now && !pastFrame(now, nativeTick)) { nativeTick = now; nativeReceived = EnergyAmount.ZERO; }
        nativeReceived = nativeReceived.addCapped(amount);
    }
    /** 0.1.10.44 (I-3): the EU that FE, whole-EU and Joule inputs brought in the current tick (4 FE = 1 EU). */
    public EnergyAmount inputThisTick() {
        long fe = received();
        return fe == 0 ? EnergyAmount.ZERO : new EnergyAmount(fe / FE_PER_EU, (fe % FE_PER_EU) * (EnergyAmount.UNITS / FE_PER_EU));
    }
    /** FE input room of the current tick: maxReceive less the FE received and the native EU credited (rounded up). */
    private long inputRoom() {
        long now = now();
        if (pastFrame(now, tick) || pastFrame(now, nativeTick)) return 0;
        var credited = nativeTick == now ? nativeReceived : EnergyAmount.ZERO;
        long unit = EnergyAmount.UNITS / FE_PER_EU;
        long nativeFe = credited.whole() > (Long.MAX_VALUE - FE_PER_EU) / FE_PER_EU ? Long.MAX_VALUE
            : credited.whole() * FE_PER_EU + credited.fraction() / unit + (credited.fraction() % unit != 0 ? 1 : 0);
        long used = received() > Long.MAX_VALUE - nativeFe ? Long.MAX_VALUE : received() + nativeFe;
        return Math.max(0, limit(storage.getMaxReceive()) - used);
    }
    private EnergyAmount extracted() { return tick == now() ? extracted : EnergyAmount.ZERO; }
    private EnergyAmount outputRoom() {
        return pastFrame(now(), tick) ? EnergyAmount.ZERO : extracted().roomBelow(Math.max(0, storage.getMaxExtract()));
    }
    private void count(boolean input, long amount) {
        long now = now();
        if (tick != now && !pastFrame(now, tick)) { tick = now; received = 0; extracted = EnergyAmount.ZERO; }
        if (input) received += amount;
        else { extracted = extracted.add(eu(Math.toIntExact(amount))); outputRevision++; }
    }
    public int receive(int requested, boolean simulate) {
        if (requested <= 0 || busy || !active.getAsBoolean()) return 0;
        int amount = (int)Math.min(requested, inputRoom());
        amount = Math.min(amount, fe(storage.scexExactAmount().roomBelow(storage.getCapacity())));
        if (!simulate && amount > 0) { storage.scexTransferFe(amount, true); count(true, amount); }
        return amount;
    }
    /** Whole-EU item input shares the standard FE input budget and preserves fractional room. */
    public long receiveWholeEu(long requested, boolean simulate) {
        if (requested <= 0 || busy || !active.getAsBoolean()) return 0;
        long amount = Math.min(requested, inputRoom() / FE_PER_EU);
        amount = Math.min(amount, storage.scexExactAmount().roomBelow(storage.getCapacity()).whole());
        if (!simulate && amount > 0) {
            long actual = storage.generateEnergyInternal(amount, false);
            if (actual < 0 || actual > amount) throw new IllegalStateException("Invalid owned EU reception");
            count(true, actual * FE_PER_EU);
            return actual;
        }
        return amount;
    }
    public int extract(int requested, boolean simulate) {
        if (requested <= 0 || busy || uncertain != 0 || !active.getAsBoolean() || !storage.isOutputEnabled()) return 0;
        int amount = Math.min(requested, fe(outputRoom()));
        amount = Math.min(amount, fe(storage.scexExactAmount()));
        if (!simulate && amount > 0) { storage.scexTransferFe(amount, false); count(false, amount); }
        return amount;
    }
    /** Storage-slot EU items share the same output allowance as FE faces and active sending. */
    public long extractWholeEu(long requested, boolean simulate) {
        if (requested <= 0 || busy || uncertain != 0 || !active.getAsBoolean() || !storage.isOutputEnabled()) return 0;
        long amount = Math.min(requested, outputRoom().whole());
        amount = Math.min(amount, storage.scexExactAmount().whole());
        if (!simulate && amount > 0) {
            long actual = storage.consumeEnergyInternal(amount, false);
            if (actual < 0 || actual > amount) throw new IllegalStateException("Invalid owned EU extraction");
            countOutput(EnergyAmount.of(actual));
            return actual;
        }
        return amount;
    }
    // ------------------------------------------------------------------ charge-slot budget
    // Items in a storage block's charge slot used to draw from the same per-tick output allowance
    // as the cable / FE faces. Item charging runs in the block's own tick, before the network
    // dispatch, so a battery, tool or armor that accepted a full tier packet left the network an
    // allowance of zero: the box stopped sending power while anything was charging. The slot now
    // has its own tier-rated allowance (IC2: charge slot and output are independent); the shared
    // balance and the output revision still guard outstanding network quotes.
    private long itemTick = Long.MIN_VALUE;
    private long itemSpentFe;
    private long itemSpentFe() { return itemTick == clock.getAsLong() ? itemSpentFe : 0; }
    private void countItem(long fe) {
        long now = clock.getAsLong();
        if (itemTick != now) { itemTick = now; itemSpentFe = 0; }
        itemSpentFe += fe; outputRevision++;
    }
    private boolean itemAllowed() {
        return !busy && uncertain == 0 && active.getAsBoolean() && storage.isOutputEnabled();
    }
    /** Whole EU for a charge-slot item: its own tier-rated budget, not the network output allowance. */
    public long extractItemWholeEu(long requested, boolean simulate) {
        if (requested <= 0 || !itemAllowed()) return 0;
        long room = Math.max(0, limit(storage.getMaxExtract()) - itemSpentFe()) / FE_PER_EU;
        long amount = Math.min(requested, Math.min(room, storage.scexExactAmount().whole()));
        if (!simulate && amount > 0) {
            long actual = storage.consumeEnergyInternal(amount, false);
            if (actual < 0 || actual > amount) throw new IllegalStateException("Invalid owned EU extraction");
            countItem(actual * FE_PER_EU);
            return actual;
        }
        return amount;
    }
    /** FE for a charge-slot item (other mods' FE items): same separate budget. */
    public int extractItemFe(int requested, boolean simulate) {
        if (requested <= 0 || !itemAllowed()) return 0;
        int amount = (int) Math.min(requested, Math.max(0, limit(storage.getMaxExtract()) - itemSpentFe()));
        amount = Math.min(amount, fe(storage.scexExactAmount()));
        if (!simulate && amount > 0) { storage.scexTransferFe(amount, false); countItem(amount); }
        return amount;
    }

    private void countOutput(EnergyAmount amount) {
        long now = now();
        if (tick != now && !pastFrame(now, tick)) { tick = now; received = 0; extracted = EnergyAmount.ZERO; }
        extracted = extracted.add(amount); outputRevision++;
    }
    /** Immutable allowance quote. No balance or allowance is consumed by planning. */
    public static final class OutputQuote {
        private final FeLedger owner;
        private final long time, revision, limit;
        private final EnergyAmount spent, allowance;
        private OutputQuote(FeLedger owner) {
            this.owner = owner; time = owner.now(); revision = owner.outputRevision;
            limit = owner.storage.getMaxExtract(); spent = owner.extracted();
            allowance = owner.outputAllowed() && !pastFrame(time, owner.tick) ? spent.roomBelow(Math.max(0, limit)) : EnergyAmount.ZERO;
        }
        public EnergyAmount allowance() { return allowance; }
        public EnergyAmount limitOffer(EnergyAmount balance) { return balance.min(allowance); }
        private boolean sameCounters() {
            return time == owner.now() && revision == owner.outputRevision
                && limit == owner.storage.getMaxExtract() && spent.equals(owner.extracted())
                && !owner.busy && owner.uncertain == 0 && owner.storage.isOutputEnabled();
        }
    }
    /** Gross source debit, including wire loss; a simultaneous credit must not cancel it. */
    public static final class OutputDebit {
        private final OutputQuote quote;
        private final EnergyAmount nextSpent;
        public OutputDebit(OutputQuote quote, EnergyAmount amount) {
            this.quote = Objects.requireNonNull(quote);
            if (amount.isZero() || amount.compareTo(quote.allowance) > 0)
                throw new IllegalArgumentException("Native output exceeds the quoted allowance");
            nextSpent = quote.spent.add(amount);
        }
    }
    private boolean outputAllowed() {
        return !busy && uncertain == 0 && active.getAsBoolean() && storage.isOutputEnabled();
    }
    /** 0.1.11.399: the last native output commit that listed this ledger (finds one listed twice). */
    private Object lastCommit;
    public OutputQuote quoteNativeOutput() { return new OutputQuote(this); }
    /**
     * Couple allowance writes to the owned network's atomic balance transaction.
     * The transaction must call the supplied guard in its final validation phase,
     * before any balance writes, and run no foreign callbacks after that guard.
     * The successful publication below only assigns already prepared state.
     */
    public static boolean commitNativeOutput(List<OutputDebit> requested,
            Function<BooleanSupplier, Boolean> transaction) {
        var debits = List.copyOf(requested);
        var commit = new Object();
        for (var debit : debits) {
            if (debit.quote.owner.lastCommit == commit) throw new IllegalArgumentException("Duplicate native output owner");
            debit.quote.owner.lastCommit = commit;
        }
        boolean[] validated = {false};
        boolean committed = transaction.apply(() -> {
            validated[0] = false;
            for (var debit : debits) if (!debit.quote.owner.outputAllowed()) return false;
            // All potentially querying guards run before the final counter checks.
            for (var debit : debits) if (!debit.quote.sameCounters()) return false;
            validated[0] = true;
            return true;
        });
        if (!committed) return false;
        if (!validated[0]) throw new IllegalStateException("Network transaction omitted output validation");
        for (int i = 0; i < debits.size(); i++) {
            var debit = debits.get(i); var owner = debit.quote.owner;
            if (owner.tick != debit.quote.time) { owner.tick = debit.quote.time; owner.received = 0; }
            owner.extracted = debit.nextSpent; owner.outputRevision++;
        }
        return true;
    }
    /** Reserve before entering foreign code; release only the confirmed, rejected remainder. */
    public int push(IEnergyStorage target) {
        return push(target, () -> true);
    }
    public int push(IEnergyStorage target, BooleanSupplier allowed) {
        if (target == null || busy || uncertain != 0 || !active.getAsBoolean() || !allowed.getAsBoolean()) return 0;
        int offered = extract(Integer.MAX_VALUE, true);
        if (offered == 0) return 0;
        busy = true;
        try {
            if (!target.canReceive()) return 0;
            int quote = target.receiveEnergy(offered, true);
            if (quote <= 0 || quote > offered) return 0;
            // Quote callbacks may have changed the world or source through another interface.
            if (!active.getAsBoolean() || !allowed.getAsBoolean() || !storage.isOutputEnabled()) return 0;
            quote = Math.min(quote, fe(storage.scexExactAmount()));
            if (quote == 0) return 0;
            storage.scexTransferFe(quote, false); count(false, quote); uncertain = quote;
            int accepted = target.receiveEnergy(quote, false);
            if (accepted < 0 || accepted > quote) return 0;
            int refund = quote - accepted;
            storage.scexTransferFe(refund, true);
            extracted = extracted.subtract(eu(refund)); outputRevision++; uncertain = 0;
            return accepted;
        } finally { busy = false; }
    }
    /** Import only confirmed foreign extraction. The input reservation blocks recursive FE use. */
    public int pull(IEnergyStorage source, int lossFe, BooleanSupplier allowed) {
        if (source == null || lossFe < 0 || busy || !active.getAsBoolean() || !allowed.getAsBoolean()) return 0;
        int room = receive(Integer.MAX_VALUE, true);
        if (room == 0) return 0;
        busy = true;
        try {
            if (!source.canExtract()) return 0;
            int maximum = (int)Math.min(Integer.MAX_VALUE, (long)room + lossFe);
            int quoted = source.extractEnergy(maximum, true);
            if (quoted <= lossFe || quoted > maximum || !active.getAsBoolean() || !allowed.getAsBoolean()) return 0;
            // Foreign simulation can change policy. Recompute the actual input room before extraction.
            int currentRoom = (int)Math.min(Integer.MAX_VALUE, inputRoom());
            currentRoom = Math.min(currentRoom, fe(storage.scexExactAmount().roomBelow(storage.getCapacity())));
            if (currentRoom == 0) return 0;
            quoted = (int)Math.min(quoted, (long)currentRoom + lossFe);
            int extracted = source.extractEnergy(quoted, false);
            if (extracted < 0 || extracted > quoted) throw new IllegalStateException("Invalid foreign extraction receipt");
            int accepted = Math.max(0, extracted - lossFe);
            // Once extraction is confirmed, preserve the acquired balance even if the
            // callback shrank capacity. There is no callback between credit and accounting.
            if (accepted > 0) { storage.scexTransferFe(accepted, true); count(true, accepted); }
            return extracted;
        } finally { busy = false; }
    }
    public int uncertainOutput() { return uncertain; }
    public void loadUncertainOutput(int amount) { uncertain = Math.max(0, amount); outputRevision++; }
    /**
     * 0.1.11.3: closes an uncertain output as delivered. The quote was debited before the foreign call that threw or
     * returned an invalid receipt, so nothing is credited back (no duplication); the owner only calls this after a
     * pause. Before, nothing ever cleared it and the latch blocked all FE output of the block, across reloads.
     */
    public void writeOffUncertainOutput() { if (!busy && uncertain != 0) { uncertain = 0; outputRevision++; } }
    public IEnergyStorage port(BooleanSupplier input, BooleanSupplier output) {
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) { return input.getAsBoolean() ? receive(amount, simulate) : 0; }
            @Override public int extractEnergy(int amount, boolean simulate) { return output.getAsBoolean() ? extract(amount, simulate) : 0; }
            @Override public int getEnergyStored() { return fe(storage.scexExactAmount()); }
            @Override public int getMaxEnergyStored() { return fe(EnergyAmount.of(storage.getCapacity())); }
            @Override public boolean canReceive() { return input.getAsBoolean() && active.getAsBoolean() && storage.getMaxReceive() > 0; }
            @Override public boolean canExtract() { return output.getAsBoolean() && active.getAsBoolean() && uncertain == 0 && storage.isOutputEnabled() && storage.getMaxExtract() > 0; }
        };
    }
}
