// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.wiring.terminal;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Category;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Device;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Group;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Reason;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.474: what the numbers of a snapshot mean: the blocks by kind, the limits that are reached, and what would help. It
 * uses measured values alone: a machine is named in an advice only when one like it works on this network now, with the output
 * or the draw that it has here. Without such a block it gives the missing EU/t and no guess. No world, no window.
 */
public final class GridAnalysis {
    private GridAnalysis() {}

    /** From this share of its limit on, a block is at its limit: rounding and the last tick of a second hide the rest. */
    static final double FULL = 0.97;
    /** A breaker this near to its rated flow opens with the next machine. */
    static final double NEAR = 0.9;
    /** Loss below this share is the price of a cable and no news. */
    static final double LOSSY = 0.05;
    /** An advice never asks for more blocks than this; beyond it the number says "much more". */
    static final int MOST = 9999;
    private static final int LIMITS = 6, ADVICE = 3;

    /** Fills the groups, the missing power, the verdict and the notes of a complete snapshot. {@code found}: what only the engine can see. */
    public static void complete(EnergyNetworkSnapshot s, List<GridNote> found) {
        group(s);
        s.missing = 0;
        for (var r : s.power.values()) if (r.missing()) s.missing += Math.max(0, r.wanted() - r.got());
        s.verdict = null;
        s.verdict = GridVerdict.of(s);
        s.notes.clear();
        s.notes.addAll(found);
        limits(s);
        advise(s);
    }

    private static void group(EnergyNetworkSnapshot s) {
        record Key(Category category, String block) { }
        var groups = new LinkedHashMap<Key, Group>();
        for (Device d : s.devices) {
            if (d.category() == Category.PROTECTION) continue;
            double flow = d.category() == Category.STORAGE ? d.output() : d.flow();
            groups.merge(new Key(d.category(), d.blockId()), new Group(d.category(), d.blockId(), 1, d.flow() > 1e-6 ? 1 : 0, flow, d.rated()),
                (a, b) -> new Group(a.category(), a.blockId(), a.count() + b.count(), a.working() + b.working(), a.flow() + b.flow(), a.rated() + b.rated()));
        }
        s.groups.clear();
        // each category keeps its place on the wire: its largest first, and the small ones together are left to the reader
        for (Category category : Category.values())
            groups.values().stream().filter(g -> g.category() == category)
                .sorted(Comparator.comparingDouble(Group::flow).reversed().thenComparing(Comparator.comparingInt(Group::count).reversed()))
                .limit(EnergyNetworkSnapshot.MAX_GROUPS / 4).forEach(s.groups::add);
    }

    private static void limits(EnergyNetworkSnapshot s) {
        var limits = new ArrayList<GridNote>();
        for (Device d : s.devices) {
            if (!(d.rated() > 0) || d.disabled()) continue;
            if (d.category() == Category.TRANSFORMER && Math.max(d.input(), d.output()) >= FULL * d.rated())
                limits.add(new GridNote(GridNote.Kind.TRANSFORMER_FULL, d.pos(), d.blockId(), 1, Math.max(d.input(), d.output()), d.rated()));
            else if (d.category() == Category.STORAGE && d.output() >= FULL * d.rated())
                limits.add(new GridNote(GridNote.Kind.STORAGE_RATE, d.pos(), d.blockId(), 1, d.output(), d.rated()));
        }
        var turned = new LongOpenHashSet();
        for (var r : s.power.values()) if (r.reason() == Reason.TRANSFORMER_TURNED && turned.add(r.at().asLong()))
            s.notes.add(new GridNote(GridNote.Kind.TURNED, r.at(), "", 1, 0, 0));
        for (var b : s.breakers) if (b.state() == 0 && b.ratedFlow() > 0 && b.flow() >= NEAR * b.ratedFlow())
            limits.add(new GridNote(GridNote.Kind.BREAKER_NEAR, b.pos(), "", 1, b.flow(), b.ratedFlow()));
        limits.sort(Comparator.comparingDouble((GridNote n) -> n.value() / n.limit()).reversed().thenComparing(Comparator.comparingDouble(GridNote::value).reversed()));
        s.notes.addAll(limits.subList(0, Math.min(LIMITS, limits.size())));
    }

