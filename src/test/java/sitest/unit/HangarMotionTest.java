// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.armory.HangarHall;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Bay;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Cue;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Ring;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Tech;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Work;
import com.miophas.singularity_iteration.common.armory.HangarPassage;
import com.miophas.singularity_iteration.common.armory.HangarPassage.Exit;
import com.miophas.singularity_iteration.common.client.armory.ArmoryTableRules;
import com.miophas.singularity_iteration.common.client.armory.HangarLight;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.445: what the heads of the full-size hall show ({@link HangarMotion}), and the way of a Wingman through it ({@link HangarPassage}). */
class HangarMotionTest {
    private static Cue suit(float energy) {
        Cue c = new Cue();
        c.power = c.any = true;
        c.energy = energy;
        return c;
    }

    private static float run(Bay b, Cue c, float from, float ticks, float step) {
        float t = from;
        for (; t < from + ticks; t += step) b.step(c, t);
        return t;
    }

    @Test
    void theHeadsNeverLeaveTheirRails() {
        Random random = new Random(7);
        for (int round = 0; round < 60; round++) {
            Bay b = new Bay();
            Cue c = new Cue();
            float t = random.nextInt(100000), step = 0.1F + random.nextFloat() * 2.5F;
            for (int i = 0; i < 900; i++) {
                if (random.nextInt(40) == 0) {
                    c.power = random.nextInt(6) != 0;
                    c.launching = random.nextInt(6) == 0;
                    c.returning = random.nextInt(6) == 0;
                    c.out = random.nextInt(4) == 0;
                    c.any = random.nextInt(4) != 0;
                    c.installing = random.nextInt(6) == 0;
                    c.charging = random.nextBoolean();
                    c.starved = random.nextInt(5) == 0;
                    c.worn = random.nextInt(64);
                    c.energy = random.nextFloat() * 1.2F - 0.1F;
                    c.tech = Tech.values()[random.nextInt(4)];
                }
                b.step(c, t += step);
                for (float h : new float[]{b.left(), b.right()}) assertTrue(h > HangarMotion.LOW - 0.05F && h < HangarMotion.HIGH + 0.05F, b.work() + " at " + h);
                assertTrue(b.glow() >= 0 && b.glow() <= 1 && b.lift() > -0.05F && b.lift() < 2F && Math.abs(b.shiftLeft()) <= 1.05F && Math.abs(b.shiftRight()) <= 1.05F);
            }
        }
    }

    @Test
    void aBayInWhichNothingGoesOnIsStill() {
        for (int kind = 0; kind < 4; kind++) {
            Cue c = suit(1F);
            if (kind == 1) c.any = false;
            if (kind == 2) { c.any = false; c.out = true; }
            if (kind == 3) c.power = false;
            Bay b = new Bay();
            float t = run(b, c, 1000F, 400F, 1F), left = b.left(), right = b.right(), glow = b.glow();
            for (int i = 0; i < 2000; i++) {
                b.step(c, t += 1F);
                assertEquals(left, b.left(), 1e-3F);
                assertEquals(right, b.right(), 1e-3F);
                assertEquals(glow, b.glow(), 1e-3F);
            }
        }
    }

    @Test
    void theFirstLookPlaysNothing() {
        Bay b = new Bay();
        b.step(suit(1F), 5000F);
        assertEquals(Work.READY, b.work());
        assertEquals(HangarMotion.CHEST, b.left(), 0.01F);
        b.step(suit(1F), 9000F);       // the player was away: the same
        assertEquals(Work.READY, b.work());
        assertEquals(1F, b.lift(), 0.01F);
    }

    @Test
    void aSuitThatComesInIsLookedOverOnce() {
        Bay b = new Bay();
        Cue c = suit(1F);
        c.any = false;
        float t = run(b, c, 0F, 100F, 1F);
        assertEquals(Work.EMPTY, b.work());
        c.any = true;
        float lowest = 99F, highest = 0F, scanned = 0F;
        for (int i = 0; i < 200; i++) {
            b.step(c, t += 1F);
            if (b.work() == Work.SCAN) {
                scanned++;
                lowest = Math.min(lowest, b.left());
                highest = Math.max(highest, b.left());
            }
        }
        assertEquals(HangarMotion.SCAN_TICKS, scanned, 2F);
        assertTrue(lowest < 9F && highest > 33F, lowest + " to " + highest);
        assertEquals(Work.READY, b.work());
    }

