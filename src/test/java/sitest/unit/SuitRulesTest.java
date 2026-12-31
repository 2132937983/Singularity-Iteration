// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.suit.rule.*;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules.Bay;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules.Unit;
import java.util.*;
import org.junit.jupiter.api.Test;

/** The rules of the suit (0.1.11.447) without the game: loads, migration, levels, overdraft, reflexes, schemes. */
class SuitRulesTest {
    /** The units of 0.1.11.446 as they were: id, slots, class, lattice points. */
    private static final String[][] OLD = {
        {"ore_scanner", "LF", "Q", "1"}, {"grid_telemetry", "HL", "Q", "1"}, {"entity_esp", "H", "Q", "1"}, {"ballistic", "H", "Q", "1"},
        {"blast_warning", "HC", "NQ", "1"}, {"behavior_predictor", "H", "Q", "1"}, {"holomap", "H", "Q", "1"}, {"threat_sensor", "C", "NQ", "1"},
        {"deflector", "C", "Q", "1"}, {"smart_guidance", "H", "Q", "1"}, {"resonance_field", "LF", "Q", "1"}, {"myofiber", "L", "N", "2"},
        {"thermoregulator", "C", "N", "2"}, {"emp_emitter", "C", "N", "3"}, {"optical_camo", "C", "N", "3"}, {"toxin_filter", "H", "NQ", "1"},
        {"micro_capacitor", "HCLF", "N", "1"}, {"gecko_setae", "F", "N", "2"}, {"shock_gel", "F", "N", "1"}, {"heat_sink_fins", "CL", "N", "1"},
        {"thermal_camo", "C", "N", "2"}, {"jammer", "H", "N", "2"}, {"recon_cloud", "H", "N", "2"}, {"kinetic_mesh", "C", "N", "2"},
        {"self_repair", "HCLF", "NQ", "1"}, {"hydrophobic", "CL", "NQ", "1"}, {"kinetic_generator", "L", "NQ", "1"}, {"solar_skin", "HC", "N", "1"},
        {"phase_jump_drive", "LF", "Q", "1"}, {"phase_modulator", "C", "Q", "1"}, {"coherence_capacitor", "LF", "Q", "1"},
        {"entanglement_relay", "CL", "Q", "1"}, {"compute_core", "CL", "Q", "1"}};
    private static final int LINING = 4;

    private static Unit unit(String id, boolean nanoPiece) { return Blueprint.byId(id).in(nanoPiece); }

    /** Every load that 0.1.11.446 allowed, on every piece, still fits, still runs as a whole and still has a legal place. */
    @Test
    void everyOldLoadStillRuns() {
        int[] nanoCap = {8, 10, 8, 8}, quantumCap = {5, 4, 3, 3};
        long loads = 0;
        for (int slot = 0; slot < 4; slot++) {
            char at = "HCLF".charAt(slot);
            for (boolean nano : new boolean[] {true, false}) {
                List<String[]> here = Arrays.stream(OLD).filter(u -> u[1].indexOf(at) >= 0 && (!nano || u[2].contains("N"))).toList();
                for (int mask = 0; mask < 1 << here.size(); mask++) {
                    int outer = 0, inner = 0;
                    List<String> ids = new ArrayList<>();
                    for (int i = 0; i < here.size(); i++) if ((mask >> i & 1) != 0) {
                        String[] u = here.get(i);
                        ids.add(u[0]);
                        if (nano) outer += Integer.parseInt(u[3]);
                        else if (u[2].equals("N")) inner += Integer.parseInt(u[3]);
                        else outer++;
                    }
                    // the smallest bay that took this load before
                    int cap = nano ? nanoCap[slot] : quantumCap[slot];
                    if (outer > cap || inner > LINING) continue;
                    loads++;
                    var now = UnitLineage.migrate(ids, Set.of());
                    List<Unit> units = now.ids().stream().map(id -> unit(id, nano)).toList();
                    assertTrue(LoadRules.fits(units, k -> true, new Bay(outer, inner)), at + (nano ? " nano " : " quantum ") + ids + " -> " + now.ids());
                    for (String id : now.ids()) assertTrue(Blueprint.byId(id).fits.indexOf(at) >= 0, id + " has no place at " + at);
                    assertEquals(ids.size(), now.ids().size() + now.refunds().size(), "items kept or refunded: " + ids);
                }
            }
        }
        assertTrue(loads > 1000, "the test looked at " + loads + " loads");
    }

