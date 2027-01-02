// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeMotion;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** 0.1.11.482: what a block may write, and what becomes of it. */
class LatticeReportTest {
    private static final BlockPos AT = new BlockPos(-1_200_003, 70, 9);
    private static Component t(String s) { return Component.literal(s); }
    private static LatticeReading done(ReportWriter w) { return w.done(t("block"), LatticeCategory.PRODUCTION, true); }

    @Test
    void whatIsNotWrittenIsNotShown() {
        var r = done(new ReportWriter(AT, true));
        assertEquals("block", r.name().getString());
        assertNull(r.status());
        assertEquals(-1, r.progress());
        assertTrue(r.rows().isEmpty() && r.findings().isEmpty() && r.relations().isEmpty() && r.acts().isEmpty());
        assertFalse(r.stands());
    }

    @Test
    void aLaterRowReplacesAnEarlierOneWithTheSameLabel() {
        var w = new ReportWriter(AT, true);
        w.row(t("Input"), t("1")).row(t("Output"), t("2")).row(t("Input"), t("3"), .5);
        var rows = done(w).rows();
        assertEquals(List.of("3", "2"), rows.stream().map(x -> x.value().getString()).toList());
        assertEquals(.5F, rows.getFirst().share());
    }

    @Test
    void nothingGrowsWithoutEnd() {
        var w = new ReportWriter(AT, true);
        for (int i = 0; i < 500; i++) {
            w.row(t("row " + i), t("x"));
            w.finding(Certainty.POSSIBLE, Severity.NOTE, t("f" + i), Component.empty(), null);
            w.relation(LatticeRelation.of(LatticeRelation.Kind.FEEDS, LatticeRelation.Medium.ITEMS, AT.above(i)));
            w.zone(new LatticeZone("z" + i, t("z"), new BoundingBox(AT), ZoneState.WHOLE, 1, true));
            w.motion(new LatticeMotion(t("m"), new AABB(AT), new AABB(AT), 1));
            w.mark(new AABB(AT), t("s"), null);
            w.forecast(t("c" + i), i);
            w.action("a" + i, t("a"), false, Component::empty);
        }
        var r = done(w);
        assertEquals(LatticeReading.ROWS, r.rows().size());
        assertEquals(LatticeReading.FINDINGS, r.findings().size());
        assertEquals(LatticeReading.RELATIONS, r.relations().size());
        assertEquals(LatticeReading.ZONES, r.zones().size());
        assertEquals(LatticeReading.MOTIONS, r.motions().size());
        assertEquals(LatticeReading.SIGNS, r.signs().size());
        assertEquals(LatticeReading.FORECASTS, r.forecasts().size());
        assertEquals(LatticeReading.ACTS, r.acts().size());
        assertNull(w.run("a400"), "what was not offered cannot be done");
    }

    /** What keeps a machine from working is never pushed out by what is only worth a word. */
    @Test
    void theWorstComesFirstAndTheCauseStaysBehindIt() {
        var w = new ReportWriter(AT, true);
        for (int i = 0; i < 20; i++) w.finding(Certainty.POSSIBLE, Severity.NOTE, t("note"), Component.empty(), null);
        w.finding(Certainty.CONFIRMED, Severity.FAULT, t("gets 10 of 50"), Component.empty(), null);
        w.finding(Certainty.INFERRED, Severity.FAULT, t("the transformer is full"), t("add one"), AT.north());
        var r = done(w);
        assertEquals("gets 10 of 50", r.findings().get(0).what().getString());
        assertEquals("the transformer is full", r.findings().get(1).what().getString());
        assertTrue(r.stands());
        assertEquals("gets 10 of 50", r.fault().what().getString());
    }

    @Test
    void aGlanceIsShortAndOffersNothing() {
        var w = new ReportWriter(AT, false);
        w.finding(Certainty.CONFIRMED, Severity.NOTE, t("a"), Component.empty(), null).finding(Certainty.CONFIRMED, Severity.FAULT, t("b"), Component.empty(), null);
        w.action("x", t("x"), false, Component::empty);
        var r = done(w);
        assertFalse(r.deep());
        assertEquals(1, r.findings().size());
        assertEquals("b", r.findings().getFirst().what().getString());
        assertTrue(r.acts().isEmpty());
        assertNull(w.run("x"));
    }

    @Test
    void whoMayNotChangeItIsOfferedNothing() {
        var w = new ReportWriter(AT, true);
        w.action("x", t("x"), true, Component::empty);
        assertTrue(w.done(t("b"), LatticeCategory.OTHER, false).acts().isEmpty());
        assertEquals(1, done(w).acts().size());
    }

    @Test
    void numbersThatAreNoneAreNotShown() {
        var w = new ReportWriter(AT, true);
        w.progress(Double.NaN, Double.POSITIVE_INFINITY).row(t("a"), t("b"), Double.NaN).row(t("c"), t("d"), 7).forecast(t("e"), Double.NaN).forecast(t("f"), -1);
        var r = done(w);
        assertEquals(-1, r.progress());
        assertEquals(-1, r.left());
        assertEquals(-1, r.rows().get(0).share());
        assertEquals(1, r.rows().get(1).share());
        assertTrue(r.forecasts().isEmpty());
    }

    /** Two reports that say the same are equal: then nothing is sent. */
    @Test
    void theSameAgainIsNoNews() {
        List<LatticeReading> both = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            var w = new ReportWriter(AT, true);
            w.status(MachineStatus.RUNNING, t("works")).progress(.25, 12).row(t("a"), t("b"), .5).finding(Certainty.UNKNOWN, Severity.WAIT, t("c"), t("d"), AT.east());
            w.relation(new LatticeRelation(LatticeRelation.Kind.FED_BY, LatticeRelation.Medium.ENERGY, AT.west(9), Component.empty(), .5, false, List.of(AT.west(), AT.west(4).above(2))));
            w.zone(new LatticeZone("hall/0", t("Hall"), new BoundingBox(AT), ZoneState.BUILDING, .4, false)).mark(new AABB(AT), t("m"), Severity.NOTE).action("x", t("y"), true, Component::empty);
            both.add(done(w));
        }
        assertEquals(both.get(0), both.get(1));
        assertEquals(both.get(0).hashCode(), both.get(1).hashCode());
    }
}