    @Test
    void theHeightOfTheHeadsIsTheChargeOfTheSuit() {
        float before = 0F;
        for (int tenths = 0; tenths <= 10; tenths++) {
            Bay b = new Bay();
            Cue c = suit(tenths / 10F);
            c.charging = true;
            run(b, c, 0F, 200F, 1F);
            assertEquals(Work.CHARGE, b.work());
            assertTrue(b.left() > before);
            assertEquals(b.left(), b.right(), 1e-3F);
            before = b.left();
        }
        assertTrue(before > 36F);
    }

    /** Colour and glow alone do not say it: with all light off, the places of the heads still tell the states apart. */
    @Test
    void theStatesDifferWithoutLight() {
        Cue dark = suit(1F), ready = suit(1F), out = suit(0F), empty = suit(0F), fault = suit(0.4F);
        dark.power = false;
        out.any = empty.any = false;
        out.out = true;
        fault.starved = fault.charging = true;
        float[][] at = new float[5][];
        int i = 0;
        for (Cue c : new Cue[]{dark, ready, out, empty, fault}) {
            Bay b = new Bay();
            run(b, c, 0F, 300F, 1F);
            at[i++] = new float[]{b.left(), b.right()};
        }
        for (int a = 0; a < 5; a++) for (int b = 0; b < a; b++) {
            float d = Math.max(Math.abs(at[a][0] - at[b][0]), Math.abs(at[a][1] - at[b][1]));
            assertTrue(d >= 2.9F, a + " looks like " + b);
        }
    }

    @Test
    void everyTechnologyMendsInItsOwnWay() {
        float[][] spread = new float[4][2];       // the largest distance between the heads, and their fastest step
        for (Tech tech : Tech.values()) {
            Bay b = new Bay();
            Cue c = suit(1F);
            c.tech = tech;
            c.worn = 0b1110;
            float t = run(b, c, 0F, 60F, 1F), was = b.left();
            for (int i = 0; i < 480; i++) {
                b.step(c, t += 1F);
                spread[tech.ordinal()][0] = Math.max(spread[tech.ordinal()][0], Math.abs(b.left() - b.right()));
                spread[tech.ordinal()][1] = Math.max(spread[tech.ordinal()][1], Math.abs(b.left() - was));
                was = b.left();
            }
            assertEquals(Work.REPAIR, b.work());
        }
        assertTrue(spread[0][1] > spread[1][1] && spread[1][1] > spread[3][1] * 0.5F, "the electric heads step, the others glide");
        assertTrue(spread[3][0] > 18F && spread[2][0] > 7F && spread[2][0] < 18F && spread[1][0] < 9F);
    }

    /** The heads are out of the way and the ring is closed before the first piece passes ({@code ArmoryFlight.SEQUENCE_LEAD} is 14). */
    @Test
    void theBayIsOpenBeforeAPieceLeaves() {
        Bay b = new Bay();
        Cue c = suit(0.2F);
        c.charging = true;
        float t = run(b, c, 0F, 100F, 1F);
        c.launching = true;
        run(b, c, t, 9F, 0.5F);
        assertEquals(Work.LAUNCH, b.work());
        assertTrue(b.left() > 34F, "at " + b.left());
        Ring ring = new Ring();
        for (float s = 100F; s < 121F; s += 0.5F) ring.step(true, 90F, -0.6F, s);
        assertEquals(1F, ring.closed(120F), 1e-3F);
        assertEquals(0F, ring.closed(107F), 1e-3F);
        for (float s = 121F; s < 160F; s += 0.5F) ring.step(false, 90F, 0F, s);
        assertEquals(0F, ring.glow(159F), 1e-3F);
    }

    @Test
    void slowFramesShowTheSame() {
        float[] ends = new float[3];
        int k = 0;
        for (float step : new float[]{0.2F, 1F, 2F}) {
            Bay b = new Bay();
            Cue c = suit(1F);
            c.tech = Tech.QUANTUM;
            c.worn = 4;
            run(b, c, 0F, 130F, step);
            ends[k++] = b.left();
        }
        assertEquals(ends[0], ends[1], 1.2F);
        assertEquals(ends[0], ends[2], 2F);
    }

    // ------------------------------------------------------------------ the way of a Wingman

    /** Whether a body of half width {@code w} and height {@code h} with its feet at {@code p} touches a part of the hall other than bay {@code own}. */
    private static HangarHall.Cell touches(double[] p, double w, double h, int own) {
        for (HangarHall.Cell c : HangarHall.cells()) {
            if (c.kind() == HangarHall.Kind.BAY && c.number() == own + 1) continue;
            if (c.y() + 1 <= p[1] + 0.001 || c.y() >= p[1] + h) continue;
            if (Math.abs(p[0] - c.x()) < 0.5 + w && Math.abs(p[2] - c.z()) < 0.5 + w) return c;
        }
        return null;
    }