    @Test
    void migrationKeepsTheBetterAndRunsOnce() {
        var r = UnitLineage.migrate(List.of("solar_skin", "micro_capacitor", "deflector", "kinetic_generator"), Set.of("solar_skin", "deflector"));
        assertEquals(List.of("micro_capacitor", "deflector"), r.ids());
        assertEquals(Set.of("micro_capacitor", "deflector"), r.mk2());
        assertEquals(List.of(new UnitLineage.Refund("micro_capacitor", 1), new UnitLineage.Refund("kinetic_generator", 1)), r.refunds());
        var again = UnitLineage.migrate(r.ids(), r.mk2());
        assertEquals(r.ids(), again.ids());
        assertEquals(r.mk2(), again.mk2());
        assertTrue(again.refunds().isEmpty());
        assertFalse(UnitLineage.needed(r.ids()));
        // on a tie the unit that has the new id already stays, whatever the order
        assertEquals("jammer", UnitLineage.migrate(List.of("jammer", "emp_emitter"), Set.of()).refunds().getFirst().id());
        assertEquals("jammer", UnitLineage.migrate(List.of("emp_emitter", "jammer"), Set.of()).refunds().getFirst().id());
        // unknown and addon ids are left alone
        assertEquals(List.of("addon:unit", "gone"), UnitLineage.migrate(List.of("addon:unit", "gone"), Set.of()).ids());
    }

    @Test
    void lineageEndsInUnitsThatExist() {
        UnitLineage.table().forEach((from, into) -> {
            assertNull(Blueprint.byId(from), from + " is both old and current");
            assertNotNull(Blueprint.byId(into), into);
            assertFalse(UnitLineage.merged(into), "a chain: " + into);
        });
        assertEquals(24, Blueprint.VALUES.length);
        assertEquals(9, UnitLineage.table().size());
        assertEquals(List.of("kinetic_generator", "solar_skin"), UnitLineage.sources("micro_capacitor"));
    }

    @Test
    void noArrangementOverloadsAPiece() {
        for (Scheme scheme : Scheme.VALUES) for (char at : "HCLF".toCharArray()) for (boolean nano : new boolean[] {true, false}) {
            List<Unit> all = Arrays.stream(Blueprint.VALUES).filter(b -> b.fits.indexOf(at) >= 0 && (!nano || b.nano)).map(b -> unit(b.id, nano)).toList();
            for (int outer = 0; outer <= 10; outer++) for (int inner : new int[] {0, LINING}) {
                Bay bay = new Bay(outer, nano ? 0 : inner);
                Set<String> run = LoadRules.arrange(all, bay, k -> Blueprint.byId(k).weight(scheme));
                int structural = all.stream().filter(Unit::structural).mapToInt(Unit::size).sum();
                if (structural <= bay.outer() + bay.inner()) assertTrue(LoadRules.fits(all, run::contains, bay), scheme + " " + at + " " + bay);
                for (Unit u : all) if (u.structural()) assertTrue(run.contains(u.key()));
                Set<String> same = LoadRules.trim(all, bay, run::contains, k -> Blueprint.byId(k).weight(scheme));
                assertEquals(run, same, "a load that fits is not touched");
            }
        }
    }

    @Test
    void startingAUnitNeedsRoom() {
        List<Unit> units = List.of(unit("optical_camo", true), unit("kinetic_mesh", true), unit("emp_emitter", true), unit("thermoregulator", true));
        Set<String> run = new HashSet<>(List.of("optical_camo", "kinetic_mesh"));
        Bay bay = new Bay(6, 0);
        assertTrue(LoadRules.canStart(units, run::contains, bay, "emp_emitter"));
        run.add("emp_emitter");
        assertFalse(LoadRules.canStart(units, run::contains, bay, "thermoregulator"));
        assertTrue(LoadRules.canStart(units, run::contains, bay, "emp_emitter"), "one that runs may stay");
        assertFalse(LoadRules.canStart(units, run::contains, bay, "not_installed"));
        // an over-full piece (set from outside) loses the least wanted one
        run.add("thermoregulator");
        Set<String> kept = LoadRules.trim(units, bay, run::contains, k -> Blueprint.byId(k).weight(Scheme.COMBAT));
        assertFalse(kept.contains("optical_camo"));
        assertTrue(kept.containsAll(List.of("kinetic_mesh", "thermoregulator", "emp_emitter")));
    }

    @Test
    void levels() {
        assertEquals(0, LevelRules.level(0, true));
        assertEquals(1, LevelRules.level(1, false));
        assertEquals(2, LevelRules.level(1, true));
        assertEquals(3, LevelRules.level(2, true));
        assertTrue(LevelRules.resonant(Discipline.VEIL, Discipline.VEIL, null, null, false));
        assertFalse(LevelRules.resonant(Discipline.VEIL, Discipline.LINK, null, Discipline.VECTOR, false));
        assertTrue(LevelRules.resonant(Discipline.VEIL, Discipline.LINK, null, null, true));
        assertFalse(LevelRules.resonant(null, null, null, null, true), "an addon unit without a discipline never resonates");
    }

