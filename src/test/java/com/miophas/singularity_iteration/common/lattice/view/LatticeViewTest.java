// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.lattice.view.Entry.Pace;
import com.miophas.singularity_iteration.common.lattice.view.Groups.Thing;
import com.miophas.singularity_iteration.common.lattice.view.TagLayout.Place;
import com.miophas.singularity_iteration.common.lattice.view.TagLayout.Wish;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.482: the parts of the lattice view that know no game. */
class LatticeViewTest {
    // ------------------------------------------------------------------ the front
    @Test
    void theFirstTimeIsSlowAndAFightIsFast() {
        var e = new Entry();
        e.open(1000, Entry.EVERYWHERE, false);
        assertEquals(Pace.FIRST, e.pace());
        assertEquals(0, e.front(1000, false));
        assertTrue(e.front(1400, false) < 3, "the first blocks can be read");
        assertEquals(Entry.EVERYWHERE, e.front(2600, false));
        e.shut(3000);
        assertFalse(e.isOpen());
        assertTrue(e.shows(3100));
        assertFalse(e.shows(3400));
        e.open(5000, Entry.EVERYWHERE, false);
        assertEquals(Pace.EVERY_DAY, e.pace());
        e.shut(9000);
        e.open(9900, Entry.EVERYWHERE, true);
        assertEquals(Pace.FIGHT, e.pace());
        assertEquals(1, e.amount(10150));
        e.end(true);
        e.open(20000, Entry.EVERYWHERE, false);
        assertEquals(Pace.FIRST, e.pace());
    }

    @Test
    void theFrontNeverJumpsWhenItTurnsRound() {
        var random = new Random(3);
        for (int run = 0; run < 200; run++) {
            var e = new Entry();
            long now = 10_000;
            e.open(now, Entry.EVERYWHERE, false);
            float last = e.amount(now);
            for (int i = 0; i < 60; i++) {
                now += random.nextInt(30);
                if (random.nextInt(6) == 0) { if (e.isOpen()) e.shut(now); else e.open(now, Entry.EVERYWHERE, random.nextBoolean()); }
                float k = e.amount(now);
                assertTrue(Math.abs(k - last) < .18F, last + " to " + k);
                last = k;
            }
        }
    }

    @Test
    void anInstrumentReadsOnlySoFar() {
        var e = new Entry();
        e.open(0, 24, false);
        for (long t = 0; t < 5000; t += 50) assertTrue(e.front(t, false) <= 24);
        assertEquals(24, e.front(5000, false));
        assertEquals(24, e.front(5000, true));
        // without flashes nothing runs, it only comes up
        e.end(false);
        e.open(10_000, 24, false);
        assertEquals(24, e.front(10_010, true));
        assertTrue(e.strength(10_010, true) < .1F);
        assertEquals(1, e.strength(20_000, true));
    }

    @Test
    void anOldReadingFades() {
        assertEquals(1, Entry.fresh(0, 3000));
        assertEquals(1, Entry.fresh(1500, 3000));
        assertEquals(.5F, Entry.fresh(2250, 3000), .01F);
        assertEquals(0, Entry.fresh(9000, 3000));
    }

    // ------------------------------------------------------------------ the words
    private static boolean apart(List<Place> places, Map<Object, Wish> by) {
        for (int i = 0; i < places.size(); i++) for (int j = 0; j < i; j++) {
            Place a = places.get(i), b = places.get(j);
            Wish v = by.get(a.key()), w = by.get(b.key());
            if (a.x() < b.x() + w.wide() && a.x() + v.wide() > b.x() && a.y() < b.y() + w.high() && a.y() + v.high() > b.y()) return false;
        }
        return true;
    }

    @Test
    void wordsDoNotLieOnEachOtherOnTheCrosshairOrOutside() {
        var random = new Random(1);
        for (int run = 0; run < 300; run++) {
            List<Wish> wishes = new ArrayList<>();
            Map<Object, Wish> by = new HashMap<>();
            for (int i = 0; i < 60; i++) {
                var w = new Wish(i, random.nextFloat() * 640, random.nextFloat() * 360, 40 + random.nextInt(90), 20 + random.nextInt(50), random.nextFloat());
                wishes.add(w);
                by.put(i, w);
            }
            var places = new TagLayout().place(wishes, 640, 360, 12, 12, 1000 + run);
            assertTrue(places.size() <= 12 && places.size() >= 6, places.size() + " found room");
            assertTrue(apart(places, by));
            for (Place p : places) {
                Wish w = by.get(p.key());
                assertTrue(p.x() >= -.01F && p.y() >= -.01F && p.x() + w.wide() <= 640.01F && p.y() + w.high() <= 360.01F);
                assertFalse(p.x() < 332 && p.x() + w.wide() > 308 && p.y() < 192 && p.y() + w.high() > 168, "on the crosshair");
            }
        }
    }

    @Test
    void theMoreImportantChoosesFirst() {
        var wishes = List.of(new Wish("far", 300, 100, 120, 40, 5), new Wish("looked at", 302, 101, 120, 40, 0));
        var places = new TagLayout().place(wishes, 640, 360, 0, 1, 5);
        assertEquals("looked at", places.getFirst().key());
        assertEquals(0, places.getFirst().slot());
    }