    @Test
    void aWingmanComesOutWithoutTouchingAnything() {
        for (Exit exit : Exit.values()) for (boolean quick : new boolean[]{false, true}) for (int bay = 0; bay < HangarHall.BAYS; bay++) {
            double[] was = HangarPassage.out(bay, 0, quick, exit), stand = HangarHall.stand(bay), gate = HangarPassage.gate(exit);
            for (int k = 0; k < 3; k++) assertEquals(stand[k], was[k], 1e-9);
            double last = 0;
            for (double t = 0; t <= HangarPassage.ticks(quick); t += 0.25) {
                double[] p = HangarPassage.out(bay, t, quick, exit);
                assertTrue(p[1] >= was[1] - 1e-9, "it never sinks");
                // the ribs beside its own bay fill their cells only in this test: it must be clear of them once it is out of its own cell
                if (Math.hypot(p[0] - HangarHall.bay(bay).x(), p[2] - HangarHall.bay(bay).z()) > 1.3) {
                    HangarHall.Cell hit = touches(p, 0.45, 2.1, bay);
                    assertTrue(hit == null, exit + ", bay " + bay + " hits " + hit + " after " + t);
                }
                if (p[1] > 2.9) assertTrue(Math.hypot(p[0], p[2]) < 0.65, "under the ring it is over the pad: " + Math.hypot(p[0], p[2]) + " at " + p[1]);
                last = Math.sqrt((p[0] - was[0]) * (p[0] - was[0]) + (p[1] - was[1]) * (p[1] - was[1]) + (p[2] - was[2]) * (p[2] - was[2])) * 4;
                assertTrue(last < 1.05, "it does not jump: " + last);
                was = p;
            }
            for (int k = 0; k < 3; k++) assertEquals(gate[k], was[k], 1e-6);
            assertEquals(HangarPassage.speed(quick, exit), last, 0.06, "it hands over at the speed it has");
        }
    }

    @Test
    void oneAfterTheOtherIsFarEnough() {
        for (Exit exit : Exit.values()) for (boolean quick : new boolean[]{false, true}) for (int a = 0; a < HangarHall.BAYS; a++) for (int b = 0; b < HangarHall.BAYS; b++) {
            if (a == b) continue;
            int gap = quick ? HangarPassage.QUICK_GAP : HangarPassage.GAP;
            for (double t = gap; t <= HangarPassage.ticks(quick); t += 0.25) apart(HangarPassage.out(a, t, quick, exit), HangarPassage.out(b, t - gap, quick, exit), a, b, t);
        }
    }

    /** One comes home while the next one waits over the ring, and one in its bay is called when the way is free again. */
    @Test
    void whoComesHomeHasTheWayToItself() {
        for (Exit exit : Exit.values()) for (int a = 0; a < HangarHall.BAYS; a++) for (int b = 0; b < HangarHall.BAYS; b++) {
            if (a == b) continue;
            for (double t = HangarPassage.HOME_GAP; t <= HangarPassage.homeTicks(); t += 0.25) {
                apart(HangarPassage.home(a, t, exit), HangarPassage.home(b, t - HangarPassage.HOME_GAP, exit), a, b, t);
                apart(HangarPassage.home(a, t, exit), HangarPassage.out(b, t - HangarPassage.HOME_GAP, true, exit), a, b, t);
            }
        }
    }

    private static void apart(double[] p, double[] q, int a, int b, double t) {
        double flat = Math.hypot(p[0] - q[0], p[2] - q[2]), up = Math.abs(p[1] - q[1]);
        assertTrue(flat > 0.9 || up > 1.9, "bays " + a + " and " + b + ": " + flat + " beside, " + up + " over after " + t);
    }

    @Test
    void itComesHomeTheSameWay() {
        for (Exit exit : Exit.values()) for (int bay = 0; bay < HangarHall.BAYS; bay++) {
            double[] in = HangarPassage.home(bay, 0, exit), end = HangarPassage.home(bay, HangarPassage.homeTicks(), exit), stand = HangarHall.stand(bay), gate = HangarPassage.gate(exit);
            for (int k = 0; k < 3; k++) {
                assertEquals(gate[k], in[k], 1e-9);
                assertEquals(stand[k], end[k], 1e-9);
            }
        }
    }