    /** Every figure gets better with the level (or stays), and is written without an artefact. */
    @Test
    void figuresImprove() {
        for (Figure f : Figure.VALUES) {
            assertEquals(0, f.at(0), f.name());
            for (int l = 1; l < LevelRules.MAX; l++) {
                double a = f.at(l), b = f.at(l + 1);
                assertTrue(f.lowerIsBetter ? b <= a : b >= a, f + " gets worse at level " + (l + 1));
            }
            assertEquals(f.at(3), f.at(9), 0, "above the top level");
        }
        for (Blueprint b : Blueprint.VALUES) assertFalse(Figure.of(b).isEmpty() && b != Blueprint.HOLOMAP, b + " says nothing about what it does");
        assertEquals("15", Figure.plain(0.15, Figure.Unit.PERCENT_UP));
        assertEquals("3.75", Figure.plain(3.75, Figure.Unit.BLOCKS));
        assertEquals("4.5", Figure.plain(4.5, Figure.Unit.SECONDS));
        assertEquals("250,000", Figure.plain(250_000, Figure.Unit.EU));
    }

    @Test
    void configKeepsTheProportionOfTheLevels() {
        var before = Figure.source;
        try {
            Figure.source = (f, l) -> f == Figure.DASH && l == 1 ? 4 : f == Figure.BLINK_RANGE && l == 2 ? 40 : f == Figure.MESH_CUT && l == 1 ? 0.9 : Double.NaN;
            assertEquals(5, Figure.DASH.at(2), 1e-9);
            assertEquals(6, Figure.DASH.at(3), 1e-9);
            assertEquals(12, Figure.BLINK_RANGE.at(1), 1e-9);
            assertEquals(52, Figure.BLINK_RANGE.at(3), 1e-9);
            assertEquals(0.95, Figure.MESH_CUT.at(3), 1e-9, "never the whole damage");
        } finally {
            Figure.source = before;
        }
    }

    @Test
    void overdraftNeedsASecondPress() {
        Overdraft o = new Overdraft();
        assertEquals(Overdraft.Verdict.PAY, o.press("a", true, true, 0));
        assertEquals(Overdraft.Verdict.WARN, o.press("a", false, true, 10));
        assertEquals(Overdraft.Verdict.OVERDRAW, o.press("a", false, true, 30));
        assertEquals(Overdraft.Verdict.WARN, o.press("a", false, true, 31), "one confirmation, one action");
        assertEquals(Overdraft.Verdict.WARN, o.press("a", false, true, 52), "too late");
        assertEquals(Overdraft.Verdict.WARN, o.press("b", false, true, 53), "another action");
        assertEquals(Overdraft.Verdict.WARN, o.press("c", false, false, 54));
        assertEquals(Overdraft.Verdict.WARN, o.press("c", false, false, 55), "a toggle never runs on credit");
        o.press("a", false, true, 60);
        assertEquals(Overdraft.Verdict.PAY, o.press("a", true, true, 61), "paid in the meantime");
        assertEquals(Overdraft.Verdict.WARN, o.press("a", false, true, 62));
        assertEquals(200, Overdraft.lock(80, 60));
        assertEquals(80, Overdraft.lock(80, -5));
    }

    /** Overdrawing again and again never gives more actions than waiting for the coherence. */
    /** The last point is a debt: a press that would leave the core at 0 (it decoheres) must warn first, like the heat at its limit. */
    @Test
    void theLastPointIsNotSpentUnasked() {
        assertTrue(Overdraft.covers(35.1F, 35F));
        assertFalse(Overdraft.covers(35F, 35F));
        assertTrue(Overdraft.covers(0F, 0F), "what is free is covered");
    }

    /** Every focus must give a suit something: each class has a unit of each discipline that a scheme starts with. */
    @Test
    void everySchemeFocusHasAUnitInBothSuits() {
        for (Scheme scheme : Scheme.VALUES) for (boolean nano : new boolean[] {true, false})
            assertTrue(Arrays.stream(Blueprint.VALUES).anyMatch(b -> (nano ? b.nano : b.quantum) && b.discipline == scheme.focus),
                scheme + " has no unit of its focus in a " + (nano ? "nano" : "quantum") + " suit");
    }

