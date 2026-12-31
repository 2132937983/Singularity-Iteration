package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.439: what the overclockers do to a processing machine: how many of them work (the slider), the progress of a tick,
 * and, once an operation is shorter than a tick, several operations in the same tick. Past that point an operation costs what
 * it costs at exactly one tick; more overclockers only add operations.
 *
 * <p>What a kind of machine may answer itself is asked through the protected methods of
 * {@link AbstractProcessingMachineBlockEntity}, so an override there counts here too.
 */
final class Overclock {
    /** An overclocked power at or above this may have stopped at the long limit. */
    private static final long SATURATED_POWER = 1L << 52;
    private static final int MOST = AbstractProcessingMachineBlockEntity.MAX_OPERATIONS_PER_TICK;
    private static final double EXPONENT = AbstractProcessingMachineBlockEntity.PARALLEL_ENERGY_EXPONENT;

    private final AbstractProcessingMachineBlockEntity machine;
    /** Share of the installed overclockers that work, in percent (saved). */
    private int throttle = 100;
    /** Overclockers in the upgrade slots, before the throttle. */
    private int installed;
    /** Fractions of a progress step and of an operation for the next tick (not saved). */
    private double progressCarry, operationCarry;
    /** Operations done in the last tick (for the screen; not saved). */
    private int lastOperations;
    /** True while a batch runs: it checks and pays the energy of each operation itself. */
    private boolean batch;
    /** The last answer of {@link #energyFor} and what it was for: it is asked several times a tick. */
    private double knownPower = -1, knownOperations = -1;
    private long knownEnergy;

    Overclock(AbstractProcessingMachineBlockEntity machine) { this.machine = machine; }

    // ------------------------------------------------------------------ the slider

    int throttle() { return throttle; }
    int installed() { return installed; }

    /** False when it is set to {@code percent} already. */
    boolean setThrottle(int percent) {
        int value = Math.clamp(percent, 0, 100);
        if (value == throttle) return false;
        throttle = value;
        return true;
    }

    /** {@code raw} with the overclockers that work; remembers how many there are. */
    MachineUpgradeStats throttled(MachineUpgradeStats raw) {
        installed = raw.getOverclockerCount();
        return raw.withActiveOverclockers(AbstractProcessingMachineBlockEntity.activeOverclockers(installed, throttle));
    }

    void state(StateIO s) {
        throttle = s.opt("scex_oc_throttle", throttle, 100);
        if (s.loading()) throttle = Math.clamp(throttle, 0, 100);
    }

    // ------------------------------------------------------------------ speed

    /**
     * The whole progress of this tick at {@code rate} a tick; the fraction goes to the next one. 0.1.11.455: when it follows
     * the payment, it is the share of the tick that was paid, with what running on adds, and may be 0.
     */
    int takeProgressStep(double rate, boolean paid) {
        if (paid && !batch) machine.drive.assumePaid();
        double v = (paid ? rate * machine.drive.worth() : rate) + progressCarry;
        int step = Math.max(paid ? 0 : 1, (int) Math.floor(v + 1e-9));
        progressCarry = Math.max(0, v - step);
        return step;
    }

    /** 0.1.11.455: work past the end of an operation, for the next one; never more than a tick of it. */
    void keep(int steps) { progressCarry = Math.min(progressCarry + steps, machine.progressRate() * 2); }

    /** 0.1.11.455: what one parallel operation costs now: a machine that has run on needs less for it. */
    long operationPrice() {
        long price = machine.parallelEnergyPerOperation();
        double bonus = machine.drive.bonus();
        return bonus <= 0 ? price : Math.max(Math.min(1, price), (long) Math.ceil(price / (1 + bonus)));
    }

    double operationsPerTick() { return machine.overclockOperationsPerTick() * machine.speedShare(); }

    /** Several operations a tick now. */
    boolean parallel() { return machine.parallelCapable() && operationsPerTick() > 1 + 1e-9; }

    /** The overclock alone makes an operation shorter than a tick (a slow rotor or a cold melt aside). */
    boolean pastOneTick() { return machine.parallelByOverclock() && machine.overclockOperationsPerTick() > 1 + 1e-9; }

    int lastOperations() { return lastOperations; }

    // ------------------------------------------------------------------ energy

    /**
     * The energy of one operation when a tick takes {@code power}; {@code unclocked} is the same power with no overclocker.
     * Past about 88 overclockers the power no longer fits a long and stops at its limit; then it follows from {@code unclocked}.
     */
    long energyFor(long power, double unclocked) {
        double ops = Math.max(1.0, machine.overclockOperationsPerTick());
        double p = power;
        if (power >= SATURATED_POWER && unclocked > 0) p = unclocked * machine.upgradeStats.getEnergyUsageMultiplier();
        if (p == knownPower && ops == knownOperations) return knownEnergy;
        double e = Math.exp(Math.log(Math.max(1e-300, p)) - EXPONENT * Math.log(ops));
        knownPower = p;
        knownOperations = ops;
        return knownEnergy = Math.max(0L, (long) Math.ceil(e - 1e-9));
    }

    /** The energy {@code raw} of one operation at the current overclock, as at the overclock that makes it one tick. */
    double frozen(double raw) {
        return raw / Math.pow(Math.max(1.0, machine.overclockOperationsPerTick()), EXPONENT - 1);
    }

    /** A tick at full overclock past one operation a tick: its operations at the frozen energy of one. */
    long fullTickEnergy() {
        return times(machine.parallelEnergyPerOperation(), atLeastOne(machine.overclockOperationsPerTick()), Long.MAX_VALUE / 2);
    }

