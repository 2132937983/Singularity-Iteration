package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.runtime.processing.MachineSleep;

/**
 * 0.1.11.439: the idle sleep of one processing machine ({@link MachineSleep} has the rules and the switch). A machine that
 * stood idle for some ticks skips its production checks until something changes or the recheck time comes.
 */
final class IdleSleep {
    private final AbstractProcessingMachineBlockEntity machine;
    /** Goes up with every {@code setChanged()}, so with every change of the inventory too. */
    long stamp;
    private boolean asleep;
    /** Quiet ticks in a row. */
    private int quietTicks;
    /** The stamp when it fell asleep, the stored energy after the last full tick, and the time of the next recheck. */
    private long stampSeen, energySeen, until;

    IdleSleep(AbstractProcessingMachineBlockEntity machine) { this.machine = machine; }

    boolean asleep() { return asleep; }

    void wake() {
        asleep = false;
        quietTicks = 0;
    }

    /** True while the machine sleeps on at {@code now}; else it is awake from here on. */
    boolean skips(long now) {
        if (!asleep) return false;
        boolean unchanged = MachineSleep.enabled() && stamp == stampSeen && !machine.isWorking && machine.progress == 0
            && machine.apiGetStoredEnergy() == energySeen && !machine.isRemoved();
        if (unchanged && now < until) {
            MachineSleep.noteSkipped();
            return true;
        }
        asleep = false;
        // 0.1.10.38: woken only by the recheck time, one quiet tick puts it back to sleep; it ran every second tick in full
        quietTicks = unchanged ? MachineSleep.QUIET_TICKS - 1 : 0;
        return false;
    }

    /** After a full tick: counts it when it was quiet, and sleeps after enough of them. {@code before}: the stamp at its start. */
    void afterTick(long now, boolean production, long before) {
        if (!machine.idleSleepAllowed() || !MachineSleep.enabled()) {   // most machines do not sleep
            quietTicks = 0;
            return;
        }
        long energy = machine.apiGetStoredEnergy();
        boolean quiet = production && !machine.isWorking && machine.progress == 0 && !machine.cycle.held && stamp == before
            && energy == energySeen && batteryEmpty();
        energySeen = energy;
        quietTicks = quiet ? quietTicks + 1 : 0;
        if (quietTicks < MachineSleep.QUIET_TICKS) return;
        asleep = true;
        stampSeen = stamp;
        until = now + MachineSleep.RECHECK_TICKS;
    }

    private boolean batteryEmpty() {
        int slot = machine.getBatterySlot();
        return slot < 0 || slot >= machine.itemHandler.getSlots() || machine.itemHandler.getStackInSlot(slot).isEmpty();
    }
}
