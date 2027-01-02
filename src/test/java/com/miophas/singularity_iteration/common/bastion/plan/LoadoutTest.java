// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Loadout.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A loadout finds the right pieces, never takes what it must not, and says why something is missing. */
class LoadoutTest {
    static Asset a(long id, String type, String family, double charge, boolean treasured, String... traits) { return new Asset(id, type, family, Set.of(traits), charge, 1, treasured, 1); }
    static Want w(long piece, String type, String family, Swap swap, String... needs) { return new Want(piece, type, family, Set.of(needs), .5, swap, true); }

    @Test void oneDrillIsInManyLoadouts() {
        List<Asset> all = List.of(a(1, "drill", "pickaxe", 1, false), a(2, "saber", "sword", 1, false));
        for (String n : new String[]{"mine", "build", "travel"}) {
            Fit f = new Loadout(n, List.of(w(1, "drill", "pickaxe", Swap.THIS))).fit(all, x -> Use.FREE);
            assertTrue(f.complete());
            assertEquals(1, f.picks().get(0).asset().id());
        }
    }

    private static Pick one(Want w, Asset... all) { return new Loadout("x", List.of(w)).fit(List.of(all), x -> Use.FREE).picks().get(0); }

    @Test void whatIsTreasuredIsOnlyOffered() {
        Asset mine = a(5, "drill", "pickaxe", 1, true, "silk_touch");
        for (Swap s : Swap.values()) for (String[] needs : new String[][]{{}, {"silk_touch"}}) {
            Pick p = one(w(0, "drill", "pickaxe", s, needs), mine);
            assertNull(p.asset(), s + " took it");
            assertEquals(Gap.ASK_FIRST, p.gap());
            assertEquals(5, p.ask().id());
        }
        assertEquals(5, one(w(5, "drill", "pickaxe", Swap.THIS), mine).asset().id(), "asked for by itself");
        assertFalse(one(w(5, "drill", "pickaxe", Swap.THIS), mine).standIn());
    }

    /** Reported on 2027-01-02: 11 is not there, and 22, which its owner treasures, came instead of it because both are enchanted with efficiency. */
    @Test void theSameEnchantmentIsNoPermission() {
        var traits = Set.of("minecraft:efficiency");
        var want = new Loadout.Want(11, "drill", "", traits, 0, Loadout.Swap.SAME, false);
        var spare = new Asset(22, "drill", "", traits, 1, 1, true, 7);
        Pick p = new Loadout("test", List.of(want)).fit(List.of(spare), asset -> Loadout.Use.FREE).picks().get(0);
        assertNull(p.asset());
        assertEquals(Gap.ASK_FIRST, p.gap());
        assertEquals(22, p.ask().id());
        assertFalse(p.standIn());
        // the other way round: when its owner has named it, it comes, and nobody is told that it is the thing itself
        Pick named = new Loadout("test", List.of(want.spare(22, true))).fit(List.of(spare), asset -> Loadout.Use.FREE).picks().get(0);
        assertEquals(22, named.asset().id());
        assertTrue(named.standIn());
        assertNull(one(want.spare(22, true).spare(22, false), spare).asset(), "and no more when he takes that back");
    }

    private static Asset worked(long id, String type, int level) { return new Asset(id, type, "pickaxe", Map.of("efficiency", level), 1, 1, Nature.Care.WORKED, 1); }

    private static Want able(Swap s, int level) { return new Want(1, "drill", "pickaxe", Map.of("efficiency", level), 0, s, true, Set.of()); }

    @Test void anEnchantedOneComesOnlyIfAllEnchantedOnesMayAndIsAsGood() {
        for (Swap s : new Swap[]{Swap.THIS, Swap.SAME, Swap.LIKE}) assertNull(one(able(s, 3), worked(2, "drill", 5)).asset(), s + " took it");
        assertEquals(2, one(able(Swap.ABLE, 3), worked(2, "drill", 5)).asset().id());
        assertEquals(2, one(able(Swap.ABLE, 3), worked(2, "other", 3)).asset().id());
        Pick low = one(able(Swap.ABLE, 5), worked(2, "drill", 3));
        assertNull(low.asset(), "efficiency 3 is not efficiency 5");
        assertEquals(Gap.NOT_OWNED, low.gap());
        assertNull(one(able(Swap.ABLE, 3), new Asset(2, "drill", "pickaxe", Map.of("efficiency", 5), 1, 1, Nature.Care.UNIQUE, 1)).asset(), "it has a name as well");
    }

