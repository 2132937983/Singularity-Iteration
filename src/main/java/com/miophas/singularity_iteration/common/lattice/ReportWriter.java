// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.common.energy.ProblemWords;
import com.miophas.singularity_iteration.common.lattice.LatticeReading.Act;
import com.miophas.singularity_iteration.common.lattice.LatticeReading.Finding;
import com.miophas.singularity_iteration.common.lattice.LatticeReading.Forecast;
import com.miophas.singularity_iteration.common.lattice.LatticeReading.Row;
import com.miophas.singularity_iteration.common.lattice.LatticeReading.Sign;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeMotion;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.482: what a block writes into while it is read. It keeps to the limits that {@link LatticeReport} names, and makes the {@link LatticeReading} of it. */
final class ReportWriter implements LatticeReport {
    private final BlockPos at;
    private final boolean deep;
    private @Nullable Component name;
    private @Nullable MachineStatus status;
    private Component words = Component.empty();
    private float progress = -1, left = -1;
    private final List<Row> rows = new ArrayList<>();
    private final List<Finding> findings = new ArrayList<>();
    private final List<LatticeRelation> relations = new ArrayList<>();
    private final List<LatticeZone> zones = new ArrayList<>();
    private final List<LatticeMotion> motions = new ArrayList<>();
    private final List<Sign> signs = new ArrayList<>();
    private final List<Forecast> forecasts = new ArrayList<>();
    private final List<Act> acts = new ArrayList<>();
    private final Map<String, Supplier<Component>> runs = new HashMap<>();

    ReportWriter(BlockPos at, boolean deep) {
        this.at = at.immutable();
        this.deep = deep;
    }

    private static float share(double v) { return Double.isNaN(v) || v < 0 ? -1 : (float) Math.min(1, v); }
    private static float seconds(double v) { return Double.isNaN(v) || Double.isInfinite(v) || v < 0 ? -1 : (float) Math.min(v, 3.6e7); }
    private static <T> void add(List<T> to, T what, int most) { if (to.size() < most) to.add(what); }

    @Override public boolean inDepth() { return deep; }
    @Override public LatticeReport name(Component name) { this.name = Objects.requireNonNull(name); return this; }
    @Override public LatticeReport status(MachineStatus status, Component words) {
        this.status = Objects.requireNonNull(status);
        this.words = Objects.requireNonNull(words);
        return this;
    }
    @Override public LatticeReport progress(double share, double secondsLeft) { progress = share(share); left = seconds(secondsLeft); return this; }

    @Override public LatticeReport row(Component label, Component value, double share) {
        var row = new Row(Objects.requireNonNull(label), Objects.requireNonNull(value), share(share));
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).label().equals(label)) { rows.set(i, row); return this; }      // a later word replaces an earlier one
        add(rows, row, LatticeReading.ROWS);
        return this;
    }

    @Override public LatticeReport finding(Certainty certainty, MachineProblem problem) {
        return finding(certainty, problem.severity(), ProblemWords.line(problem), ProblemWords.hint(problem.cause()), problem.place());
    }
    @Override public LatticeReport finding(Certainty certainty, Severity severity, Component what, Component advice, @Nullable BlockPos where) {
        findings.add(new Finding(Objects.requireNonNull(certainty), Objects.requireNonNull(severity), Objects.requireNonNull(what), Objects.requireNonNull(advice), where == null ? null : where.immutable()));
        return this;
    }

    @Override public LatticeReport relation(LatticeRelation relation) { add(relations, Objects.requireNonNull(relation), LatticeReading.RELATIONS); return this; }
    @Override public LatticeReport zone(@Nullable LatticeZone zone) { if (zone != null) add(zones, zone, LatticeReading.ZONES); return this; }
    @Override public LatticeReport motion(LatticeMotion motion) { add(motions, Objects.requireNonNull(motion), LatticeReading.MOTIONS); return this; }
    @Override public LatticeReport forecast(Component what, double seconds) { if (seconds(seconds) >= 0) add(forecasts, new Forecast(Objects.requireNonNull(what), seconds(seconds)), LatticeReading.FORECASTS); return this; }
    @Override public LatticeReport mark(AABB box, Component label, @Nullable Severity severity) { add(signs, new Sign(Objects.requireNonNull(box), Objects.requireNonNull(label), severity), LatticeReading.SIGNS); return this; }

    @Override public LatticeReport action(String id, Component label, boolean confirm, Supplier<Component> run) {
        if (!deep || acts.size() >= LatticeReading.ACTS || id.length() > 64 || runs.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(run)) != null) return this;
        acts.add(new Act(id, Objects.requireNonNull(label), confirm));
        return this;
    }

    @Nullable Supplier<Component> run(String id) { return runs.get(id); }

    /** may: he may change this block; else nothing is offered. */
    LatticeReading done(Component blockName, LatticeCategory category, boolean may) {
        var sorted = new ArrayList<>(findings);
        sorted.sort(Comparator.comparing(Finding::severity));      // the sort is stable: what came first stays before its causes
        if (sorted.size() > LatticeReading.FINDINGS) sorted.subList(LatticeReading.FINDINGS, sorted.size()).clear();
        if (!deep && sorted.size() > 1) sorted.subList(1, sorted.size()).clear();
        return new LatticeReading(at, name == null ? blockName : name, category, status, words, progress, left, List.copyOf(rows), List.copyOf(sorted), List.copyOf(relations), List.copyOf(zones),
            List.copyOf(motions), List.copyOf(signs), List.copyOf(forecasts), may ? List.copyOf(acts) : List.of(), deep);
    }
}
