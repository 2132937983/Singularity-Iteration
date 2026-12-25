// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.110 (processing overhaul M3): why a processing machine runs or stands, for the instrument screens (synced as a
 * number through the menu data; the screen shows a line per code).
 */
public final class ProcessStatus {
    private ProcessStatus() {}

    public static final int RUNNING = 0, NO_INPUT = 1, NO_RECIPE = 2, OUTPUT_FULL = 3, NO_POWER = 4, REDSTONE_OFF = 5;
    /** 0.1.11.112: the advanced compressor's accumulator is building up the pressure of the next stroke. */
    public static final int CHARGING = 6;
    /** 0.1.11.113: a furnace is heating up to the temperature the item needs. */
    public static final int HEATING = 7;
    /** 0.1.11.114: the ore washer has no water to run on. */
    public static final int NO_WATER = 8;
    /** 0.1.11.115: the block cutter has no blade, or one too soft for the material. */
    public static final int NO_BLADE = 9;
    /** 0.1.11.446: the other causes of a stop have one code each, this plus {@link MachineProblem.Cause#ordinal()}. */
    private static final int CAUSE = 100;
    private static final MachineProblem.Cause[] CAUSES = MachineProblem.Cause.values();

    /** The code of the most urgent problem; {@link #RUNNING} without one. */
    public static int of(List<MachineProblem> problems) {
        return problems.isEmpty() ? RUNNING : of(problems.get(0).cause());
    }

    public static int of(MachineProblem.Cause cause) {
        return switch (cause) {
            case NO_INPUT -> NO_INPUT;
            case NO_RECIPE -> NO_RECIPE;
            case OUTPUT_FULL -> OUTPUT_FULL;
            case NO_POWER -> NO_POWER;
            default -> CAUSE + cause.ordinal();
        };
    }

    /** Which switch stopped a machine that may not work now: the energy terminal or the redstone signal. */
    public static int stopped(AbstractEnergyBlockEntity machine) {
        return machine.isRemotelyDisabled() ? of(MachineProblem.Cause.REMOTE_OFF) : REDSTONE_OFF;
    }

    /** The cause a code stands for, or null while the machine runs. */
    public static @Nullable MachineProblem.Cause cause(int code) {
        return switch (code) {
            case RUNNING -> null;
            case NO_INPUT -> MachineProblem.Cause.NO_INPUT;
            case NO_RECIPE -> MachineProblem.Cause.NO_RECIPE;
            case OUTPUT_FULL -> MachineProblem.Cause.OUTPUT_FULL;
            case NO_POWER -> MachineProblem.Cause.NO_POWER;
            case REDSTONE_OFF -> MachineProblem.Cause.REDSTONE_STOP;
            case CHARGING -> MachineProblem.Cause.CHARGING;
            case HEATING -> MachineProblem.Cause.WARMING;
            case NO_WATER -> MachineProblem.Cause.NO_FLUID;
            case NO_BLADE -> MachineProblem.Cause.NO_PART;
            default -> code >= CAUSE && code - CAUSE < CAUSES.length ? CAUSES[code - CAUSE] : null;
        };
    }

    /** True for a code the screen shows as a stop (red), not a wait. */
    public static boolean isFault(int code) {
        MachineProblem.Cause cause = cause(code);
        return cause != null && (cause.severity == MachineProblem.Severity.FAULT || cause.severity == MachineProblem.Severity.OFF) || code == NO_WATER;
    }
}
