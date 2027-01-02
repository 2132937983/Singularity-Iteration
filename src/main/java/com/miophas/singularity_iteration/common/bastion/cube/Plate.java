// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.488 (BASTION IV): a floor that travels: the deck of a shut {@link Opening} in one piece, with the beams that carry it and coils along its edges. The frames in the corners of a
 * shaft are the other half of its motors. So a lift is no machine that somebody puts somewhere: it is two floors in frames, one above the other, with nothing between them.
 */
public final class Plate {
    private Plate() { }

    /** How thick it is, pixels. */
    public static final float THICK = 6;

    /** Where it is while it lies in its opening. */
    public static List<Face> of(Field f, Opening o) {
        Field shut = (x, y, z) -> { int c = f.at(x, y, z); return o.holds(x, y, z) ? c & ~(3 << 7) | Cell.SHUT << 7 : c; };
        List<Face> out = new ArrayList<>();
        Skin skin = new Skin(shut, q -> { if (q.mid(1) > o.y() + .5F) out.add(q); });
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) skin.draw(o.cell(i, j, 0), o.cell(i, j, 1), o.cell(i, j, 2));
        float w = (o.axis() == 0 ? o.wide() : o.high()) * 16, d = (o.axis() == 0 ? o.high() : o.wide()) * 16, y = 16 - THICK, e = .25F;
        Form b = new Form().from(o.x() * 16, o.y() * 16, o.z() * 16);
        b.box(e, 15, e, w - e, 15.8F, d - e, Paint.D_WEB, null, Paint.D_FALL, Paint.D_FALL, Paint.D_FALL, Paint.D_FALL);
        for (int s = 0; s < 2; s++) {      // the frame it hangs in, and the motors on it
            float a = s == 0 ? e : w - 3, c = s == 0 ? e : d - 3;
            b.bar(a, y, e, a + 2.75F, 15, d - e, false);
            b.bar(3, y, c, w - 3, 15, c + 2.75F, false);
            float ax = s == 0 ? e : w - e, cz = s == 0 ? e : d - e;
            for (float q = 8; q < d; q += 16) b.box(Math.min(ax, ax + (s == 0 ? -.2F : .2F)), y + 1, q - 4, Math.max(ax, ax + (s == 0 ? -.2F : .2F)), 14, q + 4, Paint.COPPER);
            for (float q = 8; q < w; q += 16) b.box(q - 4, y + 1, Math.min(cz, cz + (s == 0 ? -.2F : .2F)), q + 4, 14, Math.max(cz, cz + (s == 0 ? -.2F : .2F)), Paint.COPPER);
        }
        for (float q = 16; q < w - 8; q += 16) b.bar(q - 1, y + 1, 3, q + 1, 15, d - 3, true);
        for (float q = 16; q < d - 8; q += 16) b.bar(3, y + 2, q - 1, w - 3, 15, q + 1, true);
        out.addAll(b.faces);
        return out;
    }
}