    @Test void aPlainOneStandsInForAPlainOne() {
        Pick p = one(w(1, "drill", "pickaxe", Swap.SAME), a(2, "drill", "pickaxe", 1, false));
        assertEquals(2, p.asset().id());
        assertTrue(p.standIn());
        assertNull(one(w(1, "drill", "pickaxe", Swap.THIS), a(2, "drill", "pickaxe", 1, false)).asset(), "only this one");
        assertNull(one(w(1, "drill", "", Swap.LIKE), a(2, "lamp", "", 1, false)).asset(), "of two things that nobody knows a use for, one is not as good as the other");
        assertNull(one(w(1, "drill", "pickaxe", Swap.SAME), a(2, "drill", "pickaxe", .01, false)).asset(), "an empty one");
        assertNull(one(w(1, "drill", "pickaxe", Swap.SAME), new Asset(2, "drill", "pickaxe", Set.of(), 1, .02, false, 1)).asset(), "one that breaks at the next stroke");
        assertEquals(1, one(w(1, "drill", "pickaxe", Swap.SAME), a(1, "drill", "pickaxe", 0, true), a(2, "drill", "pickaxe", 1, false)).asset().id(), "the thing itself, empty or not");
    }

    @Test void onePieceIsNotPromisedTwice() {
        Asset mine = a(5, "drill", "pickaxe", 1, true), other = a(6, "drill", "pickaxe", 1, false);
        Fit f = new Loadout("x", List.of(w(5, "drill", "pickaxe", Swap.THIS), w(7, "drill", "pickaxe", Swap.SAME).spare(5, true))).fit(List.of(mine, other), x -> Use.FREE);
        assertEquals(5, f.picks().get(0).asset().id());
        assertEquals(6, f.picks().get(1).asset().id(), "its spare is wanted more by another wish");
        for (Use u : Use.values()) if (u != Use.FREE) assertNull(new Loadout("x", List.of(w(5, "drill", "pickaxe", Swap.THIS))).fit(List.of(mine), x -> u).picks().get(0).asset());
    }

    /** The place in the wall is kept for 22, which somebody has with him: 11 is not out, it is gone. */
    @Test void whatIsOutSpeaksForItselfOnly() {
        Asset ghost = new Asset(22, "drill", "", Set.of(), 1, 1, true, 7);
        assertEquals(Gap.NOT_OWNED, new Loadout("x", List.of(w(11, "drill", "", Swap.SAME))).fit(List.of(ghost), x -> Use.WORN).picks().get(0).gap());
        assertEquals(Gap.IN_USE, new Loadout("x", List.of(w(22, "drill", "", Swap.SAME))).fit(List.of(ghost), x -> Use.WORN).picks().get(0).gap());
        Pick p = new Loadout("x", List.of(w(22, "drill", "", Swap.THIS))).fit(List.of(ghost, a(3, "drill", "", 1, true)), x -> x.id() == 22 ? Use.WORN : Use.FREE).picks().get(0);
        assertEquals(Gap.IN_USE, p.gap());
        assertEquals(3, p.ask().id(), "and there is one that he may take himself");
    }

    @Test void aStandInMustDoTheWork() {
        List<Asset> all = List.of(a(2, "drill", "pickaxe", 1, false), a(3, "iridium_drill", "pickaxe", 1, false, "fortune"));
        Pick p = new Loadout("x", List.of(w(1, "drill", "pickaxe", Swap.LIKE, "fortune"))).fit(all, x -> Use.FREE).picks().get(0);
        assertEquals(3, p.asset().id());
        assertTrue(p.standIn());
        assertNull(new Loadout("x", List.of(w(1, "drill", "pickaxe", Swap.SAME, "fortune"))).fit(all, x -> Use.FREE).picks().get(0).asset());
    }

