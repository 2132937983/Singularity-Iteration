// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerTrace;
import com.miophas.singularity_iteration.common.energy.PowerWords;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeProbe;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: what every machine of the mod says in the lattice. Nothing is worked out here: the numbers are those of its {@link RunReport}, the reasons those of {@link MachineDiagnosis},
 * the way of the power that of {@link PowerTrace}. Thus the lattice, the window, Jade and the terminal say the same.
 */
final class MachineProbe implements LatticeProbe<StatefulBlockEntity> {
    private static final String K = "lattice.mio_icif.", RUN = "gui.mio_icif.run.";

    static Component text(String key, Object... with) { return Component.translatable(K + key, with); }

    @Override public @Nullable MachineStatus lamp(StatefulBlockEntity block) { return block instanceof AbstractEnergyBlockEntity m ? m.clientMachineStatus() : null; }

    @Override public void read(StatefulBlockEntity be, LatticeReport report, ServerPlayer viewer) {
        ServerLevel level = viewer.serverLevel();
        BlockPos at = be.getBlockPos();
        var answer = MachineDiagnosis.of(level, at);
        var vitals = new MachineVitals();
        be.readVitals(vitals);
        MachineStatus status = be instanceof AbstractEnergyBlockEntity m ? m.machineStatus() : vitals.status();
        if (status != null) report.status(status, text("state." + status.name().toLowerCase(Locale.ROOT)));
        if (vitals.product() != null && vitals.piece() != null)
            report.row(text("row.task"), Component.empty().append(vitals.piece().getDescription()).append(" → ").append(vitals.product().getDescription()));
        if (answer != null && answer.run() != null) numbers(answer.run(), report);
        store(be, report);
        if (answer == null) return;
        PowerDiagnosis.Result power = answer.power() != null && answer.power().missing() ? answer.power() : null;
        boolean told = false;
        for (MachineProblem p : answer.problems()) {
            if (p.cause() == Cause.NO_POWER && power != null) { supply(power, Severity.FAULT, at, report); told = true; }
            else report.finding(Certainty.CONFIRMED, p);
        }
        if (power != null && !told && !answer.has(Cause.REMOTE_OFF)) supply(power, Severity.WAIT, at, report);
        if (!report.inDepth()) return;
        if (LatticeAccess.traces(viewer) && takes(be)) trace(level, at, answer.power(), report);
        if (be instanceof ILoadPriority load && takes(be)) {
            report.row(Component.translatable("setting.mio_icif.priority"), priority(load));
            report.action("priority", text("act.priority", Component.translatable("gui.mio_icif.grid_panel.priority." + load.loadPriority().next().ordinal())), false, () -> {
                load.setLoadPriority(load.loadPriority().next());
                return text("act.did.priority", priority(load));
            });
        }
        if (be instanceof IRemoteSwitchable remote) {
            boolean off = remote.isRemotelyDisabled();
            report.action("switch", text(off ? "act.on" : "act.off"), !off, () -> {
                remote.setRemotelyDisabled(!off);
                return text(off ? "act.did.on" : "act.did.off");
            });
        }
    }

    private static Component priority(ILoadPriority load) { return Component.translatable("gui.mio_icif.grid_panel.priority." + load.loadPriority().ordinal()); }

    private static boolean takes(StatefulBlockEntity be) { return be instanceof AbstractEnergyBlockEntity m && !m.isPowerSource() && !(be instanceof AbstractGeneratorBlockEntity); }

    private static Component label(String key) { return Component.translatable(RUN + key); }
    private static Component of(double now, double most) { return Component.translatable(RUN + "power", PowerWords.eu(now), PowerWords.eu(most)); }
    private static Component rate(double eu) { return Component.literal(PowerWords.eu(eu) + " EU/t"); }

    private static void numbers(RunReport run, LatticeReport report) {
        switch (run.kind()) {
            case USES -> {
                if (run.progress() >= 0) report.progress(run.progress(), run.secondsLeft());
                report.row(label("input"), of(run.power(), run.rated()), run.rated() > 0 ? run.power() / run.rated() : -1);
                if (run.perOperation() > 0) report.row(label("per_operation"), Component.literal(Quantity.compact(run.perOperation()) + " EU"));
                if (run.perMinute() > 0) report.row(label("per_minute"), Component.literal(Quantity.exact(run.perMinute(), run.perMinute() < 100 ? 1 : 0)));
            }
            case MAKES -> {
                report.row(label("made"), of(run.power(), run.rated()), run.rated() > 0 ? run.power() / run.rated() : -1);
                report.row(label("delivered"), rate(run.delivered()));
                if (run.secondsLeft() >= 0) report.forecast(text("forecast.fuel"), run.secondsLeft());
            }
            case STORES -> {
                report.row(label("input"), rate(run.power()));
                report.row(label("delivered"), of(run.delivered(), run.rated()), run.rated() > 0 ? run.delivered() / run.rated() : -1);
                if (run.secondsLeft() >= 0) report.forecast(text(run.power() >= run.delivered() ? "forecast.full" : "forecast.empty"), run.secondsLeft());
            }
        }
    }

