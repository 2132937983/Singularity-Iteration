package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.field.ActionField;
import com.miophas.singularity_iteration.common.client.field.CellField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMaterial;
import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FieldQuality;
import com.miophas.singularity_iteration.common.client.field.FlightField;
import com.miophas.singularity_iteration.common.client.field.FlightLook;
import com.miophas.singularity_iteration.common.client.field.ThrustField;
import com.miophas.singularity_iteration.common.client.field.Wake;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The coherent field without a graphics card (0.1.11.444): its laws, its triangles, and that nothing stays behind. */
class CoherentFieldTest {
    private static FieldFrame frame(double x, double y, double z) {
        var f = new FieldFrame();
        f.begin(x, y, z, 0, 0, 1, 12.5F);
        return f;
    }

    /** Every number that goes to the graphics card is a number, and the triangles are whole. */
    private static int whole(FieldFrame f) {
        int all = 0;
        for (var m : FieldMaterial.values()) {
            var mesh = f.mesh(m);
            assertEquals(0, mesh.vertices() % 3, m + " has a broken triangle");
            for (int i = 0; i < mesh.vertices() * FieldMesh.STRIDE; i++) assertTrue(Float.isFinite(mesh.data()[i]), m + " float " + i);
            all += mesh.vertices();
        }
        return all;
    }

    @Test
    void theConeIsTheOneOfCherenkov() {
        assertEquals(Math.PI / 2, FlightField.coneAngle(1), 1.0E-6);
        assertEquals(Math.PI / 2, FlightField.coneAngle(0.3F), 1.0E-6);   // below the barrier there is no cone, and no NaN
        assertEquals(Math.PI / 6, FlightField.coneAngle(2), 1.0E-6);
        for (float n = 1; n < 6; n += 0.1F) assertTrue(FlightField.coneAngle(n + 0.1F) < FlightField.coneAngle(n));
    }

    @Test
    void colourIsTheShiftOfTheFrequency() {
        float[] blue = FieldFrame.shiftColor(1), still = FieldFrame.shiftColor(0), red = FieldFrame.shiftColor(-1);
        assertTrue(blue[2] > blue[0] && red[0] > red[2] && Math.abs(still[0] - still[2]) < 0.25F);
        assertTrue(java.util.Arrays.equals(FieldFrame.shiftColor(4), blue) && java.util.Arrays.equals(FieldFrame.shiftColor(-4), red));
    }

