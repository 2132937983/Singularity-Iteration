// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.*;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.470: the gear wall: how things lie in it, and how one goes to a hand and back. */
class HandoverTest {
    /** A rifle, a sword, the iridium drill, a shield, blocks. */
    private static final float[][] THINGS = {{.22F, .44F, .99F}, {.17F, .23F, .9F}, {.54F, .47F, 1.09F}, {.6F, .84F, .46F}};
    private static final Matrix4f WALL = new Matrix4f().translate(3, 1, -2).rotateY(.9F), HAND = new Matrix4f(WALL).translate(.5F, 1.3F, 1.8F).rotateY(.4F).rotateX(.2F);

    private static Vector3f lo(float[] half) { return new Vector3f(-half[0], -half[1] * .7F, -half[2] * 1.2F); }
    private static Vector3f hi(float[] half) { return new Vector3f(half[0], half[1] * 1.3F, half[2] * .8F); }

    @Test
    void everythingLiesInsideItsPlace() {
        for (float[] half : THINGS) for (int p = 0; p < GearWall.PLACES; p++) {
            Vector3f lo = lo(half), hi = hi(half), a = new Vector3f(9), b = new Vector3f(-9);
            Matrix4f m = GearWall.lies(p, lo, hi, 0).scale(GearWall.size(lo, hi));
            for (int c = 0; c < 8; c++) {
                Vector3f v = m.transformPosition(new Vector3f((c & 1) == 0 ? lo.x : hi.x, (c & 2) == 0 ? lo.y : hi.y, (c & 4) == 0 ? lo.z : hi.z));
                a.min(v); b.max(v);
            }
            assertTrue(a.x > -1.63F && b.x < 1.63F, "along the wall " + a.x + " to " + b.x);
            assertEquals(p, GearWall.place(a.y));
            assertEquals(p, GearWall.place(b.y));
            assertTrue(a.z > -.33F, "it does not go into the back plate: " + a.z);
            assertEquals(p, GearWall.place(GearWall.middle(p)));
        }
        assertEquals(0, GearWall.place(0));
        assertEquals(GearWall.PLACES - 1, GearWall.place(4));
    }

    @Test
    void shuttersCloseAPlaceAndLeaveItFree() {
        float blade = 14 / 16F / GearWall.BLADES, last = -1;
        for (int b = 0; b < GearWall.BLADES; b++) assertEquals(0, GearWall.drawn(0, b));
        for (int i = 0; i <= 100; i++) {
            float low = GearWall.drawn(i / 100F, GearWall.BLADES - 1);
            assertTrue(low >= last);
            last = low;
            for (int b = 1; b < GearWall.BLADES; b++) assertTrue(GearWall.drawn(i / 100F, b) <= GearWall.drawn(i / 100F, b - 1) + blade + 1e-4F, "no gap between two blades");
        }
        assertTrue(last > 14 / 16F - blade, "all of them are behind the beam above");
    }

    private interface At { void at(float t, Handover h); }

    private static void play(Handover h, At at) { for (float t = 0; t <= h.ticks() + Handover.HOME; t += .05F) at.at(t, h.at(t, WALL, HAND)); }

    @Test
    void itLeavesItsPlaceAndArrivesInTheHandWithoutAJump() {
        for (float[] half : THINGS) for (int ticks : new int[]{Handover.TAKE, Handover.HASTE, Handover.PUT}) for (int how = 0; how < 4; how++) {
            boolean take = (how & 1) != 0, trade = (how & 2) != 0;
            Vector3f lo = lo(half), hi = hi(half), mid = new Vector3f(lo).add(hi).mul(.5F);
            Handover h = new Handover(take, trade, ticks, 1, lo, hi);
            Matrix4f lies = new Matrix4f(WALL).mul(GearWall.lies(1, lo, hi, 0)).scale(GearWall.size(lo, hi));
            assertTrue(h.at(0, WALL, HAND).thing.equals(take ? lies : HAND, 1e-3F), "it begins where it is");
            assertTrue(h.at(ticks, WALL, HAND).thing.equals(take ? HAND : lies, 1e-3F), "it ends where it should");
            assertFalse(h.carried);
            assertEquals(0, h.out, 1e-4F);
            Vector3f[] last = {null};
            play(h, (t, g) -> {
                Vector3f v = g.thing.transformPosition(new Vector3f(mid));
                if (last[0] != null) assertTrue(v.distance(last[0]) < 3.4F / ticks, "it jumps at " + t + " of " + ticks + ": " + v.distance(last[0]));
                last[0] = v;
                assertTrue(g.out > -1e-5F && g.out < 1.00001F && g.reach > -1e-5F && g.reach < 1.00001F, "out " + g.out + ", reach " + g.reach + " at " + t);
            });
        }
    }

    @Test
    void allUnitsAreThereAllTheTimeAndNoneJumps() {
        for (int ticks : new int[]{Handover.TAKE, Handover.HASTE, Handover.PUT}) for (int how = 0; how < 4; how++) {
            boolean take = (how & 1) != 0, trade = (how & 2) != 0;
            String name = (take ? "take " : "put ") + (trade ? "trade " : "") + ticks;
            Handover h = new Handover(take, trade, ticks, 2, lo(THINGS[0]), hi(THINGS[0]));
            float[][] last = {null};
            float end = ticks + (take && trade ? 0 : Handover.HOME);
            play(h, (t, g) -> {
                if (t > end) return;
                Ink ink = new Ink(0, 0, 0);
                g.ink(ink, false);
                assertEquals(0, ink.strokes(), "without signs there are only things");
                assertEquals(GearWall.GROUPS * Grip.CORNER, ink.units(), name);
                float[] now = ink.unit();
                if (last[0] != null) for (int u = 0; u < ink.units(); u++) for (int c = 0; c < 3; c++)
                    assertTrue(Math.abs(now[u * Ink.UNIT + c] - last[0][u * Ink.UNIT + c]) < .30F, name + ": unit " + u + " jumps at " + t + " by " + Math.abs(now[u * Ink.UNIT + c] - last[0][u * Ink.UNIT + c]));
                last[0] = now.clone();
            });
            if (take && trade) continue;
            for (int c = 0; c < GearWall.GROUPS; c++) {
                float[] home = GearWall.homes(WALL, c);
                for (int i = 0; i < Grip.CORNER; i++) for (int a = 0; a < 3; a++) assertEquals(home[i * 3 + a], last[0][(c * Grip.CORNER + i) * Ink.UNIT + a], .12F, name + ": a unit is not at home");
            }
        }
    }

    /** An arm is out when it gets something, and when it has just given something. */
    @Test
    void theArmIsThereWhenItIsNeeded() {
        Handover take = new Handover(true, false, Handover.TAKE, 0, lo(THINGS[1]), hi(THINGS[1]));
        assertEquals(0, take.at(0, WALL, HAND).reach, 1e-4F);
        assertEquals(1, take.at(Handover.TAKE, WALL, HAND).reach, 1e-4F);
        Handover put = new Handover(false, false, Handover.PUT, 0, lo(THINGS[1]), hi(THINGS[1]));
        assertEquals(1, put.at(0, WALL, HAND).reach, 1e-4F);
        assertEquals(0, put.at(Handover.PUT, WALL, HAND).reach, 1e-4F);
        assertTrue(Handover.HASTE * 50 <= 500 && Handover.TAKE * 50 <= 1200, "half a second in a fight, about one in peace");
    }
}