    @Test
    void wordsStayWhereTheyAre() {
        var layout = new TagLayout();
        var random = new Random(7);
        Map<Object, Integer> slots = new HashMap<>();
        int moved = 0;
        for (int frame = 0; frame < 300; frame++) {
            List<Wish> wishes = new ArrayList<>();
            // six things that tremble by less than two points, as they do while one stands and breathes
            for (int i = 0; i < 6; i++) wishes.add(new Wish(i, 120 + 75 * i + random.nextFloat() * 1.5F, 150 + 12 * (i % 3) + random.nextFloat() * 1.5F, 90, 30, i));
            for (Place p : layout.place(wishes, 640, 360, 10, 12, 16L * frame + 1)) {
                Integer was = slots.put(p.key(), p.slot());
                if (was != null && was != p.slot()) moved++;
            }
        }
        assertEquals(0, moved);
    }

    @Test
    void wordsGlideToANewPlace() {
        var layout = new TagLayout();
        layout.place(List.of(new Wish("a", 300, 200, 80, 30, 1)), 640, 360, 0, 9, 1);
        var at = layout.place(List.of(new Wish("a", 300, 200, 80, 30, 1)), 640, 360, 0, 9, 20).getFirst();
        // something more important takes its place
        var both = List.of(new Wish("b", 301, 200, 80, 30, 0), new Wish("a", 300, 200, 80, 30, 1));
        float x = at.x();
        for (int t = 1; t < 60; t++) {
            Place p = layout.place(both, 640, 360, 0, 9, 20 + 16L * t).stream().filter(q -> q.key().equals("a")).findFirst().orElseThrow();
            assertTrue(Math.abs(p.x() - x) < 25, "a step of " + (p.x() - x));
            x = p.x();
        }
        assertEquals(300 - 14 - 80, x, .5F);
    }

    @Test
    void theEdgePointsToWhatIsOutside() {
        assertArrayEquals(new float[] {630, 180, 0}, TagLayout.edge(5000, 0, false, 640, 360, 10), .01F);
        assertEquals(10, TagLayout.edge(-5000, 3, false, 640, 360, 10)[0], .01F);
        float[] behind = TagLayout.edge(100, 0, true, 640, 360, 10);
        assertEquals(10, behind[0], .01F);
        assertEquals(350, TagLayout.edge(0, 0, true, 640, 360, 10)[1], .01F);
    }

    // ------------------------------------------------------------------ what is far
    @Test
    void whatIsFarIsToldTogetherAndWhatStandsLonger() {
        List<Thing> things = new ArrayList<>();
        for (int i = 0; i < 14; i++) things.add(new Thing(40.5 + i % 7, 64.5, 5.5 + i / 7, i == 0 ? 1 : 0, i < 2));
        things.add(new Thing(3, 64, 3, 0, false));
        var told = Groups.of(things, 0, 64, 0);
        assertEquals(1, told.groups().stream().filter(g -> g.count() > 2).count());
        var group = told.groups().getFirst();
        assertEquals(0, group.kind());
        // the two that stand are nearer than 44 and keep their own sign
        assertEquals(List.of(0, 1, 14), told.single());
        assertEquals(12, group.count());
        assertFalse(group.mixed());
        assertEquals(0, group.standing());
    }

    @Test
    void groupsDoNotChangeWhileOneWalks() {
        List<Thing> things = new ArrayList<>();
        var random = new Random(5);
        for (int i = 0; i < 400; i++) things.add(new Thing(-200 + random.nextInt(60), 60 + random.nextInt(20), -200 + random.nextInt(60), 0, false));
        var a = Groups.of(things, 0, 64, 0);
        for (double d = 0; d < 20; d += .7) assertEquals(a.groups(), Groups.of(things, d, 64, -d).groups());
        assertEquals(400, a.groups().stream().mapToInt(Groups.Group::count).sum());
    }

    // ------------------------------------------------------------------ the names
    @Test
    void theShaderFindsEachBlock() {
        var names = new Names();
        names.begin(-3.2, 70.9, 1000.5);
        names.add(-5, 71, 1003, 255, false);
        names.add(-5, 72, 1003, 200, true);
        names.add(-5, 72, 1003, 255, false);
        names.add(500, 72, 1003, 255, true);
        names.add(-8, 64.2, 990, -6, 65, 991.5, 128, false);
        assertTrue(names.end());
        int seen = 0;
        for (int px = 0; px < Names.PICTURE; px++) for (int py = 0; py < Names.PICTURE; py++) if ((names.point(px, py) & 0xFFFF) != 0) seen++;
        assertEquals(2 + 2 * 1 * 2, seen);
        int i = -5 - names.x0(), j = 72 - names.y0(), k = 1003 - names.z0();
        assertEquals(0xFF00FFFF, names.point(i + 64 * (j % 8), k + 64 * (j / 8)));
        assertTrue(i > 16 && i < 48 && j > 16 && j < 48 && k > 16 && k < 48, "the eye is in the middle");
        // the same again is no news; a step of one block neither
        names.begin(-3.9, 70.9, 1001.5);
        names.add(-5, 71, 1003, 255, false);
        names.add(-5, 72, 1003, 255, true);
        names.add(-8, 64.2, 990, -6, 65, 991.5, 128, false);
        assertFalse(names.end());
    }

    // ------------------------------------------------------------------ how much is drawn
    @Test
    void slowPicturesCostDetailButASingleOneDoesNot() {
        var w = new Detail.Watch();
        w.start(Detail.FULL);
        for (int i = 0; i < 1000; i++) assertFalse(w.frame(i % 50 == 0 ? 120 : 12));
        assertFalse(w.frame(3000));
        int steps = 0;
        for (int i = 0; i < 1000; i++) if (w.frame(40)) steps++;
        assertEquals(2, steps);
        assertEquals(Detail.LEAN, w.now());
        for (int i = 0; i < 5000; i++) w.frame(5);
        assertEquals(Detail.LEAN, w.now());
    }
}