    /** A box is seen from inside: its faces turn to the middle, also far from the origin of the world. */
    @Test
    void theBoxOfAVolumeIsTurnedInside() {
        double x = 29_999_000.25, z = -29_999_000.75;
        var f = frame(x, 70, z);
        f.light(1).shell(x + 3, 71, z - 2, 2, FieldFrame.HOLD, 1, 0, 0, 1, 0, 0, 0);
        assertEquals(36, whole(f));
        float[] d = f.mesh(FieldMaterial.SHELL).data();
        for (int t = 0; t < 12; t++) {
            int a = t * 3 * FieldMesh.STRIDE, b = a + FieldMesh.STRIDE, c = b + FieldMesh.STRIDE;
            float ux = d[b] - d[a], uy = d[b + 1] - d[a + 1], uz = d[b + 2] - d[a + 2], vx = d[c] - d[a], vy = d[c + 1] - d[a + 1], vz = d[c + 2] - d[a + 2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            assertTrue(nx * (3 - d[a]) + ny * (1 - d[a + 1]) + nz * (-2 - d[a + 2]) > 0, "face " + t);
        }
    }

    @Test
    void nothingToShowCostsNothing() {
        var f = frame(0, 0, 0);
        f.light(0).shell(1, 1, 1, 2, FieldFrame.HOLD, 1, 0, 0, 0, 0, 0, 0);
        f.light(1).shell(1, 1, 1, 0, FieldFrame.HOLD, 1, 0, 0, 0, 0, 0, 0);
        assertTrue(f.isEmpty());
        f.strength = 0;   // the setting at 0 %
        f.light(1).shell(1, 1, 1, 2, FieldFrame.HOLD, 1, 0, 0, 0, 0, 0, 0);
        assertTrue(f.isEmpty());
    }

    @Test
    void moreHitsThanAFrameHoldsStayInside() {
        var f = frame(0, 0, 0);
        for (int i = 0; i < FieldFrame.IMPACTS * 2; i++) assertTrue(f.hit(0, 1, 0, 0, 1, 0) < FieldFrame.IMPACTS);
        assertEquals(FieldFrame.IMPACTS, f.impacts());
    }

    /** Hover, cruise, breach, slipstream, brake and the graviton core, from standstill to far too fast. */
    @Test
    void everyWayToFlyIsWhole() {
        for (int core = 0; core < 2; core++) for (float index : new float[]{0, 0.7F, 1, 1.4F, 9}) for (float slip = 0; slip <= 1; slip++) {
            var s = new FlightLook();
            s.own = true;
            s.ownEyes = slip > 0;
            s.graviton = core == 1;
            s.index = index;
            s.speed = s.vx = index * 0.9F;
            s.present = 1;
            s.hover = index == 0 ? 1 : 0;
            s.slip = slip;
            s.breach = index > 1 ? 1 : 0;
            s.sinceBreach = index > 1 ? 0.2F : 99;
            s.brake = index == 0.7F ? 1 : 0;
            s.slam = core;
            s.ground = 60;
            s.wake = new Wake();
            for (int i = 0; i < 200; i++) s.wake.push(s.x = i * s.vx, s.y = 64, 0, 0, 0, 1, index, slip, 1, i * 0.05);
            s.solesX = s.x;
            s.solesY = 63;
            var f = frame(s.x - 4, 65, 1);
            FlightField.show(f, s, 199 * 0.05);
            assertTrue(whole(f) < 60_000, "too much for one flyer");
            assertTrue(Float.isFinite(f.post.aberration + f.post.blue + f.post.edge + f.post.pulse));
        }
    }

    @Test
    void aWakeGoesDarkAndForgetsAnOlderClock() {
        var w = new Wake();
        w.push(0, 0, 0, 1, 0, 0, 1, 0, 1, 100);
        assertFalse(w.isDark(101, FlightField.WAKE_SECONDS));
        assertTrue(w.isDark(103, FlightField.WAKE_SECONDS));
        w.push(0, 0, 0, 1, 0, 0, 1, 0, 1, 2);
        assertFalse(w.isDark(2.5, FlightField.WAKE_SECONDS));
    }

    /** The light of the last push counts, not the last push: a flyer that stands dark for a while leaves nothing. */
    @Test
    void aWakeWithoutLightIsDark() {
        var w = new Wake();
        w.push(0, 0, 0, 1, 0, 0, 1, 0, 1, 100);
        for (int i = 1; i < 100; i++) w.push(0, 0, 0, 1, 0, 0, 0, 0, 0, 100 + i * 0.05);
        assertTrue(w.isDark(105, FlightField.WAKE_SECONDS));
    }

    /** A teleport in flight: the wake stays where it was, and no light runs from there to here. */
    @Test
    void noLightCrossesAJump() {
        for (boolean graviton : new boolean[]{false, true}) {
            var s = new FlightLook();
            s.graviton = graviton;
            s.index = 1.4F;
            s.speed = s.vx = 1.2F;
            s.present = s.slip = 1;
            s.sinceBreach = 99;
            s.ground = 60;
            s.wake = new Wake();
            for (int i = 0; i < 30; i++) {
                if (i == 20) s.wake.tear();
                s.wake.push(s.x = i * s.vx + (i < 20 ? 0 : 500), s.y = 64, 0, 0, 0, 1, 1.4F, 1, 1, i * 0.05);
            }
            var f = frame(s.x - 4, 65, 1);
            FlightField.show(f, s, 29 * 0.05);
            assertTrue(whole(f) > 0);
            for (var m : FieldMaterial.values()) {
                float[] d = f.mesh(m).data();
                for (int v = 0; v < f.mesh(m).vertices(); v += 3) for (int k = 1; k < 3; k++) {
                    int p = v * FieldMesh.STRIDE, q = p + k * FieldMesh.STRIDE;
                    assertTrue(Math.abs(d[p] - d[q]) < 200, m + " reaches across the jump");
                }
            }
        }
    }

    /** Thrust: always whole, nothing without power, and one coil after the other. */
    @Test
    void everyThrusterIsWhole() {
        for (float power : new float[]{0, 0.05F, 1, 7}) {
            var f = frame(0, 0, 0);
            ThrustField.electric(f, 1, 2, 3, 1, 0, 1, power, 0, 0.5F, 0);
            ThrustField.quantum(f, 1, 2, 3, 1, power, 1, 0.3F, 0, false);
            ThrustField.quantum(f, 1, 2, 3, 1, power, 0.2F, 0.3F, 0, true);
            assertEquals(power > 0, whole(f) > 0, "power " + power);
        }
        for (int n = 2; n <= 5; n++) for (int k = 0; k < 20; k++) {
            int full = 0;
            for (int i = 0; i < n; i++) if (ThrustField.coil(i, n, (k + 0.5F) * ThrustField.SWITCH) == 1) full++;
            assertEquals(1, full, "one coil has its turn");
        }
    }

    /** Suits that only stand there are drawn the cheap way; a blow or an act ends that. */
    @Test
    void onlySuitsAtRestAreCalm() {
        var f = frame(0, 0, 0);
        assertTrue(f.isCalm());
        f.light(1).skin(new FieldFrame.Skin(2, 1, 1, 0, 0, 0, false), new float[36]);
        assertTrue(f.isCalm() && !f.isEmpty());
        f.light(1).skin(new FieldFrame.Skin(2, 1, 1, 0, 0, 1, false), new float[36]);
        assertFalse(f.isCalm());
        f.begin(0, 0, 0, 0, 0, 1, 1);
        f.light(1).shell(1, 1, 1, 2, FieldFrame.HOLD, 1, 0, 0, 0, 0, 0, 0);
        assertFalse(f.isCalm());
    }

    /** Every act begins, is whole at every age, and is over by itself. */
    @Test
    void everyActEnds() {
        ActionField.Place body = () -> new double[]{1, 64, 1}, gone = () -> null;
        double[] a = {0, 65, 0}, b = {14, 66, 3};
        List<java.util.function.Consumer<FieldMoments>> acts = List.of(
            m -> ActionField.blink(m, 5, 0, 64, 0, 12, 65, 3, 1, true),
            m -> ActionField.phaseShift(m, 5, body, 1.8F, true),
            m -> ActionField.phaseShift(m, 5, gone, 1.8F, false),
            m -> ActionField.phaseBlast(m, 5, 0, 64, 0, 6),
            m -> ActionField.phasePass(m, 5, 0, 65, 0, 0, 0, 0),
            m -> ActionField.volley(m, 5, a, b, true),
            m -> ActionField.volleyHit(m, 5, 0, 65, 0, 1),
            m -> ActionField.resonance(m, 5, 0, 64, 0, 8),
            m -> ActionField.decohere(m, 5, body, 1, true),
            m -> ActionField.decohere(m, 5, gone, 1, false),
            m -> ActionField.recohere(m, 5, body, 1),
            m -> ActionField.fieldEnd(m, 5, 0, 64, 0, 4, 1, 0.3F, true, true),
            m -> ActionField.shield(m, 5, gone, 1, true),
            m -> ActionField.deflect(m, 5, 0, 65, 0, 0, 1, 0, 1),
            m -> ActionField.caught(m, 5, 0, 65, 0, 1, 0, 0),
            m -> ActionField.push(m, 5, 0, 65, 0, 1, 0, 0, 3, 0.4F),
            m -> CellField.burst(m, 5, 0, 64, 0, 7, new float[]{0.4F, 0.8F, 1}, 1, new double[][]{a, b}),
            m -> CellField.dash(m, 5, List.of(a, b), new float[]{0.4F, 0.8F, 1}, true),
            m -> CellField.rebound(m, 5, 0, 64, 0, new float[]{0.4F, 0.8F, 1}, 1),
            m -> CellField.struck(m, 5, 0, 65, 0, 0, 0, 1, new float[]{1, 0.6F, 0.2F}),
            m -> CellField.shorted(m, 5, a, 0.4F, 1.8F, new float[]{0.4F, 0.8F, 1}),
            m -> CellField.search(m, 5, 0, 65, 0, 0, 0, 1, 24, false, new float[]{0.4F, 1, 0.8F}),
            m -> CellField.search(m, 5, 0, 65, 0, 0, 0, 0, 24, true, new float[]{0.4F, 1, 0.8F}));
        for (int i = 0; i < acts.size(); i++) {
            var all = new FieldMoments();
            acts.get(i).accept(all);
            assertFalse(all.isEmpty(), "act " + i);
            for (double t = 5; t < 15; t += 0.05) {
                var f = frame(-3, 66, -3);
                all.show(f, t);
                whole(f);
            }
            assertTrue(all.isEmpty(), "act " + i + " does not end");
        }
    }

    @Test
    void aWayOfNoLengthIsNoAct() {
        double[] a = {0, 65, 0};
        var all = new FieldMoments();
        ActionField.volley(all, 5, a, a.clone(), false);
        ActionField.blink(all, 5, 0, 64, 0, 0, 64, 0, 1, true);
        assertTrue(all.isEmpty());
    }

    @Test
    void theQualityFollowsTheCardAndDoesNotSwing() {
        var q = new FieldQuality();
        assertEquals(FieldQuality.Level.HIGH, q.level(FieldQuality.Level.AUTO));
        for (int i = 0; i < 400; i++) q.measured(9);
        assertEquals(FieldQuality.Level.LOW, q.level(FieldQuality.Level.AUTO));
        for (int i = 0; i < 300; i++) q.measured(0.2);
        assertEquals(FieldQuality.Level.LOW, q.level(FieldQuality.Level.AUTO));   // up only after a long quiet time
        q.measured(Double.NaN);
        q.measured(1.0E9);
        for (int i = 0; i < 2000; i++) q.measured(2);
        assertEquals(FieldQuality.Level.LOW, q.level(FieldQuality.Level.AUTO));   // between the two limits it stays
        assertEquals(FieldQuality.Level.MEDIUM, q.level(FieldQuality.Level.MEDIUM));
    }

    /** A card between two levels: each try that fails doubles the wait for the next one, so the picture does not swing. */
    @Test
    void aTryThatFailsWaitsLongerNextTime() {
        var q = new FieldQuality();
        for (int i = 0; i < 400; i++) q.measured(9);
        int last = 0;
        for (int round = 0; round < 3; round++) {
            int wait = 0;
            while (q.level(FieldQuality.Level.AUTO) == FieldQuality.Level.LOW) {
                q.measured(0.2);
                assertTrue(++wait < 20_000, "it never tries again");
            }
            assertTrue(wait > last * 1.8, "try " + round + " after " + wait + ", the one before after " + last);
            last = wait;
            for (int i = 0; i < 400; i++) q.measured(9);
        }
    }

    /** A place on the armour stays the same whichever way the wearer looks. */
    @Test
    void aPlaceOnTheBodyTurnsWithIt() {
        for (int yaw = -180; yaw <= 180; yaw += 45) {
            double a = Math.toRadians(yaw), left = 0.3, up = 1.2, front = 0.25;
            // forward is (-sin, cos), left is (cos, sin)
            double x = Math.cos(a) * left - Math.sin(a) * front, z = Math.sin(a) * left + Math.cos(a) * front;
            float[] at = new float[4];
            FieldFrame.onBody((float) x, (float) up, (float) z, (float) Math.cos(a), (float) Math.sin(a), at, 1);
            assertEquals(left, at[1], 1.0E-4, "left at yaw " + yaw);
            assertEquals(up, at[2], 1.0E-4, "up at yaw " + yaw);
            assertEquals(-front, at[3], 1.0E-4, "back at yaw " + yaw);
        }
    }

    /** Light written corner after corner: a dark face is left out, and half a face does not spoil the next frame. */
    @Test
    void plainFacesOfLightAreWhole() {
        var f = frame(0, 0, 0);
        for (int i = 0; i < 12; i++) {
            f.quads.place(i, i % 4, 5);
            f.quads.color(1, 0.5F, 0, i < 4 ? 0 : 0.5F);
        }
        assertEquals(12, f.mesh(FieldMaterial.GLOW).vertices());
        assertTrue(whole(f) == 12 && !f.isEmpty());
        f.quads.place(0, 0, 0);
        f.quads.color(1, 1, 1, 1);
        f.begin(0, 0, 0, 0, 0, 1, 1);
        assertTrue(f.isEmpty());
        for (int i = 0; i < 4; i++) {
            f.quads.place(i, 0, 5);
            f.quads.color(1, 1, 1, 1);
        }
        assertEquals(0, f.mesh(FieldMaterial.GLOW).data()[0]);
        assertEquals(6, whole(f));
    }
}
