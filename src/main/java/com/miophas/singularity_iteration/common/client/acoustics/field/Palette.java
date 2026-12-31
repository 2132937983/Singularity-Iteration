// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.field;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import java.util.HashMap;
import java.util.Map;

/**
 * Every different kind of cell, from the ear's point of view: a substance and, along each axis, how much of the way it closes
 * and how thick it is there. A closed door, an open door, a slab and a window follow from their shapes; no list of blocks says
 * what they are. Kinds are only ever added, by one thread; others may read them at any time.
 */
public final class Palette {
    /** One kind of cell. */
    static final class Kind {
        final Substance substance;
        /** Loss in decibels across the cell: {@code axis * 3 + band}. */
        final float[] loss = new float[9];
        /** Loss of a further cell of the same solid wall. */
        final float[] deeper = new float[3];
        /** What a sound pays in the search for its way, in tenths of a metre, per axis; and for a further cell of a wall. */
        final int[] toll = new int[3];
        final int deeperToll;
        /** A sound goes through it as through air. */
        final boolean open;
        /** Closes the whole cell in every direction. */
        final boolean full;
        /** Share of a ray that meets a surface here, 0..1. */
        final float hit;
        final float conduct;

        Kind(Substance substance, float[] cover, float[] thick) {
            this.substance = substance;
            float most = 0, least = 1;
            for (int axis = 0; axis < 3; axis++) {
                float c = substance == Substance.AIR ? 0 : cover[axis];
                most = Math.max(most, c);
                least = Math.min(least, c);
                for (int band = 0; band < Dsp.BANDS; band++) {
                    double through = Math.pow(10, -substance.loss(Math.max(0.06, thick[axis]), band) / 10);
                    // A gap lets through more than its share of the area: the wave bends into it.
                    double gap = Math.pow(1 - c, 0.7);
                    loss[axis * 3 + band] = (float) (-10 * Math.log10(gap + (1 - gap) * through));
                }
                toll[axis] = Math.round(loss[axis * 3 + 1] * TOLL);
            }
            // Water carries a sound farther than air does; only its surface is a wall.
            for (int band = 0; band < Dsp.BANDS; band++) deeper[band] = substance == Substance.WATER ? 0.1f + 0.15f * band : (float) (2.2 + 1.2 * band + substance.porous[band]);
            deeperToll = Math.round(deeper[1] * TOLL);
            open = most < 0.35f;
            full = least > 0.98f;
            hit = most;
            conduct = most < 0.1f ? 99 : (float) (substance.conduct + (1 - most) * 1.5);
        }
    }

    /** One decibel is worth a detour of 0.3 m: this search is the one for the short way through; the way round through the air has its own. */
    static final float TOLL = 3;

    private record Key(Substance substance, int cover, int thick) {}
    private final Map<Key, Character> known = new HashMap<>();
    private volatile Kind[] kinds = {new Kind(Substance.AIR, new float[3], new float[3])};

    Kind[] kinds() { return kinds; }

    /** Cover and thickness (0..1) along x, y and z. */
    public synchronized char kind(Substance substance, float[] cover, float[] thick) {
        if (substance == Substance.AIR) return 0;
        int c = 0, t = 0;
        float[] cs = new float[3], ts = new float[3];
        for (int i = 0; i < 3; i++) {
            int a = Math.round(Math.clamp(cover[i], 0, 1) * 16), b = Math.max(1, Math.round(Math.clamp(thick[i], 0, 1) * 16));
            c = c * 32 + a;
            t = t * 32 + b;
            cs[i] = a / 16f;
            ts[i] = b / 16f;
        }
        if (c == 0) return 0;
        Key key = new Key(substance, c, t);
        Character old = known.get(key);
        if (old != null) return old;
        Kind[] more = java.util.Arrays.copyOf(kinds, kinds.length + 1);
        char id = (char) (more.length - 1);
        more[id] = new Kind(substance, cs, ts);
        kinds = more;
        known.put(key, id);
        return id;
    }

    public char full(Substance substance) { return kind(substance, new float[] {1, 1, 1}, new float[] {1, 1, 1}); }

    public String describe(char id) {
        Kind kind = kinds[id];
        return kind.substance.name().toLowerCase(java.util.Locale.ROOT) + String.format(java.util.Locale.ROOT, " %.0f/%.0f/%.0f dB", kind.loss[0], kind.loss[1], kind.loss[2]);
    }
}
