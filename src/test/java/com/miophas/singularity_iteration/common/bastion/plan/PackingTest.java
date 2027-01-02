// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Pick;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Swap;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Use;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Want;
import com.miophas.singularity_iteration.common.bastion.plan.Nature.Care;
import com.miophas.singularity_iteration.common.bastion.plan.Packing.Next;
import com.miophas.singularity_iteration.common.bastion.plan.Packing.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** One click changes one thing, says before what it will be, and never gives away what somebody treasures. */
class PackingTest {
    private static Asset plain(long id, String type) { return new Asset(id, type, "pickaxe", Map.of(), 1, 1, Care.PLAIN, 1); }
    private static Asset worked(long id, int level) { return new Asset(id, "drill", "pickaxe", Map.of("efficiency", level), 1, 1, Care.WORKED, 1); }

    private static List<Pick> picks(List<Want> kit, List<Asset> all, Function<Asset, Use> use) { return new Loadout("", kit).fit(all, use).picks(); }

    /** The steps that clicks on {@code a} go through until the list is as it was. */
    private static List<Step> round(Asset a) {
        List<Step> out = new ArrayList<>();
        List<Want> kit = List.of();
        do {
            Next n = Packing.next(kit, a, picks(kit, List.of(a), x -> Use.FREE));
            out.add(n.step());
            kit = Packing.done(kit, a, n);
        } while (!kit.isEmpty() && out.size() < 20);
        return out;
    }

    @Test void oneClickIsEnoughAndTheLastOneTakesItBack() {
        assertEquals(List.of(Step.JOIN, Step.LIKE, Step.ONLY, Step.LEAVE), round(plain(1, "drill")));
        assertEquals(List.of(Step.JOIN, Step.ONLY, Step.LEAVE), round(new Asset(1, "lamp", "", Map.of(), 1, 1, Care.PLAIN, 1)), "nobody knows what it is good for");
        assertEquals(List.of(Step.JOIN, Step.ABLE, Step.LEAVE), round(worked(1, 3)));
        assertEquals(List.of(Step.JOIN, Step.LEAVE), round(new Asset(1, "drill", "pickaxe", Map.of(), 1, 1, Care.UNIQUE, 1)), "it has a name: there is no other one");
    }

    @Test void theFirstClickProtectsWhatIsHisOwn() {
        assertEquals(Swap.SAME, Packing.done(List.of(), plain(1, "drill"), new Next(Step.JOIN, null)).getFirst().swap());
        assertEquals(Swap.THIS, Packing.done(List.of(), worked(1, 3), new Next(Step.JOIN, null)).getFirst().swap());
    }

    @Test void oneThatIsOutMayBeStoodInFor() {
        Asset mine = worked(1, 3), ghost = new Asset(1, "drill", "", Map.of(), 1, 1, Care.UNIQUE, 1), other = worked(2, 5);
        List<Want> kit = List.of(Want.of(mine));
        List<Pick> now = picks(kit, List.of(ghost, other), a -> a == ghost ? Use.WORN : Use.FREE);
        Next n = Packing.next(kit, other, now);
        assertEquals(Step.SPARE, n.step());
        List<Want> after = Packing.done(kit, other, n);
        assertEquals(1, after.size());
        assertEquals(2, picks(after, List.of(ghost, other), a -> a == ghost ? Use.WORN : Use.FREE).getFirst().asset().id(), "and now it comes");
        assertEquals(1, picks(after, List.of(mine, other), a -> Use.FREE).getFirst().asset().id(), "but not when the thing itself is there");
        Next back = Packing.next(after, other, List.of());
        assertEquals(Step.UNSPARE, back.step());
        assertEquals(kit, Packing.done(after, other, back));
    }

    @Test void oneThatIsLostIsReplacedForGood() {
        List<Want> kit = List.of(Want.of(worked(1, 3)).slot(4), Want.of(plain(7, "saw")));
        Asset other = worked(2, 5);
        List<Pick> now = picks(kit, List.of(other, plain(7, "saw")), a -> Use.FREE);
        Next n = Packing.next(kit, other, now);
        assertEquals(Step.REPLACE, n.step());
        List<Want> after = Packing.done(kit, other, n);
        assertEquals(List.of(2L, 7L), after.stream().map(Want::piece).toList(), "at the same place of the list");
        assertEquals(4, after.getFirst().slot());
    }

    @Test void aFullListMakesRoomOnlyForWhatIsLost() {
        List<Want> kit = new ArrayList<>();
        List<Asset> all = new ArrayList<>();
        for (int i = 1; i <= Packing.MOST; i++) { all.add(plain(i, "tool" + i)); kit.add(Want.of(all.getLast()).swap(Swap.THIS)); }
        Asset more = new Asset(9, "lamp", "", Map.of(), 1, 1, Care.PLAIN, 1);
        Next full = Packing.next(kit, more, picks(kit, all, a -> Use.FREE));
        assertEquals(Step.FULL, full.step());
        assertEquals(kit, Packing.done(kit, more, full));
        all.remove(2);
        Next n = Packing.next(kit, more, picks(kit, all, a -> Use.FREE));
        assertEquals(Step.REPLACE, n.step());
        assertEquals(List.of(1L, 2L, 9L, 4L), Packing.done(kit, more, n).stream().map(Want::piece).toList());
    }

    @Test void oneThingIsInManyLists() {
        Asset a = plain(1, "drill");
        List<Want> mining = Packing.done(List.of(), a, new Next(Step.JOIN, null)), building = Packing.done(List.of(Want.of(plain(2, "saw"))), a, new Next(Step.JOIN, null));
        assertEquals(1, picks(mining, List.of(a), x -> Use.FREE).getFirst().asset().id());
        assertEquals(1, picks(building, List.of(a, plain(2, "saw")), x -> Use.FREE).getLast().asset().id());
    }

    /** Ten thousand clicks at random: never too many, never twice the same, and nothing that is somebody's own ever comes unnamed. */
    @Test void whateverIsClicked() {
        Random r = new Random(11);
        for (int k = 0; k < 200; k++) {
            List<Asset> all = new ArrayList<>();
            for (int i = 1; i <= 8; i++) all.add(new Asset(i, "t" + r.nextInt(3), r.nextBoolean() ? "f" : "", r.nextBoolean() ? Map.of() : Map.of("e", 1 + r.nextInt(3)), 1, 1, Care.values()[r.nextInt(3)], 1));
            List<Want> kit = List.of();
            for (int i = 0; i < 50; i++) {
                boolean[] out = new boolean[9];
                for (int j = 1; j < 9; j++) out[j] = r.nextInt(3) == 0;
                Asset a = all.get(r.nextInt(8));
                Function<Asset, Use> use = x -> out[(int) x.id()] ? Use.WORN : Use.FREE;
                kit = Packing.done(kit, a, Packing.next(kit, a, picks(kit, all, use)));
                assertTrue(kit.size() <= Packing.MOST);
                assertEquals(kit.size(), kit.stream().map(Want::piece).distinct().count(), "twice the same");
                for (Pick p : picks(kit, all, use)) if (p.asset() != null && p.asset().care() == Care.UNIQUE) assertTrue(p.asset().id() == p.want().piece() || p.want().spares().contains(p.asset().id()));
            }
        }
    }
}
