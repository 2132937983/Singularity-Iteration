// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.machine.Momentum;
import com.miophas.singularity_iteration.core.runtime.machine.PowerDraw;
import com.miophas.singularity_iteration.core.runtime.machine.RunMeter;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the drive of a processing machine: what a tick pays ({@link PowerDraw}), what running on adds
 * ({@link Momentum}) and what went through ({@link RunMeter}). {@link AbstractProcessingMachineBlockEntity#followsSupply()}
 * says which machines use the first two; the meter runs for all.
 */
final class Drive {
    private final AbstractProcessingMachineBlockEntity machine;
    final PowerDraw draw = new PowerDraw();
    final Momentum momentum = new Momentum();
    final RunMeter meter = new RunMeter();
    /** What the payment of the tick {@code worthAt} was worth. */
    private double worth;
    private long worthAt = Long.MIN_VALUE;
    /** The energy at the last tick of a parallel machine that waited for the energy of one operation. */
    private long waitedWith = -1;
    /** The last parallel tick had less energy than its operations needed. */
    private boolean shortOfPower;

    /** The last tick in which the machine paid, and what of its rated power that was. */
    private long spentAt = Long.MIN_VALUE;
    private double spentShare;
    /** It paid for a whole tick and never said what the tick was worth: a machine with rules of its own works as hard as it pays. */
    private boolean silent;
    /** It has said so at least once. */
    private boolean told;

    Drive(AbstractProcessingMachineBlockEntity machine) { this.machine = machine; }

    /**
     * {@code eu} left the machine's own store, whichever way it paid (a payment, a reservation, an exact amount): the only place
     * that counts its energy.
     */
    void spent(double eu) {
        long now = now();
        if (spentAt != now) {
            if (spentAt != Long.MIN_VALUE && worthAt < spentAt) silent = true;
            spentAt = now;
            spentShare = 0;
        }
        meter.energy(now, eu);
        if (!silent) return;
        double rated = machine.getDisplayedEnergyPerTick(), share = Math.min(1 - spentShare, rated > 0 ? eu / rated : 1);
        if (share <= 0) return;
        meter.work(now, share);
        spentShare += share;
    }

    /** Work is about to be done for this tick. An add-on that pays in its own way and says nothing of it has paid all of it. */
    void assumePaid() { if (worthAt != now()) worked(1); }

    /** Whether the machine works in operations that take their time by its payments. */
    boolean cycles() { return !silent && (told || machine.followsSupply()); }

    long now() { return machine.getLevel() == null ? 0 : machine.getLevel().getGameTime(); }

    /** The most that running on adds to the work of this machine now: 0 .. {@link Momentum#MAX_BONUS}. */
    double bonus() {
        double most = machine.momentumBonus();
        return most <= 0 ? 0 : machine.getMomentum() * most;
    }

    /** Pays for a tick that wants {@code need}: all of it, or what the supply gives. False when there is nothing. */
    boolean pay(long need) {
        long paid = draw.pay(machine.apiGetStoredEnergy(), need, machine.apiGetMaxEnergy());
        if (need > 0 && (paid <= 0 || machine.apiUseEnergy(paid, false) < paid)) {
            worked(0);
            return false;
        }
        worked(draw.share());
        return true;
    }

    /** A tick of work at {@code share} of the rated power was done and paid. */
    void worked(double share) {
        long now = now();
        worth = share;
        worthAt = now;
        silent = false;
        if (share <= 0) return;
        told = true;
        meter.work(now, share);
        if (machine.momentumBonus() > 0) momentum.work(now, share);
    }

    /** What the work of this tick is worth: the part that was paid, and what running on adds. Nothing paid, nothing done. */
    double worth() { return paidNow() * (1 + bonus()); }

    double paidNow() { return worthAt == now() ? worth : 0; }

    /** The machine stands for another reason than its supply. */
    void rest() {
        draw.rest();
        waitedWith = -1;
        shortOfPower = false;
    }

    /** A parallel machine short of the energy of one operation: true while its supply still fills the buffer. */
    boolean filling(long stored) {
        boolean more = stored > waitedWith;
        waitedWith = stored;
        shortOfPower = more;
        return more;
    }

    /** A parallel tick begins with {@code stored} EU for operations that need {@code needed}. */
    void parallel(long stored, double needed) {
        waitedWith = -1;
        shortOfPower = stored < needed;
    }

    /** True while the supply holds the machine back. */
    boolean scarce() { return draw.scarce() || shortOfPower; }

    /** Saved only for a machine that ran: old worlds and new machines have none of these keys. */
    void state(StateIO s) {
        double value = s.opt("run_momentum", momentum.value(), 0.0);
        long at = s.opt("run_momentum_time", momentum.value() == 0 ? 0 : momentum.time(), 0L);
        long operations = s.opt("run_operations", meter.operations(), 0L);
        double total = s.opt("run_energy", meter.total(), 0.0);
        if (!s.loading()) return;
        momentum.restore(value, at);
        meter.restore(operations, total);
    }
}
