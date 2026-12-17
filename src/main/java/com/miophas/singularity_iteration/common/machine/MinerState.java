// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import java.util.Locale;

/**
 * 0.1.11.251 (miner overhaul K1): what a miner is doing, or why it stands still. The GUI, Jade and the lamp all come from
 * this one state. Sent to the client by its number: add new ones at the end.
 */
public enum MinerState {
    WORKING(MachineStatus.RUNNING),
    /** A pump next to the miner is emptying the layer. */
    PUMPING(MachineStatus.RUNNING),
    RETRACTING(MachineStatus.RUNNING),
    /** All pipes are back, the Retract button is still on. */
    RETRACTED(MachineStatus.OFF),
    /** Everything in reach is mined. */
    DONE(MachineStatus.OFF),
    /** Everything in loaded chunks is mined; the rest follows when its chunks are loaded. */
    DONE_UNLOADED(MachineStatus.OFF),
    NO_POWER(MachineStatus.NO_POWER),
    /** The drill, laser or scanner has no charge (the machine charges it). */
    TOOL_EMPTY(MachineStatus.NO_POWER),
    REDSTONE(MachineStatus.BLOCKED),
    NO_DRILL(MachineStatus.BLOCKED),
    NO_SCANNER(MachineStatus.BLOCKED),
    NO_PIPE(MachineStatus.BLOCKED),
    LASER_MODE(MachineStatus.BLOCKED),
    /** No room for what was mined; goes on by itself when there is. */
    OUTPUT_FULL(MachineStatus.BLOCKED),
    /** No room for the pipes that are pulled up. */
    PIPES_FULL(MachineStatus.BLOCKED),
    /** A claim keeps a pipe that should be pulled up. */
    PIPES_PROTECTED(MachineStatus.BLOCKED),
    /** The shaft itself cannot go round anything: a fluid, a protected block, a block too hard for the drill. */
    SHAFT_FLUID(MachineStatus.BLOCKED),
    SHAFT_PROTECTED(MachineStatus.BLOCKED),
    SHAFT_TOO_HARD(MachineStatus.BLOCKED),
    /** The chunk of the shaft is not loaded. */
    UNLOADED(MachineStatus.BLOCKED),
    /** The machine has no owner it may act for, or its saved work does not fit the world. */
    FAULT(MachineStatus.BLOCKED),
    /** 0.1.11.252: too little power comes in, so it is slower; the title takes the speed in percent, the hint the EU/t it could use. */
    SLOWED(MachineStatus.RUNNING),
    /** 0.1.11.252: the advanced miner looks through the ground before it mines; the title takes the progress in percent. */
    SCANNING(MachineStatus.RUNNING);

    private static final MinerState[] VALUES = values();

    /** What the lamp on the machine shows. */
    public final MachineStatus lamp;

    MinerState(MachineStatus lamp) { this.lamp = lamp; }

    public static MinerState byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : WORKING; }

    /** Wants power now, so mining goes before charging the tools. */
    public boolean mining() {
        return this == WORKING || this == SLOWED || this == SCANNING || this == PUMPING || this == NO_POWER || this == TOOL_EMPTY;
    }

    /** Working at full speed, or done: nothing for the player to fix. */
    public boolean fine() { return this != SLOWED && (lamp == MachineStatus.RUNNING || lamp == MachineStatus.OFF); }

    /** Ticks until the machine looks again: the pump takes one source a tick, a cancelled break event is not asked again at once. */
    public int retryTicks() {
        return switch (this) {
            case WORKING, PUMPING, SLOWED, SCANNING -> 1;
            case NO_POWER, TOOL_EMPTY -> 5;
            case SHAFT_PROTECTED, DONE, DONE_UNLOADED -> 100;
            default -> 10;
        };
    }

    private String key() { return "gui.mio_icif.miner.state." + name().toLowerCase(Locale.ROOT); }

    /** The state in a few words. */
    public String titleKey() { return key(); }

    /** What the player can do, or what happens next. */
    public String hintKey() { return key() + ".hint"; }
}
