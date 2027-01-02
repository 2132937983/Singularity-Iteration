// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.*;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.470: what the lattice shows, and how its units travel. */
class ViewTest {
    private static final Vector3f LO = new Vector3f(-.8F, -.2F, -.1F), HI = new Vector3f(.8F, .2F, .1F);
    private static final Matrix4f THING = new Matrix4f().translate(6, 1.5F, -3).rotateY(.7F);

    @Test
    void aWayIsAsLongAsItsPiecesAndNeverJumps() {
        Path p = Path.steps(.4F, new Vector3f(0, 1, 0), new Vector3f(6, 2, -4), "xz", 3);
        assertTrue(p.length() > 11 && p.length() < 13, "up 2, over 6 and 4, down 1, corners cut: " + p.length());
        assertEquals(0, p.on(0, new Vector3f()).distance(0, 1, 0), 1e-5);
        assertEquals(0, p.on(1, new Vector3f()).distance(6, 2, -4), 1e-5);
        Vector3f a = p.on(0, new Vector3f()), b = new Vector3f();
        for (int i = 1; i <= 1000; i++) {
            float step = p.on(i / 1000F, b).distance(a);
            assertTrue(step < p.length() / 1000 * 1.35F && step > p.length() / 1000 * .6F, "at " + i + ": " + step);
            a.set(b);
        }
    }

    @Test
    void aWayThatLeadsNowhereStaysWhereItIs() {
        Path p = new Path(.3F, new Vector3f(1, 2, 3), new Vector3f(1, 2, 3));
        assertEquals(0, p.on(.5F, new Vector3f()).distance(1, 2, 3), 1e-4);
        assertEquals(0, Path.steps(.3F, new Vector3f(1, 2, 3), new Vector3f(1, 2, 3), "yxz", Float.NaN).on(1, new Vector3f()).distance(1, 2, 3), 1e-4);
    }

    /** The mark and the hold are the same place. */
    @Test
    void theUnitsStandWhereTheCornersAreDrawn() {
        Ink ink = new Ink(0, 0, 0);
        ink.corners(THING, LO, HI, 1, 1, .24F, 2, Ink.WHITE);
        assertEquals(24, ink.strokes());
        for (int c = 0; c < 8; c++) {
            float[] at = Grip.corner(THING, LO, HI, c);
            float near = 9;
            for (int s = 0; s < ink.strokes(); s++) near = Math.min(near, new Vector3f(ink.stroke()[s * Ink.STROKE], ink.stroke()[s * Ink.STROKE + 1], ink.stroke()[s * Ink.STROKE + 2]).distance(at[0], at[1], at[2]));
            assertTrue(near < Grip.CELL * 1.1F, "corner " + c + " is " + near + " away from its mark");
        }
    }

    @Test
    void aGroupLeavesItsHomesAndArrivesAndNobodyIsLostOrJumps() {
        Matrix4f wall = new Matrix4f().translate(0, 0, 0).rotateY((float) Math.PI / 2);
        float[] home = Grip.homes(wall, .3F, 1.25F, Grip.CORNER, 4), hold = Grip.corner(THING, LO, HI, 5);
        Path way = Path.steps(.35F, Grip.middle(home), Grip.middle(hold), "yxz", Float.NaN);
        Quaternionf turn = THING.getNormalizedRotation(new Quaternionf());
        float[] last = null;
        for (int i = 0; i <= 240; i++) {
            Ink ink = new Ink(0, 0, 0);
            Grip.travel(ink, home, hold, way, i / 240F, wall.getNormalizedRotation(new Quaternionf()), turn, .5F, 1);
            assertEquals(Grip.CORNER, ink.units());
            float[] now = ink.unit();
            for (int u = 0; u < Grip.CORNER; u++) {
                float[] want = i == 0 ? home : i == 240 ? hold : null;
                for (int c = 0; c < 3; c++) {
                    if (want != null) assertEquals(want[u * 3 + c], now[u * Ink.UNIT + c], 1e-4);
                    if (last != null) assertTrue(Math.abs(now[u * Ink.UNIT + c] - last[u * Ink.UNIT + c]) < .12F, "unit " + u + " jumps at " + i);
                }
            }
            last = now.clone();
        }
    }

    /** In one block they do not stand in each other. */
    @Test
    void onTheWayEachKeepsItsPlace() {
        float[] home = Grip.homes(new Matrix4f(), 0, 0, 27, 4), to = Grip.homes(new Matrix4f().translate(0, 0, 9), 0, 0, 27, 4);
        Ink ink = new Ink(0, 0, 0);
        Grip.travel(ink, home, to, new Path(0, Grip.middle(home), Grip.middle(to)), .5F, new Quaternionf(), new Quaternionf(), 0, 1);
        for (int a = 0; a < 27; a++) for (int b = a + 1; b < 27; b++) {
            float d = 0;
            for (int c = 0; c < 2; c++) d = Math.max(d, Math.abs(ink.unit()[a * Ink.UNIT + c] - ink.unit()[b * Ink.UNIT + c]));
            float z = Math.abs(ink.unit()[a * Ink.UNIT + 2] - ink.unit()[b * Ink.UNIT + 2]);
            assertTrue(d > Grip.SIZE || z > Grip.SIZE * .5F, a + " and " + b);
        }
    }

    /** A stroke is as wide on the screen near by as far away, and a unit never shows more than three of its sides. */
    @Test
    void strokesKeepTheirWidthAndUnitsShowThreeSides() {
        float point = 2 * (float) Math.tan(Math.toRadians(35)) / 720;
        for (float z : new float[]{2, 8, 32}) {
            Ink ink = new Ink(0, 0, 0);
            ink.stroke(new Vector3f(-1, 0, z), new Vector3f(1, 0, z), 1, 3, Ink.WHITE, 0);
            ink.unit(0, 0, z / 2, new Quaternionf().rotateY(.4F).rotateX(.3F), Grip.SIZE, 0, 1);
            Nib nib = new Nib(new Vector3f(), new Vector3f(0, 0, 1), point, 1);
            float[] high = {9, -9};
            int[] n = {0, 0};
            nib.strokes(ink, (x, y, d, colour, alpha) -> { if (colour == Ink.WHITE) { n[0]++; high[0] = Math.min(high[0], y / d); high[1] = Math.max(high[1], y / d); } });
            assertEquals(4, n[0]);
            assertEquals(3, (high[1] - high[0]) / point, .02);
            nib.units(ink, new Nib.Cubes() {
                @Override public void at(float x, float y, float d) { }
                @Override public void corner(float x, float y, float d, float nx, float ny, float nz, int colour, boolean lit) {
                    n[1]++;
                    assertEquals(1, nx * nx + ny * ny + nz * nz, 1e-3);
                    assertTrue(nx * x + ny * y + nz * d < 0, "a side that looks away");
                }
            });
            assertEquals(24, n[1]);
        }
    }

    @Test
    void whatIsNotSeenIsNotKept() {
        Ink ink = new Ink(0, 0, 0);
        ink.box(THING, LO, HI, 0, 1, Ink.WHITE, 0);
        ink.way(new Path(0, new Vector3f(), new Vector3f(1, 0, 0)), .5F, .5F, 1, 1, Ink.WHITE, 0);
        assertTrue(ink.empty());
        for (int i = 0; i < 300; i++) ink.cross(new Vector3f(i, 0, 0), .1F, 1, 1, i);
        assertEquals(900, ink.strokes());
        assertEquals(299, ink.colour(899));
    }
}
