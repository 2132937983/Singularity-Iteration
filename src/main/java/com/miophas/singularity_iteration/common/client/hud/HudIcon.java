// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import static com.miophas.singularity_iteration.common.client.hud.HudInk.PI;
import static com.miophas.singularity_iteration.common.client.hud.HudInk.TAU;

/** The signs of the abilities (0.1.11.444). Each draws what the ability does to the field, so sign and effect explain each other. */
public enum HudIcon {
    /** Three fronts of a body that leaves. */
    DASH { void draw(HudInk i, int c, float a) {
        for (int k = 0; k < 3; k++) {
            i.line(-3.6F + k * 3, -3.4F, -0.8F + k * 3, 0, 1, c, a * (0.45F + 0.275F * k));
            i.line(-0.8F + k * 3, 0, -3.6F + k * 3, 3.4F, 1, c, a * (0.45F + 0.275F * k));
        }
    } },
    /** A point and the ring it throws, cut open. */
    EMP { void draw(HudInk i, int c, float a) {
        i.dot(0, 0, 1.1F, c, a);
        for (int k = 0; k < 3; k++) i.arc(0, 0, 4.2F, k * TAU / 3 + 0.25F, (k + 1) * TAU / 3 - 0.25F, 1, c, a);
    } },
    /** A body of which only half is there. */
    CAMO { void draw(HudInk i, int c, float a) {
        i.arc(0, 0, 4, 0, PI, 1, c, a);
        i.line(0, -4, 0, 4, 0.8F, c, a);
        for (int k = 0; k < 4; k++) i.arc(0, 0, 4, PI + 0.16F + k * PI / 4, PI + 0.5F + k * PI / 4, 0.8F, c, a * 0.55F);
    } },
    /** One cell and the walls of its neighbours. */
    MESH { void draw(HudInk i, int c, float a) {
        for (int k = 0; k < 6; k++) {
            float s = (float) Math.sin(k * PI / 3), o = (float) -Math.cos(k * PI / 3), t = (float) Math.sin((k + 1) * PI / 3), u = (float) -Math.cos((k + 1) * PI / 3);
            i.line(s * 3, o * 3, t * 3, u * 3, 1, c, a);
            i.line(s * 3, o * 3, s * 5, o * 5, 0.9F, c, a * 0.7F);
        }
    } },
    /** Eyes that swarm out. */
    RECON { void draw(HudInk i, int c, float a) {
        i.dot(0, 2.6F, 1.1F, c, a);
        i.dot(-3.6F, -1.4F, 0.8F, c, a);
        i.dot(0, -3.4F, 0.8F, c, a);
        i.dot(3.6F, -1.4F, 0.8F, c, a);
        i.arc(0, 2.6F, 4, -0.9F, 0.9F, 0.8F, c, a * 0.7F);
    } },
    /** Here, and there, and nothing between. */
    BLINK { void draw(HudInk i, int c, float a) {
        i.arc(-3, 0, 2, PI + 0.4F, TAU - 0.4F, 0.9F, c, a * 0.55F);
        i.circle(2.4F, 0, 2.2F, 1, c, a);
        i.line(-1.6F, 0, -0.9F, 0, 0.8F, c, a * 0.6F);
    } },
    /** One wave and its shifted copy. */
    PHASE { void draw(HudInk i, int c, float a) {
        for (int k = 0; k < 2; k++) for (int n = 0; n < 8; n++) {
            float x0 = -4 + n, x1 = x0 + 1, s = k * 1.6F;
            i.line(x0, wave(x0 + s), x1, wave(x1 + s), 1, c, a * (k == 0 ? 1 : 0.5F));
        }
    } },
    /** A shell and what it bends round. */
    FIELD { void draw(HudInk i, int c, float a) {
        i.arc(0, 0, 4.4F, -2.3F, 2.3F, 1, c, a);
        i.arc(0, 0, 2.5F, -1.9F, 1.9F, 0.9F, c, a * 0.65F);
        i.dot(0, 0.4F, 0.9F, c, a);
    } },
    /** The rings of time, wider and wider. */
    DILATION { void draw(HudInk i, int c, float a) {
        i.line(0, 0, 0, -3, 1, c, a);
        i.line(0, 0, 1.6F, 1, 1, c, a);
        i.arc(0, 0, 4.4F, 0.35F, TAU - 0.35F, 1, c, a);
    } },
    /** Two that are one. */
    VOLLEY { void draw(HudInk i, int c, float a) {
        i.circle(-1.6F, 0, 2.6F, 1, c, a);
        i.circle(1.6F, 0, 2.6F, 1, c, a);
    } },
    /** The discharge of the core. */
    ARC { void draw(HudInk i, int c, float a) {
        i.line(1, -4.4F, -1.6F, 0.4F, 1.1F, c, a);
        i.line(-1.6F, 0.4F, 1.6F, -0.4F, 1.1F, c, a);
        i.line(1.6F, -0.4F, -1, 4.4F, 1.1F, c, a);
    } },
    /** Everything falls to one point. */
    WELL { void draw(HudInk i, int c, float a) {
        i.dot(0, 0, 1.2F, c, a);
        for (int k = 0; k < 3; k++) {
            float s = (float) Math.sin(k * TAU / 3), o = (float) -Math.cos(k * TAU / 3);
            i.line(s * 4.6F, o * 4.6F, s * 2.4F, o * 2.4F, 1, c, a);
            i.arc(0, 0, 3.4F, k * TAU / 3 + 0.5F, (k + 1) * TAU / 3 - 0.5F, 0.9F, c, a * 0.7F);
        }
    } },
    /** A blade that sings. */
    RESONANCE { void draw(HudInk i, int c, float a) {
        i.line(0, -4.4F, 0, 4.4F, 1, c, a);
        i.arc(-1.2F, 0, 3.4F, 0.9F, PI - 0.9F, 0.8F, c, a * 0.7F);
        i.arc(1.2F, 0, 3.4F, PI + 0.9F, TAU - 0.9F, 0.8F, c, a * 0.7F);
    } },
    /** Light that is caught. */
    SUN { void draw(HudInk i, int c, float a) {
        i.circle(0, 0, 1.9F, 0.9F, c, a);
        for (int k = 0; k < 8; k++) {
            float s = (float) Math.sin(k * PI / 4), o = (float) -Math.cos(k * PI / 4);
            i.line(s * 3.3F, o * 3.3F, s * 4.4F, o * 4.4F, 0.9F, c, a);
        }
    } },
    /** Any other unit. */
    UNIT { void draw(HudInk i, int c, float a) {
        i.line(0, -3.6F, 3.6F, 0, 1, c, a);
        i.line(3.6F, 0, 0, 3.6F, 1, c, a);
        i.line(0, 3.6F, -3.6F, 0, 1, c, a);
        i.line(-3.6F, 0, 0, -3.6F, 1, c, a);
    } };

    /** About 5 units to each side of the origin. */
    abstract void draw(HudInk ink, int rgb, float alpha);

    private static float wave(float x) { return (float) Math.sin(x * 1.05F) * 2.6F; }

    public void draw(HudInk ink, float x, float y, float size, int rgb, float alpha) {
        ink.push();
        ink.move(x, y);
        ink.zoom(size);
        draw(ink, rgb, alpha);
        ink.pop();
    }
}
