package sitest.lab;

import com.miophas.singularity_iteration.core.runtime.machine.Momentum;
import com.miophas.singularity_iteration.core.runtime.machine.PowerDraw;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.core.runtime.upgrade.StandardProcessingTiming;
import java.util.Map;

/**
 * A processing machine of the lab. The new rules are the game's own classes ({@link PowerDraw}, {@link Momentum},
 * {@link StandardProcessingTiming}); the old ones (0.1.11.454) are written out here: a tick without its full EU does nothing,
 * a cold machine pays without progress until it is warm, an overclocker costs 1.6 times the power.
 */
final class LabMachine extends LabGrid.Node {
    /** One operation: what goes in, what comes out, its ticks and EU/t without upgrades. */
    record Job(Map<String, Double> in, Map<String, Double> out, int ticks, long eu) { }
    /** @param warmUp ticks at full power without progress before a cold machine works (the old rules), or 0
     *  @param bonus what running on adds at most (the new rules) */
    record Spec(String name, long buffer, long maxInput, int warmUp, double bonus, Job... jobs) { }

    static final double OLD_POWER = 1.6;

    private final Spec spec;
    private final boolean now;
    private final int overclockers;
    private final PowerDraw draw = new PowerDraw();
    private final Momentum momentum = new Momentum();
    private Job job;
    private StandardProcessingTiming timing;
    private double progress, warm;
    private int batch;
    double used, worked, operations;
    /** Ticks with something to do that got less than their full EU, and ticks with nothing to do. */
    long starved, idle;

    LabMachine(Spec spec, boolean now, int overclockers) {
        super(spec.name, spec.buffer + overclockers * (MachineUpgradeStats.OVERCLOCKER_ENERGY_BONUS + 2_000L), spec.maxInput, spec.maxInput);
        this.spec = spec; this.now = now; this.overclockers = overclockers;
    }

    static StandardProcessingTiming timing(int ticks, long eu, int overclockers, double power) {
        // past one tick an operation costs what it did at one tick (0.1.11.287)
        int paid = overclockers;
        while (paid > 0 && ticks * Math.pow(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER, paid) < 1) paid--;
        double time = Math.pow(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER, overclockers);
        double perOperation = ticks * eu * Math.pow(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER * power, paid);
        var t = StandardProcessingTiming.calculate(ticks, eu, time, 1);
        return new StandardProcessingTiming(t.ticks(), t.operations(), Math.max(1, Math.round(perOperation * t.operations() / t.ticks())));
    }

    void tick(long tick, Map<String, Double> stock) {
        if (job == null) take(stock);
        if (job == null) {
            idle++;
            draw.rest();
            warm = Math.max(0, warm - warm / 600);
            return;
        }
        long need = timing.energyPerTick();
        if (now) {
            long paid = draw.pay((long) stored, need, capacity);
            stored -= paid; used += paid;
            double share = paid / (double) need;
            if (share < 1) starved++;
            if (share <= 0) return;
            if (spec.bonus > 0) momentum.work(tick, share);
            progress += share * (1 + spec.bonus * momentum.at(tick));
            worked += share;
        } else {
            if (stored < need) { starved++; return; }
            stored -= need; used += need;
            if (warm < spec.warmUp) { warm++; return; }
            progress++; worked++;
        }
        while (job != null && progress >= timing.ticks()) {
            progress -= timing.ticks();
            operations += batch;
            for (var e : job.out.entrySet()) stock.merge(e.getKey(), e.getValue() * batch, Double::sum);
            job = null;
            take(stock);
        }
        if (job == null) progress = 0;
    }

    private void take(Map<String, Double> stock) {
        for (var next : spec.jobs) {
            timing = timing(next.ticks, next.eu, overclockers, now ? MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER : OLD_POWER);
            int n = timing.operations();
            for (var e : next.in.entrySet()) n = (int) Math.min(n, Math.floor(stock.getOrDefault(e.getKey(), 0.0) / e.getValue() + 1e-9));
            if (n <= 0) continue;
            batch = n;
            // a batch that is not full pays for what it does
            if (n < timing.operations()) timing = new StandardProcessingTiming(timing.ticks(), n, Math.max(1, timing.energyPerTick() * n / timing.operations()));
            for (var e : next.in.entrySet()) stock.merge(e.getKey(), -e.getValue() * n, Double::sum);
            job = next;
            return;
        }
    }

    double momentum(long tick) { return now ? momentum.at(tick) : 0; }
}
