// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.machine;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the meter of one machine: the energy that really went through it. Everything that shows a power
 * (window, Jade, terminal, sound) reads it here, so nobody works out a power of its own. Means are over the last full second;
 * a machine that stands costs nothing, the gap is filled in when somebody asks.
 */
public final class RunMeter {
    /** Ticks of one mean, and how many of them the history holds (two minutes). */
    public static final int WINDOW = 20, HISTORY = 120;
    /** History steps for a full load of 1; at most 2.55. */
    public static final int STEPS = 100;

    private long start = Long.MIN_VALUE;
    private double energy, share;
    private int working;
    private double meanEnergy, meanShare;
    private byte[] history;
    private int next;
    private long operations;
    private double total;

    /** {@code eu} went through the machine at {@code now}. */
    public void energy(long now, double eu) {
        roll(now);
        energy += eu;
        total += eu;
    }

    /** A tick of work at {@code load} (1 = the rated work). */
    public void work(long now, double load) {
        roll(now);
        share += load;
        working++;
    }

    public void operations(long count) { if (count > 0) operations += count; }

    private void roll(long now) {
        if (start == Long.MIN_VALUE || now < start) { start = now; return; }
        long passed = (now - start) / WINDOW;
        if (passed <= 0) return;
        close(energy / WINDOW, share / WINDOW);
        energy = share = 0;
        working = 0;
        long idle = Math.min(passed - 1, HISTORY);
        for (long i = 0; i < idle; i++) close(0, 0);
        start += passed * WINDOW;
    }

    private void close(double e, double s) {
        meanEnergy = e;
        meanShare = s;
        if (history == null) {
            if (s == 0) return;
            history = new byte[HISTORY];
        }
        history[next] = (byte) Math.clamp(Math.round(s * STEPS), 0, 255);
        next = (next + 1) % HISTORY;
    }

    /** EU a tick, the mean of the last full second; in the first second of a run the mean since it began. */
    public double power(long now) { roll(now); return meanShare == 0 && working > 0 ? energy / (now - start + 1) : meanEnergy; }

    /** EU a tick, the mean of the last full second, for a flow without a load. */
    public double mean(long now) { roll(now); return meanEnergy; }

    /** The load (1 = rated), the mean of the same time. */
    public double load(long now) { roll(now); return meanShare == 0 && working > 0 ? share / (now - start + 1) : meanShare; }

    /** The load of the last {@link #HISTORY} seconds, the oldest first, in {@link #STEPS} (unsigned); empty when it never ran. */
    public byte[] history(long now) {
        roll(now);
        if (history == null) return new byte[0];
        byte[] out = new byte[HISTORY];
        for (int i = 0; i < HISTORY; i++) out[i] = history[(next + i) % HISTORY];
        return out;
    }

    /** Operations finished and EU used since the machine was placed. */
    public long operations() { return operations; }
    public double total() { return total; }

    public void restore(long operations, double total) {
        this.operations = Math.max(0, operations);
        this.total = Double.isFinite(total) ? Math.max(0, total) : 0;
    }
}