    @Test
    void creditIsNeverCheaperThanWaiting() {
        float regen = 8F;                       // points per second, the slowest suit
        for (int cost = 5; cost <= 100; cost += 5) {
            double wait = cost / regen, lock = Overdraft.lock(80, cost) / 20.0;
            assertTrue(lock >= wait, "cost " + cost);
        }
    }

    @Test
    void lowPowerDoesNotFlicker() {
        boolean shed = false;
        int changes = 0;
        for (float share : new float[] {0.2F, 0.11F, 0.09F, 0.11F, 0.09F, 0.12F, 0.149F, 0.15F, 0.14F, 0.11F}) {
            boolean next = PowerRules.shed(shed, share);
            if (next != shed) changes++;
            shed = next;
        }
        assertEquals(2, changes);
        assertFalse(PowerRules.sheds(Discipline.VECTOR) || PowerRules.sheds(Discipline.BASTION), "moving and protecting go on");
    }

    /** The suit charges what the hand holds: not below its own floor, not above the item, not faster than both allow. */
    @Test
    void theSuitFeedsTheHand() {
        long cap = 1_000_000;
        assertEquals(40_000, Reflex.feed(cap, cap, 0.5F, 100_000, 10_000, false, 20));
        assertEquals(160_000, Reflex.feed(cap, cap, 0.5F, 900_000, 10_000, true, 20));
        assertEquals(20_000, Reflex.feed(cap, cap, 0.5F, 100_000, 1_000, true, 20));
        assertEquals(700, Reflex.feed(cap, cap, 0.5F, 700, 1_000, true, 20));
        assertEquals(5_000, Reflex.feed(305_000, cap, 0, 100_000, 10_000, false, 20));
        assertEquals(0, Reflex.feed(300_000, cap, 0, 100_000, 10_000, false, 20));
        assertEquals(0, Reflex.feed(cap, cap, Reflex.FEED_FULL, 100_000, 10_000, false, 20));
        assertEquals(0, Reflex.feed(cap, cap, -1, 100_000, 10_000, false, 20));
        assertEquals(0, Reflex.feed(cap, cap, 0.5F, 100_000, -1, false, 20));
    }

    @Test
    void reflexes() {
        assertTrue(Reflex.mesh(20, 40, 5));
        assertFalse(Reflex.mesh(40, 40, 5), "still healthy");
        assertFalse(Reflex.mesh(6, 40, 3), "a scratch");
        assertTrue(Reflex.lethal(5, 5));
        assertFalse(Reflex.lethal(5.1F, 5));
        assertFalse(Reflex.lethal(0, 0));
        int on = Reflex.defaults();
        for (Reflex r : List.of(Reflex.FIELD, Reflex.SCHEME)) assertEquals(0, on & r.bit(), r + " must be chosen by the wearer");
    }

    @Test
    void oneControlForHowMuchTheSuitDoes() {
        assertEquals(Reflex.defaults(), Autonomy.GUARD.reflexes(), "a new wearer has a level, not a choice of their own");
        assertEquals(0, Autonomy.HINT.reflexes());
        assertEquals(Reflex.all(), Autonomy.FULL.reflexes(), "every reflex belongs to a level");
        for (Autonomy a : Autonomy.VALUES) {
            assertEquals(a, Autonomy.of(a.reflexes()));
            for (Autonomy b : Autonomy.VALUES) if (b.ordinal() > a.ordinal()) assertEquals(a.reflexes(), a.reflexes() & b.reflexes(), b + " does all that " + a + " does");
        }
        assertNull(Autonomy.of(Reflex.defaults() ^ Reflex.FEED.bit()));
        for (Reflex r : Reflex.VALUES) assertTrue((Autonomy.of(r).reflexes() & r.bit()) != 0);
        // switches saved by 0.1.11.449: what the wearer turned off stays off, the new ones start as usual
        int old = 0b0101011;
        assertEquals(old | Reflex.BRAKE.bit() | Reflex.DESCENT.bit(), Reflex.upgraded(old, 7));
        assertEquals(old, Reflex.upgraded(old, Reflex.VALUES.length));
    }

    private static final double DECAY = 0.80, LINEAR = 0.085;

    /** A wall at x = 50 from the ground (y = 0) up to {@code top}; a flyer along x at 1.0 above the ground. */
    private static FlightGuard.Way wall(double top) {
        return (x, y, z, dx, dy, dz) -> {
            double side = dx > 0 && x <= 50 && x + dx > 50 ? (50 - x) / dx : 2;
            if (side <= 1 && y + dy * side >= top) side = 2;
            double floor = dy < 0 && y + dy < 0 ? y / -dy : 2;
            if (dy > 0 && x >= 50) floor = 2;
            return side <= floor ? side > 1 ? 1 : side : floor > 1 ? 1 : -Math.max(1.0E-6, floor);
        };
    }