    private static void advise(EnergyNetworkSnapshot s) {
        var advice = new ArrayList<GridNote>();
        var verdict = GridVerdict.of(s);
        double margin = s.margin();
        boolean lacks = verdict.kind() == GridVerdict.Kind.SHORT || verdict.kind() == GridVerdict.Kind.HELD;
        if (lacks && verdict.reason() == Reason.TRANSFORMER_FULL) advice.add(more(s, GridNote.Kind.ADD_TRANSFORMERS, verdict, s.missing));
        else if (lacks && verdict.reason() == Reason.STORAGE_RATE) advice.add(more(s, GridNote.Kind.ADD_STORES, verdict, s.missing));
        else if (verdict.kind() == GridVerdict.Kind.SHORT) advice.add(generators(s, s.missing));
        if (!lacks && verdict.kind() == GridVerdict.Kind.DRAINING && margin < 0) {
            advice.add(new GridNote(GridNote.Kind.LIVES_ON_STORAGE, BlockPos.ZERO, "", 0, -margin, verdict.seconds()));
            advice.add(generators(s, -margin));
        }
        // the last hours are only asked about a network that has a storage and lives with it
        double deepest = s.hours.count >= 30 && s.capacity > 0 ? s.hours.deepest() : 0;
        if (deepest > 0.9 * s.capacity) advice.add(new GridNote(GridNote.Kind.STORE_MORE, BlockPos.ZERO, "", 0, deepest, s.capacity));
        if (s.lossShare() >= LOSSY && s.lost >= 1) advice.add(new GridNote(GridNote.Kind.LESS_LOSS, BlockPos.ZERO, "", 0, s.lost, s.lossShare()));
        if (advice.isEmpty() && !verdict.bad() && margin > 0) {
            var user = first(s, Category.CONSUMER);
            int fits = user == null ? 0 : count(margin / user.each());
            if (fits > 0) advice.add(new GridNote(GridNote.Kind.ROOM, BlockPos.ZERO, user.blockId(), fits, margin, user.each()));
        }
        s.notes.addAll(advice.subList(0, Math.min(ADVICE, advice.size())));
    }

    /** How many more of the block at the limit would carry {@code missing}. */
    private static GridNote more(EnergyNetworkSnapshot s, GridNote.Kind kind, GridVerdict verdict, double missing) {
        Device full = null;
        var category = kind == GridNote.Kind.ADD_STORES ? Category.STORAGE : Category.TRANSFORMER;
        for (Device d : s.devices) if (d.category() == category && d.pos().equals(verdict.at())) full = d;
        return full == null || !(full.rated() > 0) ? new GridNote(kind, verdict.at() == null ? BlockPos.ZERO : verdict.at(), "", 1, missing, 0)
            : new GridNote(kind, full.pos(), full.blockId(), Math.max(1, (int) Math.min(MOST, Math.ceil(missing / full.rated()))), missing, full.rated());
    }

    /** More of the kind that gives most here now; without one that gives anything, the number alone. */
    private static GridNote generators(EnergyNetworkSnapshot s, double missing) {
        var best = first(s, Category.GENERATOR);
        return best == null ? new GridNote(GridNote.Kind.ADD_GENERATORS, BlockPos.ZERO, "", 0, missing, 0)
            : new GridNote(GridNote.Kind.ADD_GENERATORS, BlockPos.ZERO, best.blockId(), (int) Math.min(MOST, Math.ceil(missing / best.each() - 1e-6)), missing, best.each());
    }

    private static int count(double fits) { return fits >= MOST ? MOST : (int) Math.floor(fits + 1e-6); }

    private static @Nullable Group first(EnergyNetworkSnapshot s, Category category) {
        for (Group g : s.groups) if (g.category() == category && g.each() > 0.01) return g;
        return null;
    }
}
