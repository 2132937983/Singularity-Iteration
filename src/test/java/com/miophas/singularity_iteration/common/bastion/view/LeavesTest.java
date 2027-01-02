// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import org.junit.jupiter.api.Test;

/** 0.1.11.470: the leaves of a gate. */
class LeavesTest {
    @Test
    void everyWayHasItsLeaves() {
        for (Kit.Kind k : Kit.all()) assertEquals(Way.opens(k), Leaves.of(k.name()) != null, k.name());
    }

    /** Shut they close all of the way; open, all of them stand in the jamb, and that is inside of the module. */
    @Test
    void theyFillTheWayAndThenTheJamb() {
        for (Kit.Kind k : Kit.all()) if (Way.opens(k)) {
            Leaves l = Leaves.of(k.name());
            float[] b = k.boxes()[k.boxes().length - 1];
            float half = (l.roof() ? b[5] : b[3]) / 16, outer = (l.roof() ? k.d() : k.w()) / 2F;
            assertEquals(half, l.plates() * l.wide(), 1e-4, k.name());
            for (int p = 0; p < l.plates(); p++) {
                assertEquals(0, l.gone(0, p), 1e-6);
                float in = p * l.wide() + l.gone(1, p);
                assertEquals(half, in, 1e-4, k + " plate " + p + " stands beside the way");
                assertTrue(in + l.wide() <= outer + 1e-4, k + " plate " + p + " stays in the module");
            }
        }
    }

    /** One after the other, none before the one in front of it, none ever back. */
    @Test
    void theLeadingOneTakesTheOthersAlong() {
        for (String n : new String[]{"door", "gate", "sky"}) {
            Leaves l = Leaves.of(n);
            float[] last = new float[l.plates()];
            for (int i = 0; i <= 200; i++) for (int p = 0; p < l.plates(); p++) {
                float g = l.gone(i / 200F, p);
                assertTrue(g >= last[p] - 1e-5);
                if (p > 0) assertTrue(p * l.wide() + g >= (p - 1) * l.wide() + l.gone(i / 200F, p - 1) - 1e-4, "it is never passed by");
                last[p] = g;
            }
            assertEquals(0, l.gone(Leaves.FREE * .5F, l.plates() - 1));
            if (l.pin() > 0) assertTrue(l.drawn(Leaves.FREE) > l.pin() * .99F && l.gone(Leaves.FREE, 0) < .1F, "the pin is out before they part");
            assertTrue(l.gone(Leaves.PASS, 0) * 2 > .8F, n + ": a man fits through when it lets him");
        }
    }

    /** It can be told to turn round at any time and goes on from where it is. */
    @Test
    void itTurnsRoundWhereItIs() {
        Leaves l = Leaves.of("gate");
        float half = l.at(true, 0, l.ticks() * .5F);
        assertEquals(.5F, half, .02F);
        assertEquals(half, l.at(false, half, 0), 1e-6);
        assertEquals(0, l.at(false, half, l.ticks()), 1e-6);
        assertEquals(half, l.at(false, half, -7), 1e-6);
        assertEquals(l.ticks() / 2., l.when(true, 0, .5F), 1);
    }

    /** 0.1.11.484: the lattice says when they stand still; then they do, and not before. */
    @Test
    void theTimeThatIsLeftIsTheTimeItTakes() {
        for (String m : new String[]{"door", "gate", "sky", "landing"}) for (boolean opens : new boolean[]{true, false}) for (float from : new float[]{0, .3F, 1}) for (int since = -9; since < 70; since += 3) {
            Leaves l = Leaves.of(m);
            float left = l.left(opens, from, since), end = opens ? 1 : 0;
            org.junit.jupiter.api.Assertions.assertEquals(end, l.at(opens, from, since + left), 1e-4F, m);
            if (left > 1) org.junit.jupiter.api.Assertions.assertTrue(Math.abs(end - l.at(opens, from, since + left - 1)) > 1e-3F, m + " stands still sooner");
        }
    }
}