    private static void store(StatefulBlockEntity be, LatticeReport report) {
        if (!(be instanceof AbstractEnergyBlockEntity m)) return;
        long most = m.getEnergyStorage().getCapacity(), has = m.getEnergyStorage().getAmount();
        if (most > 0) report.row(label("fill"), Component.literal(Quantity.of(has, most, "EU")), (double) has / most);
    }

    /** What is short, as it was measured, and then why: two statements that are not equally sure. */
    private static void supply(PowerDiagnosis.Result power, Severity severity, BlockPos at, LatticeReport report) {
        Component hint = PowerWords.hint(power);
        boolean self = switch (power.reason()) { case SHORT, NOT_CONNECTED, LEFT_OUT, NO_SOURCE -> true; default -> false; };
        if (!self && power.wanted() > 0)
            report.finding(Certainty.CONFIRMED, severity, text("power.short", PowerWords.eu(power.got()), PowerWords.eu(power.wanted())), Component.empty(), null);
        report.finding(PowerTrace.certainty(power.reason()), severity, self ? PowerWords.line(power) : PowerWords.headline(power), hint == null ? Component.empty() : hint, power.at().equals(at) ? null : power.at());
    }

    private static void trace(ServerLevel level, BlockPos at, @Nullable PowerDiagnosis.Result power, LatticeReport report) {
        var trace = PowerTrace.of(level, at, power);
        trace.way().forEach(report::relation);
        var run = trace.run();
        if (run != null && run.loads() > 1)
            report.row(text("row.line"), run.supplied() ? text("line.fine", run.loads()) : text("line.short", run.loads(), PowerWords.eu(run.unmet())));
        if (trace.narrow() != null) report.finding(Certainty.POSSIBLE, Severity.NOTE, text("power.near", Quantity.percent(trace.load())), text("power.near.hint"), trace.narrow());
        if (trace.starved().isEmpty()) return;
        report.finding(Certainty.CONFIRMED, Severity.NOTE, text("power.also", trace.starved().size()), Component.empty(), null);
        for (BlockPos p : trace.starved()) report.mark(new AABB(p), Component.empty(), Severity.FAULT);
    }

    /** Transformers and substations: they pass power on and have no work of their own. */
    static final class Passing implements LatticeProbe<StatefulBlockEntity> {
        @Override public void read(StatefulBlockEntity be, LatticeReport report, ServerPlayer viewer) {
            ServerLevel level = viewer.serverLevel();
            BlockPos at = be.getBlockPos();
            var engine = IndependentSiEnergy.current(level.getServer());
            var limits = engine == null ? null : engine.limits(level, at);
            var stats = engine == null ? null : engine.nodeStats(level, at);
            double passes = stats == null ? 0 : Math.max(stats.energyIn(), stats.energyOut());
            report.status(passes > 0 ? MachineStatus.RUNNING : MachineStatus.OFF, text(passes > 0 ? "state.passes" : "state.idle"));
            if (limits == null || limits.send() <= 0) return;
            report.row(text("row.passes"), of(passes, limits.send()), passes / limits.send());
            boolean full = passes >= 0.97 * limits.send();
            if (!report.inDepth()) { if (full) report.finding(Certainty.CONFIRMED, Severity.NOTE, text("power.full"), Component.empty(), null); return; }
            if (!LatticeAccess.traces(viewer)) return;
            PowerTrace.of(level, at, null).way().forEach(report::relation);
            var waiting = full ? PowerTrace.waiting(level, at) : List.<BlockPos>of();
            if (!waiting.isEmpty()) report.finding(Certainty.INFERRED, Severity.FAULT, text("power.waiting", waiting.size()), text("power.near.hint"), null);
            else if (full) report.finding(Certainty.CONFIRMED, Severity.NOTE, text("power.full"), Component.empty(), null);
            for (BlockPos p : waiting) report.mark(new AABB(p), Component.empty(), Severity.FAULT);
        }
    }
}
