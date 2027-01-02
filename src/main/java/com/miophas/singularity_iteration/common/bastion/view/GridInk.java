// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import org.joml.Vector3f;

/**
 * 0.1.11.478: how the grid view draws cables. One thing says one thing: the colour is the voltage, the width is how much goes
 * through, the points run where it goes. A cable without current is a thin grey line, red is only what burns or stands still.
 *
 * <p>The colours go up the spectrum with the voltage, from green to violet, as the light of a particle does with its energy.
 */
public final class GridInk {
    private GridInk() { }

    public static final int IDLE = 0x8C98A0, NARROW = 0xFFB44A;
    /** 32 EU and below, 128, 512, 2048, 8192, above. */
    private static final int[] VOLTAGE = {0x86E0A8, 0x58D2D6, 0x58B0FF, 0x7E8CFF, 0xB07CFF, 0xF08CFF};
    /** Blocks from one point to the next, blocks a second that they run, and how long one is. */
    private static final float APART = 2, SPEED = 2.5F, LONG = .5F;

    public static int colour(double packet) {
        int tier = 0;
        for (double top = 32; packet > top * 1.0001 && tier < VOLTAGE.length - 1; top *= 4) tier++;
        return VOLTAGE[tier];
    }

    /** In points of the picture: every ten times more energy is the same step wider. */
    public static float width(float eu) { return Math.min(9, 1.3F + 1.55F * (float) Math.log10(1 + Math.abs(eu))); }

    /** The same colour in full light: what moves in the line, and its arrows. */
    static int light(int colour) {
        int out = 0;
        for (int i = 0; i < 24; i += 8) { int c = colour >> i & 255; out |= c + (255 - c) * 7 / 10 << i; }
        return out;
    }

    /** What is far is thinner, but never gone; what is at the nose does not fill the picture. */
    private static float far(float distance) { return Math.max(.4F, Math.min(1.2F, 9 / Math.max(1, distance))); }

    /** clock: seconds, any that rise; eye: counted from the origin of the ink. */
    public static void cable(Ink ink, Stroke s, double clock, float alpha, int colour, Vector3f eye) {
        float x = (float) (s.x() + .5 - ink.ox), y = (float) (s.y() + .5 - ink.oy), z = (float) (s.z() + .5 - ink.oz);
        Vector3f a = new Vector3f(x, y, z), b = new Vector3f(a);
        b.setComponent(s.axis(), b.get(s.axis()) + s.length());
        float thin = far(Ink.reach(eye, a, b));
        if (s.flow() == 0) { ink.stroke(a, b, .34F * alpha, 1.3F * thin, IDLE, 0); return; }
        float wide = width(s.flow()) * thin;
        ink.stroke(a, b, .8F * alpha, wide, colour, 0);
        int light = light(colour);
        // every second cable has a point at the same moment, whatever way the line turns: so they run round a corner without a jump
        boolean up = s.flow() > 0;
        int start = s.x() + s.y() + s.z() + (up ? 0 : s.length());
        float first = (float) mod(clock * SPEED - Math.floorMod(start, (int) APART), APART) - APART;
        Vector3f p = new Vector3f(), q = new Vector3f();
        for (float at = first; at < s.length() + LONG; at += APART) {
            float from = Math.max(0, at - LONG / 2), to = Math.min(s.length(), at + LONG / 2);
            if (to <= from) continue;
            float base = a.get(s.axis());
            p.set(a).setComponent(s.axis(), base + (up ? from : s.length() - from));
            q.set(a).setComponent(s.axis(), base + (up ? to : s.length() - to));
            ink.stroke(p, q, alpha, wide + .6F * thin, light, 0);
        }
    }

    private static double mod(double v, double m) { double r = v % m; return r < 0 ? r + m : r; }

    /** From the middle of a cable to the block beside it at dx, dy, dz. flow above zero: the block gives; its arrow points the way the energy goes. */
    public static void joint(Ink ink, int x, int y, int z, int dx, int dy, int dz, float flow, float alpha, int colour, Vector3f eye) {
        Vector3f a = new Vector3f((float) (x + .5 - ink.ox), (float) (y + .5 - ink.oy), (float) (z + .5 - ink.oz)), way = new Vector3f(dx, dy, dz), b = new Vector3f(way).mul(.5F).add(a);
        float thin = far(eye.distance(b));
        if (flow == 0) { ink.stroke(a, b, .34F * alpha, 1.3F * thin, IDLE, 0); return; }
        float wide = width(flow) * thin;
        ink.stroke(a, b, .8F * alpha, wide, colour, 0);
        float tip = flow > 0 ? .2F : .5F, foot = flow > 0 ? .42F : .28F;
        Vector3f head = new Vector3f(way).mul(tip).add(a), p = new Vector3f();
        for (int i = 0; i < 3; i++) {
            if (way.get(i) != 0) continue;
            for (int k = -1; k < 2; k += 2) {
                p.set(way).mul(foot).add(a).setComponent(i, a.get(i) + k * .13F);
                ink.stroke(p, head, alpha, 1.9F * thin, light(colour), 0);
            }
        }
    }
}
