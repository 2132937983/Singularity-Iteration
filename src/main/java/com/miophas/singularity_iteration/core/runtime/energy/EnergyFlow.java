// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.runtime.machine.RunMeter;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;

/**
 * 0.1.11.455: what went through the store of a source: the EU it made, the EU the grid took from it and the EU the grid put into it.
 * Only sources and storage blocks have one. Its numbers are means of the last full second.
 */
public final class EnergyFlow {
    final RunMeter made = new RunMeter(), out = new RunMeter(), in = new RunMeter();

    void made(long now, double eu, long rated) {
        made.energy(now, eu);
        if (rated > 0) made.work(now, eu / rated);
    }

    /** The grid changed the store by {@code eu}: above 0 it put energy in. */
    void moved(long now, double eu) {
        if (eu > 0) in.energy(now, eu);
        else if (eu < 0) out.energy(now, -eu);
    }

    public double made(long now) { return made.mean(now); }
    public double out(long now) { return out.mean(now); }
    public double in(long now) { return in.mean(now); }
    private double able;

    /** What the source could make now: what it makes, or, while its full store holds it back, what it last made. */
    public double able(long now, boolean held) {
        double eu = made(now);
        if (!held || eu > able) able = eu;
        return held ? able : eu;
    }

    /** EU made since the chunk was loaded. */
    public double total() { return made.total(); }

    /** The report of a source of {@code rated} EU/t whose fuel lasts {@code seconds} more at the present output (-1: no fuel, no end). */
    public RunReport maker(long now, double rated, double seconds) {
        double eu = made(now), load = rated > 0 ? eu / rated : 0;
        return new RunReport(RunReport.Kind.MAKES, rated, eu, load, -1, seconds, 0, 0, -1, 0, 0, total(), out(now), made.history(now));
    }

    /** The report of a store: what goes in and out, and how long until it is full or empty at that rate. */
    public RunReport store(long now, double rated, double stored, double capacity) {
        double got = in(now), gave = out(now), net = got - gave;
        double seconds = net > 0.5 ? (capacity - stored) / net / 20 : net < -0.5 ? stored / -net / 20 : -1;
        return new RunReport(RunReport.Kind.STORES, rated, got, rated > 0 ? Math.max(got, gave) / rated : 0, capacity > 0 ? Math.min(1, stored / capacity) : 0,
            seconds, 0, 0, -1, 0, 0, in.total(), gave, new byte[0]);
    }
}
