package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.BayWork.Step;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 0.1.11.454: what one hears of a repair follows the repair, and nothing else. */
class BayWorkTest {
    /** One suit in its bay, looked at every ten ticks as the Armory does. */
    private static final class Bay {
        final BayWork work = new BayWork();
        final List<Step> heard = new ArrayList<>();
        final List<Long> when = new ArrayList<>();
        boolean here = true, damage, broken, works = true;
        long now;

        Bay run(int ticks) {
            for (long end = now + ticks; now < end; now += 10) {
                Step step = work.tick(now, here, damage, broken, works, 150);
                if (step == null) continue;
                heard.add(step);
                when.add(now);
            }
            return this;
        }

        List<Step> take() {
            List<Step> all = List.copyOf(heard);
            heard.clear();
            return all;
        }
    }

    @Test void aBrokenSuitIsOpenedMendedTriedAndLetGo() {
        Bay bay = new Bay().run(50);
        bay.damage = bay.broken = true;
        bay.run(900);
        List<Step> first = bay.take();
        assertEquals(List.of(Step.CLAMP, Step.PANEL, Step.EXTRACT, Step.WELD), first.subList(0, 4));
        assertTrue(first.size() >= 6 && first.subList(3, first.size()).stream().allMatch(Step.WELD::equals), first.toString());
        bay.damage = bay.broken = false;
        assertEquals(List.of(Step.FIT, Step.TEST, Step.CLEAR), bay.run(400).take());
        for (int i = 1; i < bay.when.size(); i++) assertTrue(bay.when.get(i) - bay.when.get(i - 1) >= 15, "two at once at " + bay.when.get(i));
    }

    @Test void whatWasNotTakenOutDoesNotGoIn() {
        Bay bay = new Bay().run(50);
        bay.damage = true;
        bay.run(300);
        bay.damage = false;
        bay.run(300);
        assertEquals(List.of(Step.CLAMP, Step.PANEL, Step.WELD, Step.TEST, Step.CLEAR), bay.take());
    }

    @Test void aScratchAndAFullBatteryAreSilent() {
        Bay bay = new Bay().run(50);
        bay.damage = true;
        bay.run(BayWork.SETTLES - 10);
        bay.damage = false;
        assertEquals(List.of(), bay.run(500).take());
    }

    @Test void shortWorkEndsWithTheClamps() {
        Bay bay = new Bay().run(50);
        bay.damage = true;
        bay.run(BayWork.SETTLES + 20);
        bay.damage = false;
        List<Step> all = bay.run(300).take();
        assertEquals(Step.CLAMP, all.get(0));
        assertEquals(Step.CLEAR, all.get(all.size() - 1));
        assertFalse(all.contains(Step.TEST) || all.contains(Step.WELD), all.toString());
    }

    @Test void withoutPowerNobodyWelds() {
        Bay bay = new Bay().run(50);
        bay.damage = true;
        bay.works = false;
        assertEquals(List.of(), bay.run(600).take());
        bay.works = true;
        assertEquals(Step.CLAMP, bay.run(100).take().get(0));
        bay.works = false;
        assertEquals(List.of(), bay.run(600).take());
    }

    /** A chunk that is loaded in the middle of a repair does not begin it again; one hears it go on, and end. */
    @Test void aRepairThatWasGoingOnGoesOn() {
        Bay bay = new Bay();
        bay.damage = bay.broken = true;
        assertEquals(List.of(Step.WELD), bay.run(200).take());
        bay.damage = bay.broken = false;
        assertEquals(List.of(Step.FIT, Step.TEST, Step.CLEAR), bay.run(300).take());
    }

    @Test void aSuitThatIsTakenAwayEndsNothing() {
        Bay bay = new Bay().run(50);
        bay.damage = bay.broken = true;
        bay.run(300).take();
        bay.here = bay.damage = bay.broken = false;
        assertEquals(List.of(), bay.run(300).take());
        bay.here = bay.damage = true;
        assertEquals(List.of(Step.CLAMP, Step.PANEL), bay.run(100).take(), "and the next one begins anew");
    }
}