    /** Flies at the wall with the throttle open; where and how fast it was at the end. */
    private static double[] flight(double pace, double top, double lookY, double grip) {
        double x = 0, y = 1, vx = pace, vy = 0, worst = 0;
        boolean brakes = false;
        int starts = 0;
        for (int t = 0; t < 200 && x < 60; t++) {
            double wx = pace * Math.sqrt(1 - lookY * lookY), wy = pace * lookY;
            double nx = vx + (wx - vx) * grip, ny = vy + (wy - vy) * grip;
            var a = FlightGuard.look(x, y, 0, nx, ny, 0, wx, wy, 0, grip, DECAY, LINEAR, brakes, wall(top));
            if (a.brake()) {
                double v = Math.hypot(vx, vy), next = v < 1.0E-6 ? 0 : FlightGuard.braked(v, DECAY, LINEAR) / v;
                if (!brakes) starts++;
                vx *= next;
                vy *= next;
            } else {
                vx = nx;
                vy = ny;
                if (!Double.isNaN(a.lift())) vy = Math.max(vy, a.lift());
            }
            brakes = a.brake();
            if (x < 50 && x + vx >= 50 && y + vy < top) return new double[] {x, y, Math.hypot(vx, vy), starts};
            x += vx;
            y = Math.max(0, y + vy);
            worst = Math.max(worst, vy);
        }
        return new double[] {x, y, 0, starts, worst};
    }

    @Test
    void theGuardStopsBeforeAWall() {
        for (double pace : new double[] {1.2, 2.4, 3.2, 4.5, 5.5, 8.8}) for (double grip : new double[] {0.11, 0.16, 0.34, 0.82}) {
            double[] end = flight(pace, 100, 0, grip);
            assertTrue(end[2] < FlightGuard.FROM + 0.4, pace + " met the wall with " + end[2]);
        }
        assertTrue(flight(0.6, 100, 0, 0.3)[2] > 0.5, "a slow flyer may touch it");
    }

    /** Flies at the wall and looks away by {@code turn} in the tick in which the guard begins to brake: the speed into the wall, or 0. */
    private static double lookedAway(double pace, double grip, double turn) {
        double x = 0, z = 0, vx = pace, vz = 0, wx = pace, wz = 0;
        boolean brakes = false;
        for (int t = 0; t < 300; t++) {
            double nx = vx + (wx - vx) * grip, nz = vz + (wz - vz) * grip;
            if (FlightGuard.look(x, 5, z, nx, 0, nz, wx, 0, wz, grip, DECAY, LINEAR, brakes, wall(100)).brake()) {
                double v = Math.hypot(vx, vz), next = v < 1.0E-6 ? 0 : FlightGuard.braked(v, DECAY, LINEAR) / v;
                vx *= next;
                vz *= next;
                brakes = true;
                wx = pace * Math.cos(turn);
                wz = pace * Math.sin(turn);
            } else {
                vx = nx;
                vz = nz;
                brakes = false;
            }
            if (x + vx > 50) return vx;
            x += vx;
            z += vz;
        }
        return 0;
    }

    /** 0.1.11.450: the way of a turn is longer than the way to the wall; it let go too early and slid into it. */
    @Test
    void whoLooksAwayInTheLastMomentDoesNotSlideIntoTheWall() {
        for (double pace : new double[] {2.4, 3.2, 4.5, 5.5}) for (double grip : new double[] {0.11, 0.16, 0.25, 0.34}) for (double turn : new double[] {90, 120, 180}) {
            double met = lookedAway(pace, grip, Math.toRadians(turn));
            assertTrue(met < 0.5, "pace " + pace + ", grip " + grip + ", turned by " + turn + ": into the wall with " + met);
        }
    }

    /** Round a corner: the turn clears the wall ahead, and the next one, far down the new way, is no reason to brake yet. */
    @Test
    void aWallBehindTheCornerIsNoReasonToBrake() {
        FlightGuard.Way corner = (x, y, z, dx, dy, dz) -> {
            double ahead = dx > 0 && x <= 50 && x + dx > 50 ? (50 - x) / dx : 1, side = dz > 0 && z <= 60 && z + dz > 60 ? (60 - z) / dz : 1;
            return Math.min(1, Math.min(ahead, side));
        };
        // 3 blocks a tick at grip 0.3: the turn needs 7 of the 9 blocks that are left
        assertFalse(FlightGuard.look(41, 5, 0, 2.1, 0, 0.9, 0, 0, 3, 0.3, DECAY, LINEAR, false, corner).brake());
        assertTrue(FlightGuard.look(47, 5, 0, 2.1, 0, 0.9, 0, 0, 3, 0.3, DECAY, LINEAR, false, corner).brake(), "this turn does not clear it");
    }

