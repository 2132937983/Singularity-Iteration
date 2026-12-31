package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 0.1.11.450: wear, falls and catches, the owner's suit, work without an enemy, and how the formation moves. */
class AegisTest {
    private static SquadMind squad(int n) {
        SquadMind m = new SquadMind();
        List<Ally> here = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Ally a = m.ally(100 + i);
            a.place = i;
            a.pos = new V3(-1.5 + i, 21, -2);
            here.add(a);
        }
        m.muster(here);
        return m;
    }

    private static List<Ally> list(SquadMind m) { return new ArrayList<>(m.squad()); }
    private static Owner owner(Wearer w) { return Owner.at(new V3(0, 20, 0)).in(w); }
    private static Wearer suit(Wearer.Stage s, int left) { return new Wearer(s, left, 1, false, Wearer.Doing.FIGHT); }
    private static long count(SquadMind m, Job.Kind k) { return m.squad().stream().filter(a -> a.job().kind() == k).count(); }
    private static Contact.Sight zombie(V3 at, int prey) { return new Contact.Sight(at, V3.ZERO, 20, 20, 0.6, 1.95, 3, prey, 0); }

    // ---- parts

    @Test void aLeftHitWearsTheLeftMoreOften() {
        Random r = new Random(5);
        int left = 0, right = 0;
        for (int i = 0; i < 2000; i++) {
            Frame.Part p = new Frame().hit(0.2, new V3(-1, 0, 0), Frame.Blow.SHOT, r.nextDouble());
            if (p == Frame.Part.LEFT) left++;
            if (p == Frame.Part.RIGHT) right++;
        }
        assertTrue(left > right * 2, left + " to " + right);
    }

    @Test void scratchesDoNotWearAndNumbersOutOfRangeDoNoHarm() {
        Frame f = new Frame();
        assertNull(f.hit(0.03, V3.ZERO, Frame.Blow.BLADE, 0.5));
        assertNull(f.hit(Double.NaN, V3.ZERO, Frame.Blow.BLADE, 0.5));
        assertTrue(f.whole());
        assertNotNull(f.hit(50, V3.ZERO, Frame.Blow.BLAST, 7));
        for (Frame.Part p : Frame.Part.values()) assertTrue(f.wear(p) >= 0 && f.wear(p) <= 1);
        assertEquals(0, f.worn(Frame.Part.EYES, Double.NaN).wear(Frame.Part.EYES));
    }

    @Test void wearOnlyEverTakesAway() {
        Random r = new Random(9);
        Kit k = Kit.PLAIN;
        for (int i = 0; i < 500; i++) {
            Frame f = new Frame();
            for (Frame.Part p : Frame.Part.values()) f.worn(p, r.nextDouble());
            Kit l = f.limit(k);
            assertTrue(l.top() <= k.top() && l.thrust() <= k.thrust() && l.brake() <= k.brake() && l.side() <= k.side() && l.pace() >= k.pace());
            assertTrue(l.top() > 0.3 * k.top() && l.thrust() > 0.2 * k.thrust(), "it can still fly");
            assertTrue(f.sight() > 0 && f.thirst() >= 1 && f.spread() >= 1);
        }
        assertSame(k, new Frame().limit(k));
    }

    @Test void theFieldPatchesAndHomeRepairs() {
        Frame f = new Frame().worn(Frame.Part.CORE, 0.9).worn(Frame.Part.LINK, 0.8);
        assertEquals(Frame.Stage.GRAVE, f.stage(1));
        f.mend(10, false);
        assertEquals(Frame.PATCH, f.most(), 1.0E-9);
        assertTrue(f.linked());
        f.mend(1, true);
        assertTrue(f.whole());
    }

    @Test void oneNumberHoldsAllParts() {
        Random r = new Random(3);
        for (int i = 0; i < 300; i++) {
            Frame f = new Frame();
            for (Frame.Part p : Frame.Part.values()) f.worn(p, r.nextDouble());
            Frame g = Frame.of(f.pack());
            for (Frame.Part p : Frame.Part.values()) assertEquals(f.wear(p), g.wear(p), 0.02);
            assertEquals(f.pack(), g.pack());
        }
        int all = new Frame().worn(Frame.Part.LEFT, 1).pack();
        assertEquals(all, Frame.rested(all, 0));
        assertTrue(Frame.of(Frame.rested(all, 900)).wear(Frame.Part.LEFT) < 0.55);
        assertEquals(0, Frame.rested(all, 1800));
        assertEquals(0, Frame.rested(all, Long.MAX_VALUE));
    }

    // ---- falls

    @Test void aFallIsForetoldAsItIsFlown() {
        V3 at = new V3(0, 40, 0), v = new V3(0.8, 0.1, 0);
        int told = Fall.ticks(at, v, Fall.Law.WRECK, 0, 200), t = 0;
        while (at.y() > 0) { v = Fall.Law.WRECK.next(v); at = at.add(v); t++; }
        assertEquals(t, told);
    }

    @Test void whoIsNearMeetsItAndWhoIsFarDoesNot() {
        FlightLaw.Limits l = new FlightLaw.Limits(1.6, 0.16, 0.2, 0.2);
        V3 at = new V3(0, 24, 0);
        Fall.Meet near = Fall.meet(new V3(3, 25, 0), V3.ZERO, l, at, V3.ZERO, Fall.Law.WRECK, 0, Errand.GRASP, 70);
        assertNotNull(near);
        assertTrue(near.spare() > 0 && near.room() > 0);
        assertNull(Fall.meet(new V3(60, 25, 0), V3.ZERO, l, at, V3.ZERO, Fall.Law.WRECK, 0, Errand.GRASP, 70));
        assertNull(Fall.meet(new V3(20, 3, 0), V3.ZERO, l, at.mul(0.1), V3.ZERO, Fall.Law.WRECK, 0, Errand.GRASP, 70), "too low for anybody");
    }

    @Test void theTwoStopAboveTheGroundWhenThereIsRoom() {
        assertEquals(0, new Fall.Meet(V3.ZERO, new V3(0, -1, 0), 5, 20, 20).lands(0.1));
        assertTrue(new Fall.Meet(V3.ZERO, new V3(0, -1.6, 0), 5, 1, 2).lands(0.1) > Tow.HARD);
    }

    @Test void itIsLetGoWhenItRunsAgainAndNothingIsNear() {
        V3 at = new V3(0, 10, 0);
        assertFalse(Tow.done(Tow.REBOOT - 1, at, List.of()));
        assertTrue(Tow.done(Tow.REBOOT, at, List.of()));
        assertFalse(Tow.done(Tow.REBOOT, at, List.of(new V3(5, 10, 0))));
        assertTrue(Tow.done(Tow.LONGEST, at, List.of(new V3(5, 10, 0))), "not for ever");
        // in a hurry it is set down right below, but not among the enemies, and not from a height that takes longer than the line
        assertEquals(1 + Tow.LINE, Tow.down(10, at, at.y() - 1, List.of(new V3(7, 1, 0))).y(), 0.1);
        assertNull(Tow.down(10, at, at.y() - 1, List.of(new V3(3, 1, 0))));
        assertNotNull(Tow.down(10, at, at.y() - 1, List.of(new V3(3, 14, 0))), "one that flies high above does not matter");
        assertNull(Tow.down(10, at, 24, List.of()));
        assertNull(Tow.down(60, at, at.y() - 1, List.of()), "it hangs beside something: the ordinary way then");
        assertTrue(Tow.sits(0.2, new V3(0, -0.2, 0)));
        assertFalse(Tow.sits(0.2, new V3(0, -0.9, 0)) || Tow.sits(2, V3.ZERO));
        // who has caught a mate is back in the fight as soon as the core runs, though the owner is still in the middle of it
        V3 there = Tow.off(V3.ZERO, new V3(0, 0, 1), new V3(2, 0, 0));
        assertTrue(Tow.done(Tow.REBOOT, there, List.of(new V3(2, 0, 0), new V3(-1.5, 0, 1), new V3(0, 0, -2))), "the place it is brought to is never quiet: " + there);
    }

    // ---- who goes

    @Test void oneCatchesTheFallenAndNoTwo() {
        SquadMind m = squad(4);
        m.strays(List.of(new Errand.Stray(200, new V3(4, 20, 0), new V3(0, -0.2, 0), Errand.Stray.State.FALLS, 0, Contact.NOBODY)), true);
        m.tick(owner(Wearer.PLAIN), 24, 0);
        assertEquals(1, count(m, Job.Kind.CATCH));
        Ally a = m.squad().stream().filter(x -> x.job().kind() == Job.Kind.CATCH).findFirst().orElseThrow();
        assertEquals(103, a.id, "the nearest");
        assertNotNull(m.meet(a));
        assertEquals(Job.Why.MATE_FALLS, a.job().why());
    }

    @Test void twoThatFallGetOneEach() {
        SquadMind m = squad(4);
        m.strays(List.of(new Errand.Stray(200, new V3(5, 20, 0), V3.ZERO, Errand.Stray.State.FALLS, 0, Contact.NOBODY),
            new Errand.Stray(201, new V3(-5, 20, 0), V3.ZERO, Errand.Stray.State.FALLS, 0, Contact.NOBODY)), true);
        m.tick(owner(Wearer.PLAIN), 24, 0);
        assertEquals(2, count(m, Job.Kind.CATCH));
        assertEquals(2, m.squad().stream().filter(a -> a.job().kind() == Job.Kind.CATCH).map(a -> a.job().on()).distinct().count());
    }

    @Test void nobodyGoesForOneThatIsLostAlready() {
        SquadMind m = squad(3);
        m.strays(List.of(new Errand.Stray(200, new V3(70, 4, 0), new V3(0, -1.5, 0), Errand.Stray.State.FALLS, 0, Contact.NOBODY)), true);
        m.tick(owner(Wearer.PLAIN), 24, 0);
        assertEquals(0, count(m, Job.Kind.CATCH));
    }

    @Test void theGravelyWornDoNotCatch() {
        SquadMind m = squad(1);
        for (Ally a : list(m)) a.stage = Frame.Stage.GRAVE;
        m.strays(List.of(new Errand.Stray(200, new V3(4, 20, 0), V3.ZERO, Errand.Stray.State.FALLS, 0, Contact.NOBODY)), true);
        m.tick(owner(Wearer.PLAIN), 24, 0);
        assertEquals(0, count(m, Job.Kind.CATCH));
    }

    @Test void oneWithChargeGivesToOneWithout() {
        SquadMind m = squad(3);
        Ally dry = list(m).get(1);
        dry.endurance = 20;
        m.tick(owner(Wearer.PLAIN), 24, 0);
        assertEquals(1, count(m, Job.Kind.FEED));
        assertNotEquals(Job.Kind.FEED, dry.job().kind());
        Ally by = m.squad().stream().filter(a -> a.job().kind() == Job.Kind.FEED).findFirst().orElseThrow();
        assertEquals(dry.id, by.job().on());
        // it goes on until there is enough, not until there is hardly any
        dry.endurance = Errand.SHORT + 10;
        for (int t = 1; t < 60; t++) m.tick(owner(Wearer.PLAIN), 24, t);
        assertEquals(Job.Kind.FEED, by.job().kind());
        dry.endurance = Errand.ENOUGH + 5;
        for (int t = 60; t < 160; t++) m.tick(owner(Wearer.PLAIN), 24, t);
        assertNotEquals(Job.Kind.FEED, by.job().kind());
    }

    @Test void whoHasNothingToSpareDoesNotOffer() {
        SquadMind m = squad(3);
        Ally dry = list(m).get(1);
        dry.endurance = 20;
        for (Ally a : m.squad()) a.gives = false;
        m.tick(owner(Wearer.PLAIN), 24, 0);
        assertEquals(0, count(m, Job.Kind.FEED));
        list(m).get(2).gives = true;
        for (int t = 1; t < 30; t++) m.tick(owner(Wearer.PLAIN), 24, t);
        assertEquals(Job.Kind.FEED, list(m).get(2).job().kind());
    }

    @Test void theWatchTakesTurns() {
        SquadMind m = squad(3);
        List<Integer> had = new ArrayList<>();
        int most = 0;
        for (long t = 0; t < 3600; t++) {
            m.strays(List.of(), true);
            m.tick(owner(Wearer.PLAIN), 24, t);
            most = Math.max(most, (int) count(m, Job.Kind.PICKET));
            for (Ally a : m.squad()) if (a.job().kind() == Job.Kind.PICKET && !had.contains(a.id)) had.add(a.id);
            if (t < Errand.CALM) assertEquals(0, count(m, Job.Kind.PICKET), "not at once");
        }
        assertEquals(1, most);
        assertEquals(3, had.size(), "everybody had a turn");
    }

    @Test void noWatchUnderARoof() {
        SquadMind m = squad(3);
        m.strays(List.of(), false);
        for (long t = 0; t < 1200; t++) { m.strays(List.of(), false); m.tick(owner(Wearer.PLAIN), 24, t); assertEquals(0, count(m, Job.Kind.PICKET)); }
    }

    // ---- the suit of the owner

    @Test void bareRisesToTheDarkAndFallsAfterIt() {
        double last = 0;
        for (int left = 60; left >= 0; left -= 5) { double b = suit(Wearer.Stage.WANES, left).bare(); assertTrue(b >= last && b < 1); last = b; }
        assertEquals(1, suit(Wearer.Stage.DARK, 200).bare());
        assertTrue(suit(Wearer.Stage.WAKES, 0).bare() < 0.5);
        assertEquals(0, Wearer.PLAIN.bare());
        assertTrue(new Wearer(Wearer.Stage.STEADY, 0, 0.01, false, Wearer.Doing.REST).bare() >= 0.5, "an empty suit protects nobody");
    }

    @Test void moreStayWithAnOwnerWhoIsDark() {
        int[] near = new int[2];
        for (int d = 0; d < 2; d++) {
            SquadMind m = squad(4);
            Owner o = owner(d == 0 ? Wearer.PLAIN : suit(Wearer.Stage.DARK, 200));
            for (long t = 0; t < 30; t++) {
                for (int i = 0; i < 5; i++) m.picture.see(i + 1, zombie(new V3(12 + i, 20, i * 2 - 4), i < 2 ? Owner.ID : Contact.NOBODY), 100, t);
                m.tick(o, 24, t);
            }
            for (Ally a : m.squad()) if (a.job().kind() == Job.Kind.ESCORT || a.job().kind() == Job.Kind.GUARD || a.job().kind().fights() && a.job().why() != Job.Why.NEAR) near[d]++;
        }
        assertTrue(near[1] >= near[0], near[0] + " then " + near[1]);
    }

    @Test void theHiddenAreNotGivenAway() {
        SquadMind m = squad(3);
        Owner o = owner(new Wearer(Wearer.Stage.STEADY, 0, 1, true, Wearer.Doing.TRAVEL));
        for (long t = 0; t < 60; t++) {
            m.picture.see(1, zombie(new V3(10, 20, 0), Contact.NOBODY), 100, t);
            m.tick(o, 24, t);
            assertTrue(m.squad().stream().noneMatch(a -> a.job().kind().fights()), "at " + t);
        }
    }

    @Test void oneWithoutALinkIsNotSentAway() {
        SquadMind m = squad(2);
        Ally cut = list(m).get(0);
        cut.linked = false;
        for (long t = 0; t < 60; t++) {
            for (int i = 0; i < 4; i++) m.picture.see(i + 1, zombie(new V3(15, 20, i * 3), Contact.NOBODY), 101, t);
            m.tick(owner(Wearer.PLAIN), 24, t);
            assertFalse(cut.job().kind().fights(), "nobody tells it of what stands far off");
        }
    }

    // ---- the formation

    private static Wing.Moves moves(V3 at, V3 vel, V3 look) { return new Wing.Moves(at, vel, look, 0, vel.len() < 0.02, false, false, 1); }

    @Test void aTurnSwingsTheFormationAndDoesNotThrowIt() {
        Wing w = new Wing();
        V3 at = new V3(0, 60, 0), v = new V3(0, 0, 2);
        V3[] was = new V3[6], before = new V3[6];
        double jolt = 0;
        for (int t = 0; t < 160; t++) {
            if (t == 80) v = new V3(2, 0, 0);
            at = at.add(v);
            w.step(moves(at, v, v.unit()), Wearer.PLAIN, 6);
            for (int i = 0; i < 6; i++) {
                V3 p = w.place(i);
                if (t > 2) jolt = Math.max(jolt, p.sub(was[i]).sub(was[i].sub(before[i])).len());
                before[i] = was[i];
                was[i] = p;
            }
        }
        assertTrue(jolt < 3.2, "the owner alone changes their speed by 2.8 in a tick; the places by " + jolt);
        assertTrue(w.axis().dot(new V3(1, 0, 0)) > 0.999);
    }

    @Test void theFormationDoesNotFollowEveryGlance() {
        Wing w = new Wing();
        V3 at = new V3(0, 60, 0);
        for (int t = 0; t < 40; t++) w.step(moves(at, V3.ZERO, new V3(0, 0, 1)), Wearer.PLAIN, 4);
        V3 axis = w.axis();
        for (int t = 0; t < 200; t++) w.step(moves(at, V3.ZERO, new V3(Math.sin(t * 0.3) * 0.8, 0, 1).unit()), Wearer.PLAIN, 4);
        assertEquals(0, axis.dist(w.axis()), 1.0E-9);
    }

    @Test void whoLeavesTheFormationKeepsAPlaceThatMoves() {
        Wing w = new Wing();
        V3 v = new V3(0, 0, 2), at = new V3(0, 60, 0);
        for (int t = 0; t < 80; t++) w.step(moves(at = at.add(v), v, v.unit()), Wearer.PLAIN, 3, 3, Terrain.OPEN);
        for (int t = 0; t < 120; t++) {      // two of the three have something else to do now, and may want their place all the same
            w.step(moves(at = at.add(v), v, v.unit()), Wearer.PLAIN, 1, 3, Terrain.OPEN);
            for (int i = 0; i < 3; i++) assertTrue(w.place(i).dist(at) < 16, "place " + i + " stays behind: " + w.place(i).dist(at));
        }
        for (int t = 0; t < 80; t++) w.step(moves(at = at.add(v), v, v.unit()), Wearer.PLAIN, 1, 1, Terrain.OPEN);
        assertTrue(w.place(2).dist(at) < 16, "nobody has it: it is reckoned from where the owner is, not from where it was");
    }

    @Test void theCoronaIsShutWhenTheSuitGoesDark() {
        Wing w = new Wing();
        V3 at = new V3(0, 60, 0), look = new V3(0, 0, 1);
        for (int t = 0; t < 100; t++) w.step(moves(at, V3.ZERO, look), suit(Wearer.Stage.SURGE, 160 - t), 5);
        assertEquals(1, w.corona());
        assertEquals(Wing.WIDE, w.radius(), 0.01);
        for (int t = 60; t > 0; t--) w.step(moves(at, V3.ZERO, look), suit(Wearer.Stage.WANES, t), 5);
        assertTrue(w.radius() < Wing.SHUT + 0.4, "" + w.radius());
        for (int i = 0; i < 5; i++) for (int j = 0; j < i; j++) assertTrue(w.place(i).dist(w.place(j)) > 1.2, i + " and " + j);
        for (int t = 0; t < 60; t++) w.step(moves(at, V3.ZERO, look), Wearer.PLAIN, 5);
        assertEquals(0, w.corona());
    }

    @Test void theCoronaLeavesTheViewFree() {
        V3 at = new V3(0, 60, 0), look = new V3(0, 0, 1);
        for (int n = 1; n <= 6; n++) for (int i = 0; i < n; i++) for (double r : new double[] {Wing.SHUT, 4, Wing.WIDE}) for (double phase = 0; phase < 6.3; phase += 0.1) {
            V3 p = Shape.corona(at, look, i, n, r, phase).sub(at).flat();
            assertTrue(p.unit().dot(look) < Math.cos(0.5), n + ": " + i + " at " + r + ", " + phase + " stands in the view");
        }
    }

    /** Open air, and from x = 60 to 140 a cleft {@code half} blocks to each side of z = 0, {@code high} blocks over y = 60. */
    private static Terrain cleft(double half, double high) {
        return new Terrain() {
            private boolean free(V3 p) { return p.x() < 60 || p.x() > 140 || Math.abs(p.z()) < half - 0.3 && p.y() < 60 + high - 1.8 && p.y() >= 59.9; }
            @Override public double sweep(V3 feet, V3 dir, double far) { double d = 0; while (d < far && free(feet.mad(dir, Math.min(far, d + 0.1)))) d += 0.1; return Math.min(far, d); }
            @Override public boolean sees(V3 a, V3 b) { return true; }
            @Override public boolean fits(V3 feet) { return free(feet); }
            @Override public double above(V3 feet, double far) { return feet.x() < 60 || feet.x() > 140 ? far : Math.max(0, Math.min(far, 60 + high - 1.8 - feet.y())); }
            @Override public double below(V3 feet, double far) { return far; }
        };
    }

    @Test void betweenWallsTheFormationFoldsAndOpensAgain() {
        for (double high : new double[] {30, 2.6}) {
            Terrain ground = cleft(1.6, high);
            Wing w = new Wing();
            V3 v = new V3(1.4, 0, 0);
            double out = 0;
            for (int t = 0; t < 180; t++) {
                V3 at = new V3(t * 1.4, 60, 0);
                w.step(new Wing.Moves(at, v, v.unit(), 0, false, false, false, 1), Wearer.PLAIN, 6, ground);
                for (int i = 0; i < 6; i++) {
                    V3 p = w.place(i);
                    if (p.x() > (high < 3 ? 68 : 62) && p.x() < 138) assertTrue(ground.fits(p), "place " + i + " is in the wall at " + p + " under " + high);
                    for (int j = 0; j < i; j++) assertTrue(t < 30 || p.dist(w.place(j)) > 1.2, "places " + i + " and " + j + " are one at tick " + t + " under " + high);
                    if (t == 170) out = Math.max(out, Math.abs(p.z()));
                }
            }
            assertTrue(out > 3, "it opens again behind them: " + out);
        }
    }

    @Test void roundABendTheyFlyTheBend() {
        Wing w = new Wing();
        java.util.List<V3> way = new java.util.ArrayList<>();
        V3 at = new V3(0, 60, 0);
        double worst = 0;
        for (int t = 0; t < 200; t++) {
            double a = Math.max(0, Math.min(Math.PI / 2, (t - 80) * 0.04));
            V3 v = new V3(Math.cos(a), 0, Math.sin(a)).mul(1.5);
            at = at.add(v);
            way.add(at);
            w.step(moves(at, v, v.unit()), Wearer.PLAIN, 6);
            if (t < 60) continue;
            for (int i = 0; i < 6; i++) {
                double near = 1e9;
                for (V3 p : way) near = Math.min(near, p.dist(w.place(i)));
                worst = Math.max(worst, near);
            }
        }
        assertTrue(worst < 5.8, "blocks off the way the owner flew: " + worst);
    }

    @Test void nothingIsLostToNumbersThatAreNone() {
        Wing w = new Wing();
        for (int t = 0; t < 50; t++) w.step(moves(V3.ZERO, t % 2 == 0 ? new V3(0, 3.9, 0) : new V3(0, -3.9, 0), new V3(0, 1, 0)), Wearer.PLAIN, 6);
        for (int i = 0; i < 6; i++) { V3 p = w.place(i); assertTrue(Double.isFinite(p.x() + p.y() + p.z())); }
    }

    // ---- the service of a suit

    private static Logbook flown() {
        Logbook b = new Logbook(17, 42, -99L);
        b.add(Logbook.Count.SORTIES, 3);
        b.add(Logbook.Count.KILLS, 31);
        b.mark(Logbook.Kind.COMMISSIONED, 0, 42);
        b.mark(Logbook.Kind.CAUGHT, 9, 50);
        b.rest(new Logbook.Rest(1234L, new Frame().worn(Frame.Part.LEFT, 0.8).pack(), 0.4, new long[] {Long.MIN_VALUE / 2, 7, 0, 99}));
        return b;
    }

    @Test void aServiceIsReadAsItWasWritten() {
        Logbook a = flown(), b = Logbook.unpack(a.pack());
        assertEquals(17, b.number());
        assertEquals(42, b.day());
        assertEquals(-99L, b.temper());
        for (Logbook.Count c : Logbook.Count.values()) assertEquals(a.get(c), b.get(c));
        assertEquals(a.marks(), b.marks());
        assertEquals(new Logbook.Mark(Logbook.Kind.CAUGHT, 9, 50), b.marks().get(0));
        assertEquals(a.rest().at(), b.rest().at());
        assertEquals(a.rest().wear(), b.rest().wear());
        assertEquals(0.4, b.rest().health(), 1.0E-3);
        assertArrayEquals(a.rest().clocks(), b.rest().clocks());
        assertArrayEquals(a.pack(), b.pack());
    }

    /** Whatever a world or another version has there: no number of it throws, and what is known is read. */
    @Test void aServiceThatIsCutOffOrStrangeDoesNoHarm() {
        long[] whole = flown().pack();
        for (int n = 0; n <= whole.length; n++) {
            Logbook b = Logbook.unpack(java.util.Arrays.copyOf(whole, n));
            if (n >= 5) assertEquals(17, b.number());
            else assertNull(b);
        }
        assertNull(Logbook.unpack(null));
        Random r = new Random(3);
        for (int i = 0; i < 20_000; i++) {
            long[] v = whole.clone();
            for (int k = 0; k < 3; k++) v[r.nextInt(v.length)] = r.nextInt(4) == 0 ? r.nextLong() : r.nextInt(64) - 8;
            Logbook b = Logbook.unpack(v);
            if (b == null) continue;
            assertTrue(b.marks().size() <= Logbook.MARKS && b.get(Logbook.Count.KILLS) >= 0);
            assertNotNull(Logbook.unpack(b.pack()));
        }
    }

    /** A version that counts more: what this one knows of it is in its place. */
    @Test void aServiceOfALaterVersionIsStillRead() {
        long[] v = flown().pack();
        int n = Logbook.Count.values().length;
        long[] later = new long[v.length + 2];
        System.arraycopy(v, 0, later, 0, 5 + n);
        later[0] = Logbook.VERSION + 1;
        later[4] = n + 2;
        System.arraycopy(v, 5 + n, later, 7 + n, v.length - 5 - n);
        Logbook b = Logbook.unpack(later);
        assertEquals(31, b.get(Logbook.Count.KILLS));
        assertEquals(2, b.marks().size());
        assertEquals(1234L, b.rest().at());
    }

    @Test void itsFirstDayStaysWhenOldThingsAreForgotten() {
        Logbook b = flown();
        for (int i = 0; i < 40; i++) b.mark(Logbook.Kind.DOWNED, 0, 100 + i);
        assertEquals(Logbook.MARKS, b.marks().size());
        assertEquals(Logbook.Kind.COMMISSIONED, b.marks().get(Logbook.MARKS - 1).kind());
        assertEquals(139, b.marks().get(0).day());
        assertTrue(b.pack().length < 60, "numbers a suit carries: " + b.pack().length);
    }

    @Test void aLifeLeansASuitALittleAndNoMore() {
        Trait born = Trait.of(Kit.Suit.NANO, Kit.Core.SOLAR, 5);
        assertEquals(born, born.grown(null));
        assertEquals(born, born.grown(new Logbook(1, 0, 5)));
        Logbook often = new Logbook(1, 0, 5), saver = new Logbook(2, 0, 5), all = new Logbook(3, 0, 5);
        often.add(Logbook.Count.DOWNS, 12);
        saver.add(Logbook.Count.MATES, 12);
        for (Logbook.Count c : Logbook.Count.values()) all.add(c, Integer.MAX_VALUE);
        assertTrue(born.grown(often).boldness() < born.boldness() && born.grown(often).guile() > born.guile());
        assertTrue(born.grown(saver).loyalty() > born.loyalty());
        for (Logbook b : List.of(often, saver, all)) {
            Trait t = born.grown(b);
            assertTrue(Math.abs(t.boldness() - born.boldness()) <= Trait.GROWN + 1.0E-9 && Math.abs(t.loyalty() - born.loyalty()) <= Trait.GROWN + 1.0E-9
                && Math.abs(t.patience() - born.patience()) <= Trait.GROWN + 1.0E-9 && Math.abs(t.guile() - born.guile()) <= Trait.GROWN + 1.0E-9
                && Math.abs(t.verve() - born.verve()) <= Trait.GROWN + 1.0E-9, t + " from " + born);
        }
    }

    @Test void aSuitIsFitWhenItSaysSo() {
        for (double w = 0; w <= 1; w += 0.05) {
            int packed = new Frame().worn(Frame.Part.CORE, w).worn(Frame.Part.EYES, w / 2).pack(), wait = Frame.untilFit(packed);
            assertTrue(Frame.of(Frame.rested(packed, wait)).most() <= Frame.FIT + 0.02, w + " after " + wait);
            if (wait > 60) assertTrue(Frame.of(Frame.rested(packed, wait - 60)).most() > Frame.FIT - 0.02, "it waits too long for " + w);
        }
        assertEquals(0, Frame.untilFit(0));
    }

    // ---- a person who falls

    private static final FlightLaw.Limits RUSH = Tow.rush(new FlightLaw.Limits(Kit.PLAIN.top(), Kit.PLAIN.thrust(), Kit.PLAIN.brake(), Kit.PLAIN.side()));

    /** From where a Wingman flies with its owner, it is there before the ground of every fall that kills. */
    @Test void fromItsPlaceItReachesAFallThatWouldKill() {
        for (int height = 24; height <= 200; height += 8) for (double off = 2; off <= 12; off += 2) {
            V3 at = new V3(0, height, 0), fall = new V3(0.2, -0.5, 0);
            Fall.Meet m = Fall.meet(new V3(off, height + 1, off / 2), V3.ZERO, RUSH, at, fall, Fall.Law.PLAYER, 0, 1.8, Fall.AHEAD);
            assertNotNull(m, height + " blocks, from " + off);
            // and the two stop before the ground: the speed when it has hold, slowed tick by tick
            double vy = m.vel().y() , y = m.at().y();
            while (vy < 0 && y > 0) { vy = Tow.slowed(vy); y += vy; }
            assertTrue(Tow.height(vy) < 8, height + " blocks, from " + off + ": what is left is a fall of " + Tow.height(vy));
        }
    }

    @Test void oneThatIsTooFarIsNotSaidToMeet() {
        assertNull(Fall.meet(new V3(60, 5, 0), V3.ZERO, RUSH, new V3(0, 24, 0), new V3(0, -1.5, 0), Fall.Law.PLAYER, 0, 1.8, Fall.AHEAD));
    }

    @Test void aHeldFallIsSlowedNotSwitchedOff() {
        double vy = -3, y = 0;
        int ticks = 0;
        while (vy < 0) { vy = Tow.slowed(vy); y += vy; ticks++; }
        assertTrue(ticks >= 6 && ticks <= 9 && y < -6 && y > -14, ticks + " ticks, " + y);
        assertEquals(0, Tow.height(0.02));
        assertTrue(Tow.height(-3) > 40);
    }
}
