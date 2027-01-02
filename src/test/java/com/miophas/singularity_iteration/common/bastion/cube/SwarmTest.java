// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static org.junit.jupiter.api.Assertions.*;

import java.util.BitSet;
import java.util.Random;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.488 (BASTION IV): no unit is made, none is lost, and none stands in another. */
class SwarmTest {
    private static float way(float[] a, float[] b, int[] m) { float s = 0; for (int i = 0; i < m.length; i++) for (int c = 0; c < 3; c++) { float d = a[m[i] * 3 + c] - b[i * 3 + c]; s += d * d; } return s; }

    @Test
    void everyUnitGetsOnePlaceAndAShortWay() {
        Random r = new Random(4);
        for (int n : new int[]{7, 40, 128}) for (int k = 0; k < 20; k++) {
            float[] a = new float[n * 3], b = new float[n * 3];
            for (int i = 0; i < a.length; i++) { a[i] = r.nextFloat(); b[i] = r.nextFloat() * 2; }
            int[] m = Swarm.match(a, b), plain = new int[n];
            BitSet used = new BitSet();
            for (int i = 0; i < n; i++) { plain[i] = i; assertFalse(used.get(m[i])); used.set(m[i]); }
            assertEquals(n, used.cardinality());
            assertTrue(way(a, b, m) < way(a, b, plain) * (n < 20 ? 1 : .8F));
        }
    }

    private static void apart(String what, float[] p) {
        assertEquals(0, p.length % 3);
        for (int i = 0; i < p.length; i += 3) for (int j = i + 3; j < p.length; j += 3) {
            float d = Math.max(Math.abs(p[i] - p[j]), Math.max(Math.abs(p[i + 1] - p[j + 1]), Math.abs(p[i + 2] - p[j + 2])));
            assertTrue(d > .06F, what + ": " + i / 3 + " stands in " + j / 3 + ", " + d);
        }
    }

    @Test
    void figuresHaveAllUnitsAndNoneTwice() {
        for (boolean wall : new boolean[]{false, true}) for (int kind = 0; kind < 3; kind++) for (Berth.State s : Berth.State.ALL) {
            Berth b = new Berth(wall);
            b.set(s, kind, 0);
            for (float t = Berth.CHANGES + 1; t < 300; t += 7.3F) {
                float[] p = b.at(t);
                assertEquals(Swarm.BAY * 3, p.length);
                apart(s + " of " + kind + " at " + t, p);
                for (float v : p) assertTrue(Math.abs(v) < 3.5F);
            }
        }
        apart("the Armory shut", Vault.rest());
        apart("the Armory", Vault.holds(new Vector3f(-.45F, .55F, -.35F), new Vector3f(.45F, 1.4F, .35F)));
    }

    /** Whatever happens in the middle of it: no unit jumps. */
    @Test
    void aChangeOfMindIsOnlyAnotherMove() {
        Random r = new Random(11);
        for (int run = 0; run < 12; run++) {
            Berth b = new Berth(run % 2 == 0);
            float[] last = b.at(0);
            float next = 3;
            for (float t = 0; t < 200; t += .25F) {
                float[] before = b.at(t);
                if (t >= next) { b.set(Berth.State.ALL[r.nextInt(6)], r.nextInt(3), t); next = t + 1 + r.nextInt(30); assertSame(0, jumps(before, b.at(t), .02F), "at the moment of the change"); before = b.at(t); }
                else if (last.length == before.length) assertSame(0, jumps(last, before, .45F), "at " + t);
                last = before;
            }
        }
    }

    /** How many units of b have none of a near them. */
    private static int jumps(float[] a, float[] b, float far) {
        int n = 0;
        for (int i = 0; i < b.length; i += 3) {
            float best = 99;
            for (int j = 0; j < a.length; j += 3) best = Math.min(best, Math.abs(a[j] - b[i]) + Math.abs(a[j + 1] - b[i + 1]) + Math.abs(a[j + 2] - b[i + 2]));
            if (best > far) n++;
        }
        return n;
    }

    /** 0.1.11.491: what stands still is the same array each time: that is how one knows that it does. */
    @Test
    void whatIsHeldStandsStill() {
        for (boolean wall : new boolean[]{false, true}) for (Berth.State s : Berth.State.ALL) {
            Berth b = new Berth(wall);
            b.was(s, 1, 50);
            assertTrue(b.is(s, 1));
            assertEquals(Swarm.BAY * 3, b.at(50).length);
            boolean moves = s == Berth.State.SCAN || s == Berth.State.TEND;
            assertEquals(!moves, b.at(60) == b.at(75), s + (wall ? " in a wall" : ""));
        }
    }
}
