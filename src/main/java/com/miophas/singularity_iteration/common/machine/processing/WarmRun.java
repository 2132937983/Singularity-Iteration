// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.machine.Momentum;
import com.miophas.singularity_iteration.core.runtime.machine.RunMeter;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;

/**
 * 0.1.11.455 (PROJECT DYNAMO): what running on gives a machine that works with heat and takes no EU (the blast furnaces, the
 * fermenter): the {@link Momentum} of the electric machines, paid out in whole steps of its own progress. A stop costs nothing
 * but the extra; the fluid and the heat of a tick stay the same, so an operation also takes less of them.
 */
public final class WarmRun {
    private final Momentum momentum = new Momentum();
    private final RunMeter meter = new RunMeter();
    private double spare;

    /** The progress of one tick of work at game time {@code now}, {@code work} when cold. */
    public int step(long now, int work) {
        momentum.work(now, 1);
        meter.work(now, 1);
        spare += work * momentum.bonus(now);
        int more = (int) spare;
        spare -= more;
        return work + more;
    }

    /** How much running on adds now: 0 for a cold machine. */
    public double bonus(long now) { return momentum.bonus(now); }

    /** One operation is done. */
    public void finished() { meter.operations(1); }

    /**
     * What it does now; {@code work}: the progress of a cold tick, 0 while it stands. It has no EU in it ({@code rated} 0).
     */
    public RunReport report(long now, double progress, double needed, double work) {
        double bonus = momentum.bonus(now), perTick = needed > 0 ? work * (1 + bonus) / needed : 0, share = needed > 0 ? progress / needed : 0;
        return RunReport.user(0, 0, work > 0 ? 1 : 0, share, perTick, momentum.at(now), bonus, meter, now);
    }

    public void state(StateIO s) {
        double value = s.opt("run_momentum", momentum.value(), 0.0);
        long at = s.opt("run_momentum_time", momentum.value() == 0 ? 0 : momentum.time(), 0L);
        long operations = s.opt("run_operations", meter.operations(), 0L);
        if (!s.loading()) return;
        momentum.restore(value, at);
        meter.restore(operations, 0);
        spare = 0;
    }
}