    @Test
    void theGuardClimbsOverAnEdge() {
        for (double pace : new double[] {1.2, 2.4, 4.5}) {
            double[] over = flight(pace, 2, 0, 0.15);
            assertTrue(over[0] >= 60, "stopped at " + over[0] + " with " + pace);
            assertEquals(0, over[3], "no brake for an edge at " + pace);
            assertTrue(over[4] <= pace * FlightGuard.CLIMB + 1.0E-9, "a climb of " + over[4]);
        }
    }

    @Test
    void theGuardLeavesTheRestToTheWearer() {
        // a dive at the ground, a way past the wall, a wall that is still far
        assertEquals(FlightGuard.NONE, FlightGuard.look(0, 10, 0, 1, -2, 0, 1, -2, 0, 0.2, DECAY, LINEAR, false, (x, y, z, dx, dy, dz) -> y + dy < 0 ? -y / -dy : 1));
        assertEquals(FlightGuard.NONE, FlightGuard.look(49, 1, 0, 0, 0, 3, 0, 0, 3, 0.2, DECAY, LINEAR, false, wall(100)));
        assertEquals(FlightGuard.NONE, FlightGuard.look(0, 1, 0, 3, 0, 0, 3, 0, 0, 0.2, DECAY, LINEAR, false, wall(100)));
        assertTrue(FlightGuard.look(42, 1, 0, 3, 0, 0, 3, 0, 0, 0.2, DECAY, LINEAR, false, wall(100)).brake());
        // looks away in time: the turn that began is what counts, not the way it flies now
        // a dive that lands ten blocks before the wall, over ground that is not endless; and one into the wall itself
        assertEquals(FlightGuard.NONE, FlightGuard.look(38, 10, 0, 3.2, -3.2, 0, 3.2, -3.2, 0, 0.2, DECAY, LINEAR, false, wall(100)));
        assertTrue(FlightGuard.look(40, 60, 0, 3.2, -3.2, 0, 3.2, -3.2, 0, 0.2, DECAY, LINEAR, false, wall(100)).brake());
        assertFalse(FlightGuard.look(36, 1, 0, 3, 0, 0, 0, 0, 3, 0.5, DECAY, LINEAR, false, wall(100)).brake());
        assertEquals(FlightGuard.NONE, FlightGuard.look(0, 1, 0, Double.NaN, 0, 0, 3, 0, 0, 0.2, DECAY, LINEAR, false, wall(100)));
    }

    @Test
    void theReserveLetsTheWearerDown() {
        assertEquals(500, Descent.payable(500, 50_000));
        assertEquals(1, Descent.payable(3_420, Descent.RESERVE));
        assertEquals(0, Descent.payable(3_420, Descent.RESERVE - 1), "the flight never takes the reserve");
        long held = Descent.RESERVE - 1;
        double vy = -1.6, way = 0, last = 0;
        int ticks = 0;
        while (Descent.holds(true, true, false, -vy, held)) {
            vy = Descent.velocity(vy);
            way -= last = vy;
            vy = (vy - 0.08) * 0.98;                                                     // vanilla, after the move
            held -= Descent.COST;
            ticks++;
        }
        assertTrue(way > 75 && way < 90, "it lasts for " + way + " blocks in " + ticks + " ticks");
        assertTrue(Descent.worth(-last) < 3, "a landing that does not hurt: " + Descent.worth(-last));
        assertFalse(Descent.holds(true, true, true, 1, 50_000), "with power the wearer flies by themselves");
        assertTrue(Descent.holds(true, true, false, 1, Descent.AGAIN - 1), "enough to fall on, not enough to fly again");
        assertFalse(Descent.holds(false, true, false, 1, 500));
        assertFalse(Descent.holds(true, false, false, 1, 500));
        // a jump on the level is nothing the reserve is spent on
        for (double up = 0, v = 0.42; up > 0 || v > 0; up += v, v = (v - 0.08) * 0.98) assertFalse(Descent.holds(true, true, false, Math.min(up, -v), 500), "a jump at " + v);
        assertTrue(Descent.worth(3.0) > 50, "a fall that the client did not slow down hurts as before");
    }