    @Test void itSaysWhy() {
        Asset worn = a(1, "drill", "pickaxe", 1, false);
        Loadout l = new Loadout("x", List.of(w(1, "drill", "pickaxe", Swap.THIS)));
        assertEquals(Gap.IN_USE, l.fit(List.of(worn), x -> Use.WORN).picks().get(0).gap());
        assertEquals(Gap.ON_ITS_WAY, l.fit(List.of(worn), x -> Use.MOVING).picks().get(0).gap());
        assertEquals(Gap.OUT_OF_REACH, l.fit(List.of(worn), x -> Use.ASLEEP).picks().get(0).gap());
        assertEquals(Gap.NOT_OWNED, l.fit(List.of(), x -> Use.FREE).picks().get(0).gap());
        assertEquals(Gap.WORN_OUT, l.fit(List.of(new Asset(1, "drill", "pickaxe", Set.of(), 1, 0, false, 1)), x -> Use.FREE).picks().get(0).gap());
        Fit two = new Loadout("x", List.of(w(0, "drill", "pickaxe", Swap.SAME), w(0, "drill", "pickaxe", Swap.SAME))).fit(List.of(worn), x -> Use.FREE);
        assertEquals(1, two.missing());
        assertTrue(two.picks().stream().anyMatch(p -> p.gap() == Gap.IN_USE));
    }

    /** A thousand random cupboards: no piece twice, nothing that was not allowed, and as many wishes met as can be. */
    @Test void alwaysAsManyAsPossible() {
        Random r = new Random(4);
        String[] types = {"a", "b", "c"}, traits = {"t", "u"};
        for (int k = 0; k < 1000; k++) {
            List<Asset> all = new ArrayList<>();
            for (int i = 0, n = r.nextInt(7); i < n; i++) { String t = types[r.nextInt(3)]; all.add(new Asset(i + 1, t, t.equals("c") ? "g" : "f", r.nextBoolean() ? Set.of() : Set.of(traits[r.nextInt(2)]), r.nextDouble(), r.nextInt(5) == 0 ? 0 : 1, r.nextInt(3) == 0, 1)); }
            List<Want> wants = new ArrayList<>();
            for (int i = 0, n = 1 + r.nextInt(4); i < n; i++) { String t = types[r.nextInt(3)]; wants.add(new Want(r.nextInt(4), t, t.equals("c") ? "g" : "f", r.nextBoolean() ? Set.of() : Set.of(traits[r.nextInt(2)]), .5, Swap.values()[r.nextInt(4)], true)); }
            Map<Long, Use> use = new java.util.HashMap<>();
            for (Asset x : all) use.put(x.id(), Use.values()[r.nextInt(5)]);
            Fit f = new Loadout("x", wants).fit(all, x -> use.get(x.id()));
            Set<Long> taken = new HashSet<>();
            for (Pick p : f.picks()) {
                if (p.asset() == null) { assertNotEquals(Gap.NONE, p.gap()); continue; }
                assertTrue(taken.add(p.asset().id()), "one piece for two wishes");
                assertEquals(Use.FREE, use.get(p.asset().id()));
                assertTrue(p.asset().id() == p.want().piece() || p.asset().traits().keySet().containsAll(p.want().needs().keySet()));
                assertTrue(!p.asset().treasured() || p.asset().id() == p.want().piece());
                assertTrue(p.asset().health() > 0);
            }
            assertEquals(most(wants, all, use, 0, new HashSet<>()), taken.size(), "round " + k);
        }
    }

    private static int most(List<Want> w, List<Asset> all, Map<Long, Use> use, int i, Set<Long> used) {
        if (i == w.size()) return 0;
        int best = most(w, all, use, i + 1, used);
        for (Asset a : all) {
            if (used.contains(a.id()) || use.get(a.id()) != Use.FREE) continue;
            Want x = w.get(i);
            if (!Loadout.allowed(x, a)) continue;
            used.add(a.id());
            best = Math.max(best, 1 + most(w, all, use, i + 1, used));
            used.remove(a.id());
        }
        return best;
    }
}