    /** What a working tick with less than one operation pays (a rotor that spins up, past one tick: not 1.5^n EU/t). */
    long normalTickEnergy() { return pastOneTick() ? fullTickEnergy() : machine.getEffectiveEnergyPerTick(); }

    /** The draw that the screens show: in parallel mode that of the operations. */
    long shownEnergy() {
        if (!parallel()) return machine.getEffectiveEnergyPerTick();
        return times(machine.parallelEnergyPerOperation(), (int) Math.min(MOST, Math.floor(operationsPerTick() + 1e-9)), Long.MAX_VALUE);
    }

    /** Operations that the buffer holds for one tick. */
    int bufferedOperations() { return parallel() ? atLeastOne(operationsPerTick()) : 1; }

    /** Room for the operations of one tick, on top of the usual buffer. Sized by the overclock alone. */
    long bufferExtra() { return pastOneTick() ? fullTickEnergy() : 0; }

    /** The buffer past one operation a tick; at least one operation fits, so it does not jump while a rotor spins up. */
    long capacity() {
        long fixed = machine.baseCapacity + (long) machine.upgradeStats.getEnergyStorageCount() * MachineUpgradeStats.ENERGY_STORAGE_BONUS;
        long extra = Math.max(machine.parallelEnergyPerOperation(), bufferExtra());
        return extra > Long.MAX_VALUE - fixed ? Long.MAX_VALUE : fixed + extra;
    }

    private static int atLeastOne(double operations) { return (int) Math.min(MOST, Math.max(1, Math.ceil(operations - 1e-9))); }

    /** {@code energy * operations}, or {@code limit} when that is less. */
    private static long times(long energy, int operations, long limit) {
        return energy > limit / Math.max(1, operations) ? limit : energy * operations;
    }

    // ------------------------------------------------------------------ several operations a tick

    /** A tick that is not parallel: nothing is carried over from the last one that was. */
    void rest() {
        operationCarry = 0;
        lastOperations = 0;
    }

    /** True inside a batch. */
    boolean inBatch() { return batch; }

    /**
     * One tick: the speed gives the operations (the fraction is carried), and they run while the input, the output room and
     * the energy last. Operations the machine could not do are dropped, not saved up.
     */
    void tick() {
        WorkCycle cycle = machine.cycle;
        long perOperation = operationPrice();
        machine.fitBuffer();
        boolean ready;
        batch = true;
        try { ready = machine.canWork(); } finally { batch = false; }
        // 0.1.11.455: with a supply below one operation a tick it gathers the energy of one and works on, slower
        if (ready && machine.followsSupply() && machine.apiGetStoredEnergy() < perOperation && machine.isWorking
                && machine.drive.filling(machine.apiGetStoredEnergy())) {
            lastOperations = 0;
            return;
        }
        if (!ready || machine.apiGetStoredEnergy() < perOperation) {
            boolean changed = machine.isWorking || machine.progress != 0;
            rest();
            if (!ready) { machine.progress = 0; cycle.close(); }
            machine.stopWork();
            if (changed) machine.setChanged();
            return;
        }
        if (!cycle.open && !cycle.begin()) { machine.stopWork(); return; }
        double v = operationsPerTick() * (1 + machine.drive.bonus()) + operationCarry;
        int wanted = (int) Math.min(MOST, Math.floor(v + 1e-9));
        operationCarry = wanted >= MOST ? 0 : Math.max(0, v - wanted);
        machine.drive.parallel(machine.apiGetStoredEnergy(), (double) perOperation * wanted);
        int before = cycle.finished, done;
        batch = true;
        machine.holdChanges();   // also for a machine with a tick of its own
        try {
            done = machine.runParallelOperations(wanted, perOperation);
            if (done > 0) machine.setChanged();
        } finally { batch = false; machine.progress = 0; machine.releaseChanges(); }
        if (done < wanted) operationCarry = 0;
        lastOperations = done;
        machine.isWorking = done > 0;
        if (done > 0) machine.drive.worked(Math.min(1, done / Math.max(1.0, wanted)));
        if (done > 0) cycle.noteTime();
        cycle.complete(cycle.finished - before);
    }

    /** The batch of a machine that has no batch of its own: {@code doWork()} with the progress at its end, once per operation. */
    int runOneByOne(int operations, long energyPerOperation) {
        int done = 0;
        while (done < operations) {
            if (machine.apiGetStoredEnergy() < energyPerOperation || !machine.canWork() || !machine.beforeParallelOperation()) break;
            int before = machine.cycle.finished;
            machine.progress = machine.maxProgress;
            machine.doWork();
            if (machine.cycle.finished == before) break;
            pay(1, energyPerOperation);
            done++;
        }
        return done;
    }

    /** The batch of a recipe with one input slot and the same results every time, in one step. */
    int settle(int operations, long energyPerOperation, int inputSlot, int consumed, int[] outputSlots, List<ItemStack> results) {
        int n = RecipeSlots.batchFits(machine.itemHandler, inputSlot, consumed, outputSlots, results, affordable(operations, energyPerOperation));
        if (n <= 0) return 0;
        RecipeSlots.runBatch(machine.itemHandler, inputSlot, consumed, outputSlots, results, n);
        pay(n, energyPerOperation);
        machine.countFinishedOperations(n);
        return n;
    }

    void pay(int operations, long energyPerOperation) {
        if (operations > 0 && energyPerOperation > 0) machine.apiUseEnergy(energyPerOperation * operations, false);
    }

    /** The most operations the stored energy pays for, at most {@code operations}. */
    int affordable(int operations, long energyPerOperation) {
        return energyPerOperation <= 0 ? operations : (int) Math.min(operations, machine.apiGetStoredEnergy() / energyPerOperation);
    }
}