    @Test
    void schemesFollowTheWearer() {
        AutoScheme a = new AutoScheme();
        var fly = new AutoScheme.Scene(false, true, false, false, false);
        var fight = new AutoScheme.Scene(true, true, false, true, false);
        var calm = new AutoScheme.Scene(false, false, false, false, false);
        assertNull(a.tick(Scheme.COMBAT, fly, 0));
        assertNull(a.tick(Scheme.COMBAT, fly, 40));
        assertEquals(Scheme.MOBILITY, a.tick(Scheme.COMBAT, fly, 60));
        assertEquals(Scheme.COMBAT, a.tick(Scheme.MOBILITY, fight, 80), "a fight does not wait");
        assertNull(a.tick(Scheme.COMBAT, calm, 100), "calm changes nothing");
        a.byHand(100);
        for (int t = 100; t < 700; t += 20) assertNull(a.tick(Scheme.WORKS, fight, t), "the wearer chose");
        assertEquals(Scheme.COMBAT, a.tick(Scheme.WORKS, fight, 700));
    }

    @Test
    void totalityOncePerMinute() {
        Totality t = new Totality();
        assertTrue(t.begin(5000));
        assertTrue(t.running(5000) && t.running(5159) && !t.running(5160));
        assertFalse(t.begin(5200));
        assertEquals(1000, t.untilReady(5200));
        assertTrue(t.begin(6200));
        t.stop(6210);
        assertFalse(t.running(6210));
        assertFalse(t.begin(7399), "taking the suit apart does not shorten the wait");
        assertTrue(t.begin(7400));
    }

    /** 0.1.11.450: the next totality came 159 ticks early when the suit came apart on the first tick of one. */
    @Test
    void anEarlyEndNeverBringsTheNextTotalityForward() {
        for (int at = 0; at <= Totality.LENGTH + 5; at++) {
            Totality t = new Totality();
            assertTrue(t.begin(1000));
            t.stop(1000 + at);
            int ran = Math.min(at, Totality.LENGTH), end = 1000 + ran;
            assertEquals(1000, t.start());
            assertEquals(end, t.end(), "ended at " + at);
            for (int now = 1000 + at; now < 1000 + Totality.RECHARGE; now++) {
                assertEquals(now < end + Totality.DARK && now >= end, t.dark(now), at + " / " + now);
                assertFalse(t.ready(now), "stopped at " + at + ", ready at " + (now - 1000));
            }
            assertTrue(t.ready(1000 + Totality.RECHARGE));
        }
    }

    @Test
    void theTotalityKeepsItsPhasesThroughASaveAndASync() {
        Totality t = new Totality();
        t.begin(500);
        assertEquals(Totality.Phase.RUNS, t.phase(500));
        assertEquals(Totality.Phase.WANES, t.phase(500 + Totality.LENGTH - Totality.WANING));
        t.stop(560);
        assertEquals(Totality.Phase.DARK, t.phase(560));
        assertEquals(Totality.Phase.SPENT, t.phase(560 + Totality.DARK));
        assertEquals(Totality.Phase.READY, t.phase(500 + Totality.RECHARGE));
        for (int now = 500; now < 1800; now++) {
            Totality saved = new Totality(), shown = new Totality();
            saved.restore(t.start(), t.end());
            shown.show(t.left(now), t.darkLeft(now), t.untilReady(now), now);
            assertEquals(t.phase(now), saved.phase(now));
            assertEquals(t.phase(now), shown.phase(now), "a client at " + now);
            assertEquals(t.darkLeft(now), shown.darkLeft(now));
        }
        Totality old = new Totality();
        old.restore(500, Long.MIN_VALUE);                      // saved before 0.1.11.450
        assertEquals(500 + Totality.LENGTH, old.end());
        old.check(400);                                         // the world's clock is behind it
        assertTrue(old.ready(400));
        Totality never = new Totality();
        never.restore(never.start(), never.end());
        assertEquals(Totality.Phase.READY, never.phase(0));
    }

    /** 0.1.11.450: the switch, another chest piece or a relog after a hit gives no more than waiting would have. */
    @Test
    void theShieldComesBackNoFasterForASwitch() {
        int max = 20, delay = 60;
        float perTick = 4 / 20F;
        for (float left : new float[] {0, 3.5F, 19}) {
            float waited = left;
            for (int since = 0; since < 400; since++) {
                float quick = ShieldPool.quick(left, max, since, since, delay, perTick);
                assertEquals(waited, quick, 1e-2, left + " points, " + since + " ticks");
                if (since >= delay) waited = Math.min(max, waited + perTick);
            }
        }
        assertEquals(max, ShieldPool.quick(0, max, Long.MAX_VALUE / 4, Long.MAX_VALUE / 4, delay, perTick), "nobody hit it yet: it is full at once");
        // off and on again and again after a hit: what came back while it was on is not given a second time
        float points = 0, waited = 0;
        long seen = 0;
        for (long t = 1; t < 160; t++) {
            if (t > delay) waited = Math.min(max, waited + perTick);
            if (t % 20 < 12) continue;                                       // it unfolds
            if (seen < t - 1) points = ShieldPool.quick(points, max, t, t - seen, delay, perTick);
            else if (t > delay) points = Math.min(max, points + perTick);
            seen = t;
            assertEquals(waited, points, 2 * perTick, "at " + t);
        }
    }

