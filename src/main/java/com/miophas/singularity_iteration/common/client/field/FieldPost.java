// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

/**
 * What happens to the picture as a whole. Every effect adds its wish; the strongest one counts, so three effects at once are not
 * three times as loud.
 */
public final class FieldPost {
    /** The world draws together ahead, 0..0.2; bluer ahead 0..1; darker at the edge 0..1; the pulse of a breach -1..1. */
    public float aberration, blue, edge, pulse;
    /** Redder 0..1 and paler 0..1 as a whole. */
    public float red, drain;
    /** The way of the eye while the shutter is open, in blocks. */
    public float flowX, flowY, flowZ;
    /** The own body, which stays sharp: centre relative to the eye, and its reach; 0 for none. */
    public float bodyX, bodyY, bodyZ, bodyReach;
    /** The share of the glow. */
    public float bloom;

    void clear() {
        aberration = blue = edge = pulse = red = drain = flowX = flowY = flowZ = bodyX = bodyY = bodyZ = bodyReach = 0;
        bloom = 1;
    }

    public void aberration(float x) { aberration = Math.max(aberration, x); }
    public void blue(float x) { blue = Math.max(blue, Math.min(1, x)); }
    public void edge(float x) { edge = Math.max(edge, Math.min(1, x)); }
    public void pulse(float x) { if (Math.abs(x) > Math.abs(pulse)) pulse = x; }
    public void red(float x) { red = Math.max(red, Math.min(1, x)); }
    public void drain(float x) { drain = Math.max(drain, Math.min(1, x)); }

    public void flow(float x, float y, float z) {
        flowX = x;
        flowY = y;
        flowZ = z;
    }

    public void body(float x, float y, float z, float reach) {
        bodyX = x;
        bodyY = y;
        bodyZ = z;
        bodyReach = reach;
    }

    public boolean flows() { return flowX * flowX + flowY * flowY + flowZ * flowZ > 1.0E-4F; }

    /** Nothing to do for the picture. */
    public boolean isEmpty() {
        return aberration < 1.0E-3F && blue < 1.0E-3F && edge < 1.0E-3F && Math.abs(pulse) < 1.0E-3F && red < 1.0E-3F && drain < 1.0E-3F && !flows();
    }
}
