// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.armament.Issue;
import java.io.InputStream;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (KINESIS): what the client knows of a hand becomes the movement that was built for it, once for each time it happens. */
class WieldTest {
    private static Arms.Thing thing(String name, String hold) throws Exception {
        Issue what = Issue.all().values().stream().filter(i -> i.file().equals(name)).findFirst().orElseThrow();
        try (InputStream in = WieldTest.class.getResourceAsStream("/assets/mio_icif/armament/" + name + ".arms")) {
            return new Arms.Thing(name, ArmsModel.read(in), hold, Rig.of(what.item()), ResourceLocation.parse("mio_icif:x"), new Matrix4f(), new float[3], new float[3]);
        }
    }

    private static Motion.Input input() {
        Motion.Input i = new Motion.Input();
        i.energy = 1;
        return i;
    }

    private static void run(Wield w, Actor a, Arms.Thing t, Motion.Input i, float seconds) {
        for (float s = 0; s < seconds; s += .01F) { w.step(.01F, a, t, i, null); a.step(.01F, 1); }
    }

    private static float gear(Actor a, Gear g) { return a.itemGear[g.ordinal()]; }

    @Test
    void aClickIsOneBlowAndTheNextFollowsFromIt() throws Exception {
        Arms.Thing t = thing("nano_saber", "saber");
        Wield w = new Wield();
        Actor a = new Actor();
        Motion.Input i = input();
        i.open = true;
        i.strokes = 40;                                                          // blows from before it was taken are not struck again
        run(w, a, t, i, 1.2F);
        assertTrue(a.body.striking() < 0);
        assertEquals(1, gear(a, Gear.OPEN), .001F);
        for (int n = 0; n < 4; n++) {
            i.strokes++;
            run(w, a, t, i, .03F);
            assertTrue(a.body.striking() >= 0, "click " + n);
            assertEquals(n % 3, a.body.blow());
            run(w, a, t, i, .7F);
            assertTrue(a.body.striking() < 0, "one click, one blow");
        }
        run(w, a, t, i, 2);
        i.strokes++;
        run(w, a, t, i, .03F);
        assertEquals(0, a.body.blow(), "after a pause it begins anew");
    }

    @Test
    void theEdgeIsInTheEnemyWhenItSaysSo() throws Exception {
        Arms.Thing t = thing("quantum_saber", "saber");
        Wield w = new Wield();
        Actor a = new Actor();
        Motion.Input i = input();
        run(w, a, t, i, 1);
        i.strokes++;
        run(w, a, t, i, .05F);
        float wait = w.contact(a);
        assertTrue(wait > .1F && wait < .3F, "it meets after " + wait);
        float before = a.body.striking();
        run(w, a, t, i, wait);
        assertTrue(a.body.striking() > before);
        assertEquals(0, w.contact(a), .03F);
    }

    @Test
    void aWrenchTurnsOnceAndComesBack() throws Exception {
        Arms.Thing t = thing("wrench", "wrench");
        Wield w = new Wield();
        Actor a = new Actor();
        Motion.Input i = input();
        run(w, a, t, i, .5F);
        w.pull = Wield.Pull.TURN;
        i.strokes++;
        float most = 0, hold = 0;
        for (int n = 0; n < 120; n++) { run(w, a, t, i, .01F); most = Math.max(most, gear(a, Gear.CROSS)); hold = Math.max(hold, w.bond()); }
        assertTrue(most > .99F, "the ring goes all the way round, not " + most);
        assertEquals(1, hold, .01F);
        assertEquals(0, gear(a, Gear.CROSS), .001F);
        assertEquals(0, w.bond(), .001F);
        w.pull = Wield.Pull.NOTHING;
        i.strokes++;
        run(w, a, t, i, .3F);
        assertEquals(0, gear(a, Gear.CROSS), .001F, "nothing is turned where there is no machine");
        assertEquals(0, w.bond(), .001F);
    }

    @Test
    void withoutChargeNothingIsHeldTogether() throws Exception {
        Arms.Thing t = thing("nano_saber", "saber");
        Wield w = new Wield();
        Actor a = new Actor();
        Motion.Input i = input();
        i.open = true;
        run(w, a, t, i, 1);
        i.energy = 0;
        run(w, a, t, i, 1.6F);
        assertEquals(0, gear(a, Gear.OPEN), .001F);
        assertEquals(0, gear(a, Gear.ENERGY), .001F);
        i.energy = 1;
        run(w, a, t, i, 1);
        assertEquals(1, gear(a, Gear.OPEN), .001F);
    }

    @Test
    void aBowIsDrawnAsFarAsItIsAndLetsGo() throws Exception {
        Arms.Thing t = thing("bow", "bow");
        Wield w = new Wield();
        Actor a = new Actor();
        Motion.Input i = input();
        run(w, a, t, i, .2F);
        i.uses = true;
        i.draw = .8F;
        run(w, a, t, i, .6F);
        assertEquals(.8F, a.in.draw, .001F);
        assertEquals(.8F, gear(a, Gear.DRAW), .001F);
        i.uses = false;
        i.draw = 0;
        run(w, a, t, i, .02F);
        assertEquals(0, a.in.draw);
    }

    @Test
    void whatIsPutAwayIsGone() throws Exception {
        Wield w = new Wield();
        Actor a = new Actor();
        run(w, a, thing("drill", "drill"), input(), .3F);
        assertTrue(a.item != null);
        w.step(.01F, a, null, null, null);
        assertTrue(a.item == null);
        assertEquals("empty", a.in.hold.name());
        assertFalse(a.in.ready > 0);
    }
}
