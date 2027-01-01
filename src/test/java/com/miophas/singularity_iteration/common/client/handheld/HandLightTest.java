// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.armory.EdgeTrail;
import com.miophas.singularity_iteration.common.client.armory.GunFlash;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_plasma_air_cannon;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.1.11.465: the light of the weapons lies where the weapon was, and where it hits. */
class HandLightTest {
    /** The corners that are drawn, and how strong each is. */
    private static final class Corners implements VertexConsumer {
        final List<Vec3> at = new ArrayList<>();
        final List<Float> a = new ArrayList<>();
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "a corner at " + x + " " + y + " " + z);
            at.add(new Vec3(x, y, z));
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int alpha) { a.add(alpha / 255F); return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    private static final float[] RED = {1, 0.2F, 0.1F};
    private static final Vec3 EYE = new Vec3(0, -2, 6);

    /** A tip that runs along a circle of 1.5 blocks, {@code turn} radians in two ticks, seen in {@code n} pictures. */
    private static Corners stroke(int n, double turn) {
        EdgeTrail trail = new EdgeTrail();
        for (int i = 0; i <= n; i++) {
            if (i > 0) trail.age(2F / n);
            double at = turn * i / n;
            Vec3 tip = new Vec3(Math.cos(at) * 1.5, 0, Math.sin(at) * 1.5);
            trail.sweep(tip, tip.scale(0.3), RED);
        }
        Corners c = new Corners();
        trail.draw(new Pen(c, false, 1), EYE.scale(-1), 1, 1);
        return c;
    }

    /** With six pictures or with sixty: the light lies on the same round path. */
    @Test
    void aStrokeIsRoundHoweverFewPicturesThereAre() {
        for (int n : new int[]{5, 12, 60}) {
            Corners c = stroke(n, 2.4);
            assertFalse(c.at.isEmpty(), n + " pictures");
            double out = 0, in = 9;
            for (Vec3 v : c.at) { double r = v.add(EYE).horizontalDistance(); out = Math.max(out, r); in = Math.min(in, r); }
            assertTrue(out < 1.5 + 0.2, n + " pictures: as far out as " + out);
            // the rim: the farthest corners at every angle stay near the circle
            for (int k = 2; k < 22; k++) {
                double best = 0;
                for (Vec3 v : c.at) { Vec3 w = v.add(EYE); if (Math.abs(Math.atan2(w.z, w.x) - k * 0.1) < 0.08) best = Math.max(best, w.horizontalDistance()); }
                assertTrue(best > 1.5 - 0.09, n + " pictures: a corner is cut off at " + k * 0.1 + ": " + best);
            }
        }
    }

    @Test
    void aBladeCarriedSlowlyLeavesNothing() {
        assertTrue(stroke(12, 0.3).at.isEmpty());
        EdgeTrail trail = new EdgeTrail();
        trail.sweep(new Vec3(1, 0, 0), Vec3.ZERO, RED);
        trail.age(0.5F);
        trail.rests();
        trail.sweep(new Vec3(-1, 0, 0), Vec3.ZERO, RED);
        assertTrue(trail.empty(), "a stroke that begins does not go on from where the last one ended");
    }

    @Test
    void itsLightGoesOut() {
        EdgeTrail trail = new EdgeTrail();
        trail.sweep(new Vec3(1, 0, 0), Vec3.ZERO, RED);
        trail.age(0.5F);
        trail.sweep(new Vec3(0, 0, 1), Vec3.ZERO, RED);
        assertFalse(trail.empty());
        trail.age(EdgeTrail.LASTS + 0.1F);
        assertTrue(trail.empty());
    }

    /** What is drawn of a blast of air is the cone in which it hits, and its reach. */
    @Test
    void theAirCannonShowsTheConeInWhichItHits() {
        double slope = Math.tan(Math.toRadians(mio_icif_plasma_air_cannon.CONE_HALF_ANGLE));
        double farthest = 0;
        for (float age = 0.2F; age < 10; age += 0.4F) {
            Corners c = new Corners();
            HandLight.blast(new Pen(c, false, 1), EYE.scale(-1), new Vec3(0, 0, -1), 30, 3, age);
            for (Vec3 v : c.at) {
                Vec3 w = v.add(EYE);
                double far = -w.z, off = Math.hypot(w.x, w.y), thick = 0.06 + 0.04 * (1 + far * slope);
                assertTrue(far > -0.5 && far < 30.5, "at " + far);
                assertTrue(off <= 1 + Math.max(0, far) * slope + thick + 0.15, "aside " + off + " at " + far);
                farthest = Math.max(farthest, far);
            }
        }
        assertTrue(farthest > 27, "it ends at " + farthest);
    }

    /** For the own eye a flash stays at the barrel. */
    @Test
    void theOwnFlashIsSmall() {
        for (int seed = 0; seed < 40; seed++) for (float age = 0; age < 3; age += 0.5F) {
            Corners c = new Corners();
            Vec3 end = new Vec3(0.3, -0.25, -0.9);
            GunFlash.shot(new Pen(c, false, 1), seed, 1, RED, age, end, new Vec3(0, 0, -1), 0.34F, false);
            for (Vec3 v : c.at) assertTrue(Math.hypot(v.x - end.x, v.y - end.y) < 0.33, "aside " + v);
        }
        assertEquals(1, GunFlash.flame(0xFF0000)[0]);
    }
}