    @Test
    void criticalHeat() {
        assertFalse(CriticalHeat.excited(59, 100, false));
        assertTrue(CriticalHeat.excited(61, 100, false));
        assertFalse(CriticalHeat.excited(100, 100, true));
        assertEquals(25, CriticalHeat.reserve(75, 100, false), 1e-4);
        assertEquals(0, CriticalHeat.reserve(10, 100, true));
        assertEquals(30, CriticalHeat.spend(0, 150, false, 20), 1e-6);
        assertEquals(-1, CriticalHeat.spend(120, 150, false, 21), 1e-6);
        assertEquals(-1, CriticalHeat.spend(20, 100, true, 1), 1e-6);
        assertEquals(0, CriticalHeat.spend(20, 100, true, 0), 1e-6);
        assertEquals(100, CriticalHeat.carry(300, 300, 100), 1e-4);                // stowing the regulation cools nothing
        assertEquals(300, CriticalHeat.carry(100, 100, 300), 1e-4);
        assertEquals(40, CriticalHeat.carry(40, 0, 100), 1e-4);
        float all = CriticalHeat.spend(0, 100, false, CriticalHeat.reserve(0, 100, false));
        assertTrue(all > 99 && CriticalHeat.room(0, 100, all));                  // an addon may take all of it, without an overheat
        assertTrue(CriticalHeat.room(77, 100, 22));
        assertFalse(CriticalHeat.room(78, 100, 22), "touching the cap overheats");
    }

    /** Started by hand: the lightest units go, no more than have to, the structural ones never, and what cannot fit is refused. */
    @Test
    void startingByHandMakesRoom() {
        List<Unit> chest = java.util.stream.Stream.of("threat_sensor", "thermoregulator", "kinetic_mesh", "micro_capacitor", "optical_camo", "self_repair").map(id -> unit(id, true)).toList();
        Map<String, Integer> weight = Map.of("threat_sensor", 5, "thermoregulator", 1, "kinetic_mesh", 9, "micro_capacitor", 0, "self_repair", 3);
        Bay bay = new Bay(6, 0);
        Set<String> on = Set.of("threat_sensor", "thermoregulator", "kinetic_mesh", "micro_capacitor", "self_repair");
        int size = on.stream().mapToInt(id -> unit(id, true).size()).sum();
        assertEquals(6, size, "the test starts with a full bay");
        Set<String> next = LoadRules.makeRoom(chest, bay, on::contains, "optical_camo", weight::get);
        assertNotNull(next);
        assertTrue(next.contains("optical_camo") && next.contains("micro_capacitor") && next.contains("kinetic_mesh"), next.toString());
        assertFalse(next.contains("thermoregulator"), "the lightest goes first: " + next);
        assertTrue(LoadRules.fits(chest, next::contains, bay));
        assertNull(LoadRules.makeRoom(chest, new Bay(2, 0), Set.of("micro_capacitor")::contains, "optical_camo", weight::get), "no room beside the structure");
        assertNull(LoadRules.makeRoom(chest, bay, on::contains, "deflector", weight::get), "not installed");
        assertEquals(Set.of("micro_capacitor", "threat_sensor"), LoadRules.makeRoom(chest, bay, Set.of("micro_capacitor")::contains, "threat_sensor", weight::get), "nothing has to go");
    }

    /** A field that a reflex raised never runs the suit into decoherence, and does not stand without a reason. */
    @Test
    void aReflexFieldLowersItself() {
        assertTrue(Reflex.fieldHolds(0, 80, 100));
        assertFalse(Reflex.fieldHolds(Reflex.FIELD_QUIET, 80, 100));
        assertFalse(Reflex.fieldHolds(0, 24, 100));
        float left = 100;
        int ticks = 0;
        for (; Reflex.fieldHolds(0, left, 100); ticks++) left -= 10 / 20F;         // the usual price, under fire all the time
        assertTrue(left > 20 && ticks > 100);
    }

    /** Every old unit with a switch in the server config is a part of a unit of today. */
    @Test
    void theOldSwitchesHaveAPart() {
        for (String old : new String[] {"jammer", "thermal_camo", "gecko_setae", "heat_sink_fins", "hydrophobic", "kinetic_generator", "solar_skin"})
            assertNotEquals(old, UnitLineage.current(old));
    }
}