    @Test
    void theLightOfABayRunsTheRightWay() {
        Bay b = new Bay();
        Cue c = suit(1F);
        float t = run(b, c, 0F, 50F, 1F);
        float[] line = new float[3];
        b.line(t, line);
        assertEquals(0F, line[2], 0F, "a quiet bay sends nothing");
        c.launching = true;
        b.step(c, t);
        b.step(c, t + 4F);
        b.line(t + 4F, line);
        assertTrue(line[0] == 0F && line[1] > 0.3F && line[1] < 0.8F, "from the bay towards the pad");
        b.step(c, t + 20F);
        b.line(t + 20F, line);
        assertEquals(1F, line[1], 0F);
        c.launching = false;
        c.any = false;
        c.returning = true;
        b.step(c, t + 21F);
        b.step(c, t + 25F);
        b.line(t + 25F, line);
        assertTrue(line[1] == 1F && line[0] > 0.3F && line[0] < 0.8F, "from the pad towards the bay");
    }

    @Test
    void theConditionOfAPieceFitsInAByte() {
        for (int d = 0; d <= 100; d++) for (int e = -1; e <= 100; e++) {
            byte b = HangarMotion.condition(d / 100F, e / 100F, e == 100);
            int damage = HangarMotion.damage(b);
            float energy = HangarMotion.energy(b);
            assertTrue(damage >= 0 && damage <= 15, "damage in range");
            assertEquals(d == 0, damage == 0, "only a whole piece has no damage: " + d);
            assertEquals(d / 100F, damage / 15F, 0.08F);
            if (e < 0) assertEquals(-1F, energy, 0F);
            else {
                assertEquals(e / 100F, energy, 0.08F);
                assertEquals(e == 100, energy == 1F, "only a full piece reads full: " + e);
            }
        }
        assertEquals(1F, HangarMotion.energy(HangarMotion.condition(0F, 0.97F, true)), 0F, "full when it takes no more");
    }

    @Test
    void aClockSetBackALittleDoesNotStartTheBayAgain() {
        Bay b = new Bay();
        Cue c = suit(1F);
        float t = run(b, c, 0F, 200F, 1F);
        c.launching = true;
        t = run(b, c, t, 20F, 1F);
        float open = b.right();
        assertTrue(open > 30F, "open for the launch");
        b.step(c, t - 12F);
        assertEquals(open, b.right(), 1F, "the server clock corrected the client by half a second");
    }

    @Test
    void aKeyStandsHigherTheReadierItsSuitIs() {
        float empty = ArmoryTableRules.key(ArmoryTableRules.EMPTY, 0F), out = ArmoryTableRules.key(ArmoryTableRules.OUT, 0F);
        float last = empty;
        for (int i = 0; i <= 10; i++) {
            float home = ArmoryTableRules.key(ArmoryTableRules.HOME, i / 10F);
            assertTrue(home > last, "one step of readiness can be seen");
            last = home;
        }
        assertTrue(out > last + 1F, "a suit that is out is unlike any suit at home");
        float now = empty;
        for (int i = 0; i < 200; i++) {
            float next = ArmoryTableRules.slide(now, out, 0.5F);
            assertTrue(next >= now && next <= out, "it slides without swinging over");
            now = next;
        }
        assertEquals(out, now, 0.02F);
    }

    /** All light of a bay stays inside the bay: between the mirror and the brow, between the posts, from the floor to the lintel. */
    @Test
    void theLightStaysInTheBay() {
        Cue c = suit(0.5F);
        c.worn = 1 << 2;
        for (Tech tech : Tech.values()) {
            c.tech = tech;
            Bay b = new Bay();
            float t = run(b, c, 0F, 60F, 1F);
            for (int i = 0; i < HangarHall.BAYS; i++) {
                double[] box = {99, 99, 99, -99, -99, -99};
                int[] n = {0};
                boolean[] bad = {false};
                HangarLight light = new HangarLight((x, y, z, r, g, bl, a) -> {
                    n[0]++;
                    bad[0] |= !(a >= 0F && a <= 1F) || !Double.isFinite(x + y + z) || r < 0F || g < 0F || bl < 0F;
                    box[0] = Math.min(box[0], x); box[1] = Math.min(box[1], y); box[2] = Math.min(box[2], z);
                    box[3] = Math.max(box[3], x); box[4] = Math.max(box[4], y); box[5] = Math.max(box[5], z);
                });
                light.bay(i, b, t, 24);
                assertTrue(n[0] > 0 && n[0] % 4 == 0, "whole quads");
                assertTrue(!bad[0], "finite, with a colour");
                assertTrue(box[1] >= 1.0 && box[4] <= 4.2, "over the floor and under the lintel: " + box[1] + ".." + box[4]);
                assertTrue(Math.max(Math.abs(box[0]), Math.abs(box[3])) <= 5.0 && Math.max(Math.abs(box[2]), Math.abs(box[5])) <= 5.0, "inside the walls");
            }
        }
    }
}
